package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.MediaPublishJob;
import com.MOOC.OnlineLearningPlatfrom.Entity.YouTubeChannelConnection;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ConflictException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.MediaPublishJobRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.YouTubeChannelConnectionRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import com.MOOC.OnlineLearningPlatfrom.Service.GoogleYouTubeClient;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubeOAuthSettings;
import com.MOOC.OnlineLearningPlatfrom.Service.YouTubePublishService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Transactional
public class YouTubePublishServiceImpl implements YouTubePublishService {

    private final YouTubeChannelConnectionRepository connectionRepository;
    private final MediaPublishJobRepository jobRepository;
    private final CourseContentRepository courseContentRepository;
    private final OwnershipService ownershipService;
    private final String jwtSecret;
    private final YouTubeOAuthSettings settings;
    private final GoogleYouTubeClient google;
    private final YouTubeTokenCipher tokenCipher;

    private final Set<String> usedNonces = Collections.newSetFromMap(new ConcurrentHashMap<>());

    public YouTubePublishServiceImpl(
            YouTubeChannelConnectionRepository connectionRepository,
            MediaPublishJobRepository jobRepository,
            CourseContentRepository courseContentRepository,
            OwnershipService ownershipService,
            @Value("${app.jwt.secret}") String jwtSecret,
            YouTubeOAuthSettings settings,
            GoogleYouTubeClient google,
            YouTubeTokenCipher tokenCipher) {
        this.connectionRepository = connectionRepository;
        this.jobRepository = jobRepository;
        this.courseContentRepository = courseContentRepository;
        this.ownershipService = ownershipService;
        this.jwtSecret = jwtSecret;
        this.settings = settings;
        this.google = google;
        this.tokenCipher = tokenCipher;
    }

