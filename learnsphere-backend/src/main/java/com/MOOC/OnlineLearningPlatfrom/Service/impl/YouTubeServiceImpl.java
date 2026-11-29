package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeCatalogClient;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeCatalogClient.YouTubeFetchException;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * W2-09/W8-04 (A-05; spec §6): imports YouTube playlists or single videos into canonical
 * {@code CourseContent} ({@code sourceType=YOUTUBE}, {@code providerVideoId}). Videos the course
 * already has, or that repeat in the playlist, are skipped. Upstream failures surface as clear
 * errors through {@link YouTubeFetchException}; no lectures are ever invented.
 */
@Service
public class YouTubeServiceImpl implements YouTubeService {

    private static final Pattern PLAYLIST_ID_PATTERN = Pattern.compile("[?&]list=([a-zA-Z0-9_-]+)");
    private static final Pattern VIDEO_ID_PATTERN = Pattern.compile("(?:v=|/embed/|youtu\\.be/|/v/|/e/|watch\\?v=)([a-zA-Z0-9_-]{11})");
    private static final Pattern PLAIN_ID = Pattern.compile("[a-zA-Z0-9_-]+");

    private final ModuleRepository moduleRepository;
    private final CourseContentRepository courseContentRepository;
    private final OwnershipService ownershipService;
    private final YouTubeCatalogClient catalog;
    private final PublicCacheService publicCacheService;

    @Autowired
    public YouTubeServiceImpl(ModuleRepository moduleRepository,
                              CourseContentRepository courseContentRepository,
                              OwnershipService ownershipService,
                              YouTubeCatalogClient catalog,
                              @Autowired(required = false) PublicCacheService publicCacheService) {
        this.moduleRepository = moduleRepository;
        this.courseContentRepository = courseContentRepository;
        this.ownershipService = ownershipService;
        this.catalog = catalog;
        this.publicCacheService = publicCacheService;
    }

    @Override
    public PlaylistImportResponse importPlaylist(String playlistUrlOrId) {
        if (playlistUrlOrId == null || playlistUrlOrId.isBlank()) {
            throw new BadRequestException("Please provide a valid YouTube Video or Playlist URL.");
        }
        String trimmed = playlistUrlOrId.trim();

        Matcher list = PLAYLIST_ID_PATTERN.matcher(trimmed);
        if (list.find()) {
            return playlist(list.group(1));
        }
        Matcher video = VIDEO_ID_PATTERN.matcher(trimmed);
        if (video.find()) {
            YouTubeLectureItem item = catalog.fetchVideo(video.group(1));
            return new PlaylistImportResponse(item.videoId(), item.title(), "YouTube Video", List.of(item), 1);
        }
        if (PLAIN_ID.matcher(trimmed).matches()) {
            return playlist(trimmed);
        }
        throw new BadRequestException("Could not extract a valid YouTube Playlist or Video ID from the provided link.");
    }

    private PlaylistImportResponse playlist(String playlistId) {
        List<YouTubeLectureItem> items = catalog.fetchPlaylist(playlistId);
        if (items == null || items.isEmpty()) {
            throw new YouTubeFetchException(YouTubeFetchException.Reason.NOT_FOUND);
        }
        return new PlaylistImportResponse(playlistId, "YouTube Playlist (" + items.size() + " videos)",
                "YouTube", items, items.size());
    }

    @Override
    @Transactional
    public PlaylistImportResponse importPlaylist(PlaylistImportRequest request, CustomUserDetails principal) {
        if (request == null || request.playlistUrl() == null || request.playlistUrl().trim().isEmpty()) {
            throw new BadRequestException("Please provide a valid YouTube Video or Playlist URL.");
        }
        // Ownership first, so a foreign course never costs an upstream call.
        Course course = request.courseId() == null ? null : ownershipService.requireCourseStaff(request.courseId(), principal);
        Module targetModule = course == null ? null : targetModule(course, request.moduleId());

        PlaylistImportResponse raw = importPlaylist(request.playlistUrl());
        if (course == null) {
            return raw;
        }
        if (targetModule.getModuleId() == null) {
            targetModule.setTitle(raw.playlistTitle());
            targetModule = moduleRepository.save(targetModule);
        }

        Set<String> present = new HashSet<>();
        for (CourseContent c : courseContentRepository.findByModule_Course_IdOrderByModule_PositionAscPositionAsc(course.getId())) {
            if (c.getProviderVideoId() != null) present.add(c.getProviderVideoId());
        }

        int nextPosition = courseContentRepository.findByModule_ModuleIdOrderByPositionAsc(targetModule.getModuleId()).size() + 1;
        List<ImportedContentDto> imported = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (YouTubeLectureItem item : raw.lectures()) {
            if (!present.add(item.videoId())) {
                if (!skipped.contains(item.videoId())) skipped.add(item.videoId());
                continue;
            }
            CourseContent content = new CourseContent();
            content.setModule(targetModule);
            content.setContentType("VIDEO");
            content.setTitle(item.title());
            content.setSourceType("YOUTUBE");
            content.setProviderVideoId(item.videoId());
            content.setFilePath("https://www.youtube.com/watch?v=" + item.videoId());
            content.setMediaStatus("READY");
            content.setDurationSeconds(item.durationSeconds());
            content.setPosition(nextPosition++);
            content = courseContentRepository.save(content);
            imported.add(new ImportedContentDto(content.getContentId(), targetModule.getModuleId(), content.getTitle(),
                    content.getContentType(), content.getFilePath(), content.getDurationSeconds(), content.getPosition()));
        }

        if (publicCacheService != null && !imported.isEmpty()) {
            publicCacheService.invalidateCourse(course.getId());
        }
        return new PlaylistImportResponse(raw.playlistId(), raw.playlistTitle(), raw.channelTitle(),
                raw.lectures(), raw.totalLectures(), imported, skipped);
    }

    /** The requested module (must belong to the course), else the first module, else a new unsaved one. */
    private Module targetModule(Course course, Long moduleId) {
        if (moduleId != null) {
            Module module = moduleRepository.findById(moduleId)
                    .orElseThrow(() -> new ResourceNotFoundException("Module not found with id: " + moduleId));
            if (module.getCourse() == null || !module.getCourse().getId().equals(course.getId())) {
                throw new ResourceNotFoundException("Module does not belong to course " + course.getId());
            }
            return module;
        }
        List<Module> modules = moduleRepository.findByCourse_IdOrderByPositionAsc(course.getId());
        if (!modules.isEmpty()) return modules.get(0);
        Module created = new Module();
        created.setCourse(course);
        created.setTitle("Course Curriculum");
        created.setPosition(1);
        return created;
    }
}
