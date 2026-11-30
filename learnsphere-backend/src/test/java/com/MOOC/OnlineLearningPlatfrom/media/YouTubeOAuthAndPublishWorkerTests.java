package com.MOOC.OnlineLearningPlatfrom.media;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.MediaPublishJob;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.StoredFile;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Entity.YouTubeChannelConnection;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.MediaPublishJobRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.StoredFileRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.YouTubeChannelConnectionRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.Service.impl.YouTubePublishProcessor;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-02: the YouTube connection is a real OAuth authorization-code flow (Google replaced by
 * {@link FakeGoogleYouTubeClient}), the callback is authenticated by the signed one-time state
 * (Google's redirect carries no bearer token), tokens are stored encrypted, and PENDING publish jobs
 * are really uploaded by the worker instead of waiting forever.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class YouTubeOAuthAndPublishWorkerTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private StoredFileRepository storedFileRepository;
    @Autowired private YouTubeChannelConnectionRepository connectionRepository;
    @Autowired private MediaPublishJobRepository jobRepository;
    @Autowired private YouTubePublishProcessor processor;
    @Autowired private FakeGoogleYouTubeClient google;

    @Value("${app.upload.dir}") private String uploadDir;
    @Value("${app.youtube.oauth.client-id}") private String clientId;
    @Value("${app.youtube.oauth.redirect-uri}") private String redirectUri;

    private UserAccount teacher;
    private UserAccount otherTeacher;
    private CourseContent uploadContent;
    private final byte[] videoBytes = {0, 0, 0, 32, 'f', 't', 'y', 'p', 'h', '0', '2'};

    @BeforeEach
    void setUp() throws Exception {
        google.reset();
        teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        otherTeacher = userAccountRepository.findByEmail("pending@learnsphere.com");

        Course course = new Course();
        course.setTitle("H-02 Publishing");
        course.setPrice(BigDecimal.ZERO);
        course.setTeacher(teacher);
        course.setStatus(Course.Status.LIVE);
        course = courseRepository.save(course);

        Module module = new Module();
        module.setCourse(course);
        module.setTitle("Module 1");
        module.setPosition(1);
        module = moduleRepository.save(module);

        String fileKey = UUID.randomUUID().toString().replace("-", "");
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(String.valueOf(teacher.getUserId()));
        Files.createDirectories(dir);
        Files.write(dir.resolve(fileKey + ".mp4"), videoBytes);
        StoredFile stored = new StoredFile();
        stored.setFileKey(fileKey);
        stored.setOwnerId(teacher.getUserId());
        stored.setOriginalFilename("lecture.mp4");
        stored.setContentType("video/mp4");
        stored.setSizeBytes((long) videoBytes.length);
        stored.setStoragePath(teacher.getUserId() + "/" + fileKey + ".mp4");
        storedFileRepository.save(stored);

        uploadContent = new CourseContent();
        uploadContent.setModule(module);
        uploadContent.setContentType("VIDEO");
        uploadContent.setTitle("Recorded Lecture 1");
        uploadContent.setSourceType("UPLOAD");
        uploadContent.setStorageKey(fileKey);
        uploadContent.setMimeType("video/mp4");
        uploadContent.setPosition(1);
        uploadContent.setMediaStatus("READY");
        uploadContent = courseContentRepository.save(uploadContent);
    }

    private RequestPostProcessor as(UserAccount account) {
        return user(userDetailsService.loadUserByUsername(account.getEmail()));
    }

    private String connectState(UserAccount account) throws Exception {
        String body = mockMvc.perform(post("/api/teacher/media/youtube/connect").with(as(account)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.state");
    }

    private void connect(UserAccount account) throws Exception {
        mockMvc.perform(get("/api/teacher/media/youtube/callback")
                        .param("code", "code-" + account.getUserId())
                        .param("state", connectState(account)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Connect URL uses the configured Google client and redirect URI, not literals")
    void connectUrlUsesConfiguredClient() throws Exception {
        mockMvc.perform(post("/api/teacher/media/youtube/connect").with(as(teacher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authUrl", containsString("client_id=" + URLEncoder.encode(clientId, StandardCharsets.UTF_8))))
                .andExpect(jsonPath("$.authUrl", containsString("redirect_uri=" + URLEncoder.encode(redirectUri, StandardCharsets.UTF_8))))
                .andExpect(jsonPath("$.authUrl", not(containsString("learnsphere-youtube-client"))));
    }

    @Test
    @DisplayName("Google's redirect (no bearer token) connects the teacher named in the signed state, with the real channel")
    void callbackWithoutLoginConnectsStateOwnerWithGoogleChannel() throws Exception {
        String state = connectState(teacher);

        mockMvc.perform(get("/api/teacher/media/youtube/callback").param("code", "abc").param("state", state))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.channelId").value(FakeGoogleYouTubeClient.CHANNEL_ID))
                .andExpect(jsonPath("$.channelTitle").value(FakeGoogleYouTubeClient.CHANNEL_TITLE));

        YouTubeChannelConnection connection = connectionRepository.findByUserId(teacher.getUserId()).orElseThrow();
        assertThat(connection.getChannelId()).isEqualTo(FakeGoogleYouTubeClient.CHANNEL_ID);
        assertThat(connection.getEncryptedRefreshToken()).isNotBlank().doesNotContain("fake-refresh-abc");
        assertThat(connection.getAccessToken()).isNotBlank().doesNotContain("fake-access-abc");
    }

    @Test
    @DisplayName("A signed-in user cannot complete another teacher's OAuth state")
    void callbackBySomeoneElseIsRefused() throws Exception {
        String state = connectState(teacher);

        mockMvc.perform(get("/api/teacher/media/youtube/callback").with(as(otherTeacher))
                        .param("code", "abc").param("state", state))
                .andExpect(status().isForbidden());

        assertThat(connectionRepository.findByUserId(teacher.getUserId())).isEmpty();
        assertThat(connectionRepository.findByUserId(otherTeacher.getUserId())).isEmpty();
    }

    @Test
    @DisplayName("When Google refuses the code, nothing is stored and the caller gets 502")
    void refusedCodeStoresNothing() throws Exception {
        String state = connectState(teacher);

        mockMvc.perform(get("/api/teacher/media/youtube/callback")
                        .param("code", FakeGoogleYouTubeClient.REFUSED_CODE).param("state", state))
                .andExpect(status().isBadGateway());

        assertThat(connectionRepository.findByUserId(teacher.getUserId())).isEmpty();
    }

    @Test
    @DisplayName("The worker uploads a PENDING job with a refreshed token and records the YouTube id")
    void workerUploadsPendingJob() throws Exception {
        connect(teacher);
        String body = mockMvc.perform(post("/api/teacher/contents/" + uploadContent.getContentId() + "/youtube-publish")
                        .with(as(teacher)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        Long jobId = ((Number) JsonPath.read(body, "$.jobId")).longValue();

        assertThat(processor.processPending()).isEqualTo(1);

        MediaPublishJob job = jobRepository.findById(jobId).orElseThrow();
        assertThat(job.getStatus()).isEqualTo("COMPLETED");
        assertThat(job.getYoutubeVideoId()).isEqualTo(FakeGoogleYouTubeClient.VIDEO_ID);
        assertThat(courseContentRepository.findById(uploadContent.getContentId()).orElseThrow().getProviderVideoId())
                .isEqualTo(FakeGoogleYouTubeClient.VIDEO_ID);
        assertThat(google.lastUploadTitle()).isEqualTo("Recorded Lecture 1");
        assertThat(google.lastUploadBytes()).isEqualTo(videoBytes);
        assertThat(google.lastUploadAccessToken()).isEqualTo("fake-access-refreshed-from-fake-refresh-code-" + teacher.getUserId());
        assertThat(processor.processPending()).as("nothing left to do").isZero();
    }

    @Test
    @DisplayName("A failed upload marks the job FAILED with Google's reason and leaves the content unchanged")
    void workerRecordsFailure() throws Exception {
        connect(teacher);
        String body = mockMvc.perform(post("/api/teacher/contents/" + uploadContent.getContentId() + "/youtube-publish")
                        .with(as(teacher)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        Long jobId = ((Number) JsonPath.read(body, "$.jobId")).longValue();
        google.failNextUpload();

        processor.processPending();

        MediaPublishJob job = jobRepository.findById(jobId).orElseThrow();
        assertThat(job.getStatus()).isEqualTo("FAILED");
        assertThat(job.getErrorMessage()).contains("quotaExceeded");
        assertThat(courseContentRepository.findById(uploadContent.getContentId()).orElseThrow().getProviderVideoId()).isNull();
    }
}