    /** H-02: an optional integration fails closed instead of simulating Google. */
    private void requireConfigured() {
        if (!settings.isConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "YouTube publishing is not configured");
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    @Override
    public ConnectResponseDto getConnectUrl(CustomUserDetails principal) {
        requireConfigured();
        Long userId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        long exp = Instant.now().plusSeconds(600).getEpochSecond(); // 10 min
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String payload = userId + ":" + exp + ":" + nonce;
        String sig = computeHmac(payload);
        String state = payload + ":" + sig;

        String authUrl = settings.authUri() + "?"
                + "client_id=" + enc(settings.clientId())
                + "&redirect_uri=" + enc(settings.redirectUri())
                + "&response_type=code"
                + "&scope=" + enc(YouTubeOAuthSettings.SCOPES)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&state=" + enc(state);

        return new ConnectResponseDto(authUrl, state);
    }

    @Override
    public ConnectionDto handleCallback(String code, String state, CustomUserDetails principal) {
        requireConfigured();
        // H-02: Google's redirect is a top-level navigation without the in-memory bearer token, so the
        // teacher is the one named in the signed, expiring, single-use state. A signed-in caller must match.
        Long userId = validateState(state);
        if (principal != null && principal.getUser() != null && !userId.equals(principal.getUser().getUserId())) {
            throw new AccessDeniedException("OAuth state belongs to another user");
        }

        GoogleYouTubeClient.Tokens tokens;
        GoogleYouTubeClient.Channel channel;
        try {
            tokens = google.exchangeCode(code);
            if (tokens.refreshToken() == null || tokens.refreshToken().isBlank()) {
                throw new GoogleYouTubeClient.GoogleApiException("Google returned no refresh token");
            }
            channel = google.myChannel(tokens.accessToken());
        } catch (GoogleYouTubeClient.GoogleApiException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "YouTube connection failed: " + e.getMessage());
        }

        YouTubeChannelConnection connection = connectionRepository.findByUserId(userId)
                .orElseGet(YouTubeChannelConnection::new);

        connection.setUserId(userId);
        connection.setChannelId(channel.id());
        connection.setChannelTitle(channel.title());
        connection.setEncryptedRefreshToken(tokenCipher.encrypt(tokens.refreshToken()));
        connection.setAccessToken(tokenCipher.encrypt(tokens.accessToken()));
        connection.setTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(0, tokens.expiresInSeconds())));
        connection.setConnectedAt(LocalDateTime.now());

        connection = connectionRepository.save(connection);

        return new ConnectionDto(true, connection.getChannelId(), connection.getChannelTitle(), connection.getConnectedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public ConnectionDto getConnectionStatus(CustomUserDetails principal) {
        Long userId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        return connectionRepository.findByUserId(userId)
                .map(conn -> new ConnectionDto(true, conn.getChannelId(), conn.getChannelTitle(), conn.getConnectedAt()))
                .orElse(new ConnectionDto(false, null, null, null));
    }

    @Override
    public void disconnectChannel(CustomUserDetails principal) {
        Long userId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        connectionRepository.findByUserId(userId).ifPresent(connectionRepository::delete);
    }

    @Override
    public PublishJobResponseDto startPublish(Long contentId, PublishJobRequestDto request, CustomUserDetails principal) {
        ownershipService.requireContentStaff(contentId, principal);
        requireConfigured();

        CourseContent content = courseContentRepository.findById(contentId)
                .orElseThrow(() -> new ResourceNotFoundException("Content not found: " + contentId));

        if (!"VIDEO".equalsIgnoreCase(content.getContentType()) || !"UPLOAD".equalsIgnoreCase(content.getSourceType())
                || content.getStorageKey() == null || content.getStorageKey().isBlank()) {
            throw new BadRequestException("Only local UPLOAD video content can be published to YouTube");
        }

        Long teacherId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        connectionRepository.findByUserId(teacherId)
                .orElseThrow(() -> new BadRequestException("No connected YouTube channel found for teacher"));

        List<MediaPublishJob> activeJobs = jobRepository.findByContentIdAndStatusIn(contentId, List.of("PENDING", "UPLOADING"));
        if (!activeJobs.isEmpty()) {
            throw new ConflictException("An active publish job is already in progress for this content");
        }

        if (request != null && request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            Optional<MediaPublishJob> existing = jobRepository.findByTeacherIdAndContentIdAndIdempotencyKey(
                    teacherId, contentId, request.idempotencyKey());
            if (existing.isPresent()) {
                return toDto(existing.get());
            }
        }

        MediaPublishJob job = new MediaPublishJob();
        job.setContentId(contentId);
        job.setTeacherId(teacherId);
        job.setStatus("PENDING");
        job.setPrivacyStatus(request != null && request.privacyStatus() != null && !request.privacyStatus().isBlank()
                ? request.privacyStatus() : "unlisted");
        job.setIdempotencyKey(request != null ? request.idempotencyKey() : null);

        job = jobRepository.save(job);
        return toDto(job);
    }

    @Override
    @Transactional(readOnly = true)
    public PublishJobResponseDto getJob(Long jobId, CustomUserDetails principal) {
        MediaPublishJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Publish job not found: " + jobId));

        Long currentUserId = principal != null && principal.getUser() != null ? principal.getUser().getUserId() : 0L;
        if (!ownershipService.isAdmin(principal) && !job.getTeacherId().equals(currentUserId)) {
            throw new ResourceNotFoundException("Publish job not found: " + jobId);
        }

        return toDto(job);
    }

    /** Returns the user id the state was issued to. */
    private Long validateState(String state) {
        if (state == null || state.isBlank()) {
            throw new AccessDeniedException("Missing OAuth state");
        }
        String[] parts = state.split(":", -1);
        if (parts.length != 4) {
            throw new AccessDeniedException("Invalid OAuth state format");
        }

        long exp;
        try {
            exp = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            throw new AccessDeniedException("Invalid state expiry");
        }

        if (Instant.now().getEpochSecond() > exp) {
            throw new AccessDeniedException("OAuth state token has expired");
        }

        String payload = parts[0] + ":" + parts[1] + ":" + parts[2];
        String expectedSig = computeHmac(payload);
        if (!MessageDigest.isEqual(expectedSig.getBytes(StandardCharsets.UTF_8), parts[3].getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("Invalid OAuth state signature");
        }

        String nonce = parts[2];
        if (!usedNonces.add(nonce)) {
            throw new BadRequestException("OAuth state token has already been used");
        }
        try {
            return Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            throw new AccessDeniedException("Invalid OAuth state user");
        }
    }

    private String computeHmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("HMAC computation failed", e);
        }
    }

    private PublishJobResponseDto toDto(MediaPublishJob job) {
        return new PublishJobResponseDto(
                job.getJobId(),
                job.getContentId(),
                job.getStatus(),
                job.getYoutubeVideoId(),
                job.getErrorMessage(),
                job.getCreatedAt()
        );
    }
}
