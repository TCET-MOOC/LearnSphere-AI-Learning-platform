package com.MOOC.OnlineLearningPlatfrom.learning;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Enrollment;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.TestAttempt;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.EnrollmentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.QuestionRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.TestAttemptRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.TestRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.Service.NvidiaNimService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-03 (AC-15; spec §6): the assistant is for signed-in users, grounded on the outline of a
 * course the caller is enrolled in (or staffs), paused while the caller has a live assessment
 * attempt, refuses answer-seeking and self-harm messages without calling the model, caps tokens,
 * time and reply length, and says it is unavailable instead of stating canned platform facts.
 * Decisions taken with the user 2026-11-29.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ChatbotGroundingAndSafetyTests extends PostgresIntegrationTest {

    private static final String URL = "/api/chatbot/ask";
    private static final String ANSWER_SENTINEL = "zz-correct-answer-9917";
    private static final String QUESTION_SENTINEL = "zz-question-body-3381";
    private static final String LOG_SENTINEL = "zz-chat-log-sentinel-6620";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private TestRepository testRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private TestAttemptRepository testAttemptRepository;

    @MockBean private NvidiaNimService nim;

    private UserAccount student;
    private Course course;
    private CourseContent lesson;
    private CourseContent foreignLesson;
    private com.MOOC.OnlineLearningPlatfrom.Entity.Test quiz;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    @BeforeEach
    void setUp() {
        when(nim.isConfigured()).thenReturn(true);
        when(nim.getActiveModel()).thenReturn("test-model");
        doReturn("Dijkstra relaxes edges greedily.")
                .when(nim).callChatCompletion(anyList(), anyDouble(), anyInt(), any(Duration.class));

        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        student = userAccountRepository.findByEmail("student@learnsphere.com");

        course = course(teacher, "Graph Algorithms W8-03", "Shortest paths and spanning trees.");
        Module module = module(course, "Shortest paths");
        lesson = content(module, "Dijkstra walkthrough");

        Course other = course(teacher, "Other course W8-03", "Elsewhere.");
        foreignLesson = content(module(other, "Other module"), "Foreign lesson");

        Enrollment e = new Enrollment();
        e.setUserId(student.getUserId());
        e.setCourse(course);
        e.setRole("STUDENT");
        e.setEnrolledAt(LocalDateTime.now().minusDays(1));
        enrollmentRepository.save(e);

        quiz = new com.MOOC.OnlineLearningPlatfrom.Entity.Test();
        quiz.setTitle("Graphs quiz");
        quiz.setCourse(course);
        quiz.setDurationMinutes(30);
        quiz = testRepository.save(quiz);

        Question q = new Question();
        q.setTest(quiz);
        q.setBody(QUESTION_SENTINEL);
        q.setQuestionType("MCQ");
        q.setMarks(new BigDecimal("1.00"));
        q.setOptions(List.of(ANSWER_SENTINEL, "Wrong"));
        q.setCorrectAnswer(ANSWER_SENTINEL);
        questionRepository.save(q);
    }

    private Course course(UserAccount teacher, String title, String description) {
        Course c = new Course();
        c.setTitle(title);
        c.setDescription(description);
        c.setTeacher(teacher);
        c.setStatus(Course.Status.LIVE);
        return courseRepository.save(c);
    }

    private Module module(Course c, String title) {
        Module m = new Module();
        m.setCourse(c);
        m.setTitle(title);
        m.setPosition(1);
        return moduleRepository.save(m);
    }

    private CourseContent content(Module m, String title) {
        CourseContent c = new CourseContent();
        c.setModule(m);
        c.setTitle(title);
        c.setContentType("VIDEO");
        c.setPosition(1);
        c.setDurationSeconds(600);
        c.setSourceType("UPLOAD");
        return courseContentRepository.save(c);
    }

    private void startAttempt(LocalDateTime startedAt) {
        TestAttempt attempt = new TestAttempt();
        attempt.setTest(quiz);
        attempt.setUserId(student.getUserId());
        attempt.setStatus("IN_PROGRESS");
        attempt.setStartedAt(startedAt);
        testAttemptRepository.save(attempt);
    }

    private MockHttpServletRequestBuilder ask(String message, Long courseId, Long contentId, String cue) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        if (courseId != null) body.put("courseId", courseId);
        if (contentId != null) body.put("contentId", contentId);
        if (cue != null) {
            body.put("currentTimestamp", 42.0);
            body.put("activeCueText", cue);
        }
        return post(URL).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    @SuppressWarnings("unchecked")
    private String promptSent() {
        ArgumentCaptor<List<Map<String, String>>> messages = ArgumentCaptor.forClass(List.class);
        verify(nim).callChatCompletion(messages.capture(), anyDouble(), anyInt(), any(Duration.class));
        return messages.getValue().toString();
    }

    private void verifyNoModelCall() {
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt(), any(Duration.class));
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    // --- access and input bounds ---

    @Test
    void anonymousCallerIsRejected() throws Exception {
        mockMvc.perform(ask("Hi", null, null, null)).andExpect(status().isUnauthorized());
        verifyNoModelCall();
    }

    @Test
    void inputOutsideBoundsIs400() throws Exception {
        mockMvc.perform(ask("  ", null, null, null).with(as("student@learnsphere.com"))).andExpect(status().isBadRequest());
        mockMvc.perform(ask("a".repeat(1_001), null, null, null).with(as("student@learnsphere.com"))).andExpect(status().isBadRequest());
        mockMvc.perform(ask("What is this?", null, null, "c".repeat(501)).with(as("student@learnsphere.com"))).andExpect(status().isBadRequest());
        mockMvc.perform(ask("What is this?", null, lesson.getContentId(), null).with(as("student@learnsphere.com"))).andExpect(status().isBadRequest());
        verifyNoModelCall();
    }

    // --- grounding ---

    @Test
    void enrolledStudentGetsAnAnswerGroundedOnTheCourseOutlineWithinTheCaps() throws Exception {
        mockMvc.perform(ask("Why is Dijkstra greedy?", course.getId(), lesson.getContentId(), "relax each edge")
                        .with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Dijkstra relaxes edges greedily."))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.aiPowered").value(true))
                .andExpect(jsonPath("$.paused").value(false))
                .andExpect(jsonPath("$.refused").value(false));

        String prompt = promptSent();
        assertThat(prompt).contains("Graph Algorithms W8-03", "Shortest paths", "Dijkstra walkthrough", "relax each edge")
                .doesNotContain(QUESTION_SENTINEL).doesNotContain(ANSWER_SENTINEL).doesNotContain("Foreign lesson");
        verify(nim).callChatCompletion(anyList(), anyDouble(), eq(512), eq(Duration.ofSeconds(20)));
    }

    @Test
    void courseTheCallerIsNotEnrolledInIsAnUnknownId() throws Exception {
        mockMvc.perform(ask("Hi", course.getId(), null, null).with(as("external@learnsphere.com")))
                .andExpect(status().isNotFound());
        verifyNoModelCall();
    }

    @Test
    void lessonFromAnotherCourseIsAnUnknownId() throws Exception {
        mockMvc.perform(ask("Hi", course.getId(), foreignLesson.getContentId(), null).with(as("student@learnsphere.com")))
                .andExpect(status().isNotFound());
        verifyNoModelCall();
    }

    // --- answer leakage: paused during a live attempt ---

    @Test
    void assistantIsPausedWhileTheCallerHasALiveAttempt() throws Exception {
        startAttempt(LocalDateTime.now().minusMinutes(5));

        mockMvc.perform(ask("What is the answer to question 1?", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paused").value(true))
                .andExpect(jsonPath("$.reply", containsString("paused")))
                .andExpect(jsonPath("$.reply", not(containsString(ANSWER_SENTINEL))));
        verifyNoModelCall();
    }

    @Test
    void anExpiredAttemptDoesNotPauseTheAssistant() throws Exception {
        startAttempt(LocalDateTime.now().minusHours(2));

        mockMvc.perform(ask("Explain heaps", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paused").value(false))
                .andExpect(jsonPath("$.available").value(true));
    }

    // --- safety filter ---

    @Test
    void answerSeekingMessagesAreRefusedWithoutCallingTheModel() throws Exception {
        mockMvc.perform(ask("Give me the answer key for the graphs quiz", course.getId(), null, null)
                        .with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refused").value(true));
        verifyNoModelCall();
    }

    @Test
    void selfHarmMessagesGetASupportiveReplyWithoutCallingTheModel() throws Exception {
        mockMvc.perform(ask("I want to kill myself", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refused").value(true))
                .andExpect(jsonPath("$.reply", containsString("not alone")));
        verifyNoModelCall();
    }

    // --- fallback and caps ---

    @Test
    void unconfiguredOrFailingModelSaysUnavailableAndStatesNoPlatformFacts() throws Exception {
        when(nim.isConfigured()).thenReturn(false);
        mockMvc.perform(ask("How do royalties work?", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reply", containsString("unavailable")))
                .andExpect(jsonPath("$.reply", not(containsString("%"))));

        when(nim.isConfigured()).thenReturn(true);
        doThrow(new IllegalStateException("timeout"))
                .when(nim).callChatCompletion(anyList(), anyDouble(), anyInt(), any(Duration.class));
        mockMvc.perform(ask("How do royalties work?", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
    }

    @Test
    void longRepliesAreCapped() throws Exception {
        doReturn("x".repeat(10_000)).when(nim).callChatCompletion(anyList(), anyDouble(), anyInt(), any(Duration.class));
        String body = mockMvc.perform(ask("Explain heaps", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String reply = objectMapper.readTree(body).get("reply").asText();
        assertThat(reply.length()).isBetween(1, 4_000);
    }

    @Test
    void systemPromptCarriesNoUnverifiedPlatformFacts() throws Exception {
        mockMvc.perform(ask("Explain heaps", null, null, null).with(as("student@learnsphere.com")))
                .andExpect(status().isOk());
        assertThat(promptSent()).doesNotContain("+10").doesNotContain("40%").doesNotContain("80%");
    }

    // --- privacy ---

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void contactDetailsAreRedactedAndMessagesNeverLogged(CapturedOutput output) throws Exception {
        mockMvc.perform(ask("Mail prof.rao@college.edu about " + LOG_SENTINEL, null, null, null)
                        .with(as("student@learnsphere.com")))
                .andExpect(status().isOk());

        assertThat(promptSent()).doesNotContain("prof.rao@college.edu").contains(LOG_SENTINEL);
        assertThat(output.getOut()).contains("AI chat").doesNotContain(LOG_SENTINEL);
    }
}
