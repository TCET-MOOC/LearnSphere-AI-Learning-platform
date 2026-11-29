package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeCatalogClient;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeService.YouTubeLectureItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * W8-04: fetches public playlist/video metadata from YouTube (playlist page, then RSS feed; oEmbed
 * for single videos). HTTP 429 → {@code QUOTA}; network errors and other failures →
 * {@code UNAVAILABLE}; a missing/private video → {@code NOT_FOUND}; a playlist with no public items →
 * an empty list. Unknown durations are 0 (not estimated) and descriptions are only what YouTube gives.
 */
@Component
public class HttpYouTubeCatalogClient implements YouTubeCatalogClient {

    private static final Logger log = LoggerFactory.getLogger(HttpYouTubeCatalogClient.class);

    private static final Pattern VIDEO_ITEM_PATTERN = Pattern.compile(
            "\"videoId\":\"([a-zA-Z0-9_-]{11})\"[^{}\\]]*?\"title\":\\{[^{}\\]]*?\"text\":\"([^\"]+)\"",
            Pattern.DOTALL);
    private static final Pattern ENTRY_PATTERN = Pattern.compile("<entry>(.*?)</entry>", Pattern.DOTALL);
    private static final Pattern TITLE_PATTERN = Pattern.compile("<title>(.*?)</title>");
    private static final Pattern YT_VIDEO_ID_PATTERN = Pattern.compile("<yt:videoId>(.*?)</yt:videoId>");
    private static final Pattern MEDIA_DESC_PATTERN = Pattern.compile("<media:description>(.*?)</media:description>", Pattern.DOTALL);
    private static final Pattern OEMBED_TITLE = Pattern.compile("\"title\"\\s*:\\s*\"(.*?)\"");
    private static final Pattern OEMBED_THUMB = Pattern.compile("\"thumbnail_url\"\\s*:\\s*\"(.*?)\"");

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .build();

    @Override
    public List<YouTubeLectureItem> fetchPlaylist(String playlistId) {
        HttpResponse<String> page = get("https://www.youtube.com/playlist?list=" + playlistId, Duration.ofSeconds(12));
        List<YouTubeLectureItem> items = page.statusCode() == 200 ? parsePlaylistPage(page.body(), playlistId) : List.of();
        if (!items.isEmpty()) return items;

        HttpResponse<String> feed = get("https://www.youtube.com/feeds/videos.xml?playlist_id=" + playlistId, Duration.ofSeconds(8));
        if (feed.statusCode() == 200) return parseRss(feed.body());
        if (feed.statusCode() == 404 || page.statusCode() == 404) return List.of();
        throw new YouTubeFetchException(YouTubeFetchException.Reason.UNAVAILABLE);
    }

    @Override
    public YouTubeLectureItem fetchVideo(String videoId) {
        HttpResponse<String> response = get("https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v="
                + videoId + "&format=json", Duration.ofSeconds(6));
        int status = response.statusCode();
        if (status == 401 || status == 403 || status == 404) {
            throw new YouTubeFetchException(YouTubeFetchException.Reason.NOT_FOUND);
        }
        if (status != 200 || response.body() == null) {
            throw new YouTubeFetchException(YouTubeFetchException.Reason.UNAVAILABLE);
        }
        String json = response.body();
        Matcher title = OEMBED_TITLE.matcher(json);
        Matcher thumb = OEMBED_THUMB.matcher(json);
        return item(videoId,
                title.find() ? cleanUnicodeEscapes(title.group(1)) : videoId,
                "",
                thumb.find() ? thumb.group(1).replace("\\/", "/") : thumbnail(videoId),
                1);
    }

    /** Sends a GET; 429 → QUOTA; I/O failure → UNAVAILABLE; other statuses are returned to the caller. */
    private HttpResponse<String> get(String url, Duration timeout) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .timeout(timeout)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429) {
                log.warn("YouTube fetch hit the rate limit (429)");
                throw new YouTubeFetchException(YouTubeFetchException.Reason.QUOTA);
            }
            return response;
        } catch (IOException e) {
            log.warn("YouTube fetch failed: {}", e.getClass().getSimpleName());
            throw new YouTubeFetchException(YouTubeFetchException.Reason.UNAVAILABLE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new YouTubeFetchException(YouTubeFetchException.Reason.UNAVAILABLE);
        }
    }

    private List<YouTubeLectureItem> parsePlaylistPage(String html, String playlistId) {
        List<YouTubeLectureItem> list = new ArrayList<>();
        if (html == null) return list;
        Set<String> seen = new HashSet<>();
        Matcher matcher = VIDEO_ITEM_PATTERN.matcher(html);
        int order = 1;
        while (matcher.find()) {
            String id = matcher.group(1).trim();
            if (!id.equals(playlistId) && seen.add(id)) {
                list.add(item(id, cleanUnicodeEscapes(matcher.group(2).trim()), "", thumbnail(id), order++));
            }
        }
        return list;
    }

    private List<YouTubeLectureItem> parseRss(String xml) {
        List<YouTubeLectureItem> list = new ArrayList<>();
        if (xml == null) return list;
        Matcher entries = ENTRY_PATTERN.matcher(xml);
        int order = 1;
        while (entries.find()) {
            String entry = entries.group(1);
            Matcher id = YT_VIDEO_ID_PATTERN.matcher(entry);
            if (!id.find() || id.group(1).isBlank()) continue;
            String videoId = id.group(1).trim();
            Matcher title = TITLE_PATTERN.matcher(entry);
            Matcher desc = MEDIA_DESC_PATTERN.matcher(entry);
            String description = desc.find() ? cleanXmlEntities(desc.group(1).trim()) : "";
            list.add(item(videoId,
                    title.find() ? cleanXmlEntities(title.group(1).trim()) : videoId,
                    description.length() > 250 ? description.substring(0, 250) + "..." : description,
                    thumbnail(videoId),
                    order++));
        }
        return list;
    }

    private static YouTubeLectureItem item(String videoId, String title, String description, String thumb, int order) {
        return new YouTubeLectureItem(videoId, title, description, "https://www.youtube.com/watch?v=" + videoId, thumb, 0, order);
    }

    private static String thumbnail(String videoId) {
        return "https://img.youtube.com/vi/" + videoId + "/hqdefault.jpg";
    }

    private static String cleanXmlEntities(String input) {
        if (input == null) return "";
        return input.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'");
    }

    private static String cleanUnicodeEscapes(String input) {
        if (input == null) return "";
        return input.replace("\\u0026", "&").replace("\\\"", "\"").replace("\\'", "'");
    }
}
