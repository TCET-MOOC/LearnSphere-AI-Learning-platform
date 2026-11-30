package com.MOOC.OnlineLearningPlatfrom.assessment;

import com.MOOC.OnlineLearningPlatfrom.Entity.ContentTranscript;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.Question;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.ContentTranscriptRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.QuestionRepository;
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

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-01 (A-12; spec §6): AI quiz generation is a teacher tool. Model output is validated item by
 * item, capped, and saved as MCQ {@link Question}s whose options live in {@code extra}; an
 * unavailable model degrades to an empty, labelled result (never invented questions); and neither
 * the transcript nor the raw model output reaches the logs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AiQuizGenerationTests extends PostgresIntegrationTest {

    private static final String URL = "/api/ai/extract-questions";
    private static final String SECRET = "zz-transcript-sentinel-7731";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private TestRepository testRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private ContentTranscriptRepository transcriptRepository;

    @MockBean private NvidiaNimService nim;

    private com.MOOC.OnlineLearningPlatfrom.Entity.Test ownTest;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    @BeforeEach
    void setUp() {
        when(nim.isConfigured()).thenReturn(true);
        when(nim.getActiveModel()).thenReturn("test-model");

        UserAccount teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        Course course = new Course();
        course.setTitle("AI Quiz Course W8-01");
        course.setDescription("Fixture");
        course.setTeacher(teacher);
        course.setStatus(Course.Status.DRAFT);
        course = courseRepository.save(course);

        ownTest = new com.MOOC.OnlineLearningPlatfrom.Entity.Test();
        ownTest.setTitle("Generated quiz");
        ownTest.setCourse(course);
        ownTest.setDurationMinutes(15);
        ownTest = testRepository.save(ownTest);
    }

    private MockHttpServletRequestBuilder request(Map<String, Object> body) throws Exception {
        return post(URL).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private Map<String, Object> body(String transcript, Integer count, Long testId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("transcript", transcript);
        if (count != null) body.put("count", count);
        if (testId != null) body.put("testId", testId);
        return body;
    }

    private void modelReturns(String raw) {
        doReturn(raw).when(nim).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    private static String item(String question, List<String> options, Object correctIndex) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("question", question);
        m.put("options", options);
        m.put("correctIndex", correctIndex);
        m.put("explanation", "Because.");
        return new ObjectMapper().writeValueAsString(m);
    }

    // --- access ---

    @Test
    void anonymousCallerIsRejected() throws Exception {
        mockMvc.perform(request(body("Heaps and graphs", 3, null)))
                .andExpect(status().isUnauthorized());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    @Test
    void studentIsForbidden() throws Exception {
        mockMvc.perform(request(body("Heaps and graphs", 3, null)).with(as("student@learnsphere.com")))
                .andExpect(status().isForbidden());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    @Test
    void anotherTeachersTestIsAnUnknownIdAndTheModelIsNeverCalled() throws Exception {
        mockMvc.perform(request(body("Heaps and graphs", 3, ownTest.getTestId())).with(as("pending@learnsphere.com")))
                .andExpect(status().isNotFound());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
        assertThat(questionRepository.findByTest_TestId(ownTest.getTestId())).isEmpty();
    }

    // --- input caps ---

    @Test
    void blankTranscriptIs400() throws Exception {
        mockMvc.perform(request(body("   ", 3, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void overlongTranscriptIs400() throws Exception {
        mockMvc.perform(request(body("a".repeat(20_001), 3, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    @Test
    void countOutsideOneToTenIs400() throws Exception {
        mockMvc.perform(request(body("Heaps", 0, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(request(body("Heaps", 11, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    // --- output validation and caps ---

    @Test
    void invalidItemsAreDroppedAndValidOnesComeBackInQuestionShape() throws Exception {
        modelReturns("```json\n[" + String.join(",",
                item("Which structure backs Dijkstra?", List.of("Heap", "Stack", "Queue", "Trie"), 0),
                item("Correct index out of range?", List.of("A", "B"), 5),
                item("Duplicate options?", List.of("Same", "same ", "Other"), 2),
                item("One option only?", List.of("Only"), 0),
                item("", List.of("A", "B"), 0),
                item("Index is not a number?", List.of("A", "B"), "first")
        ) + "]\n```");

        mockMvc.perform(request(body("Dijkstra uses a heap.", 5, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiPowered").value(true))
                .andExpect(jsonPath("$.model").value("test-model"))
                .andExpect(jsonPath("$.saved").value(false))
                .andExpect(jsonPath("$.rejected").value(5))
                .andExpect(jsonPath("$.questions", hasSize(1)))
                .andExpect(jsonPath("$.questions[0].body").value("Which structure backs Dijkstra?"))
                .andExpect(jsonPath("$.questions[0].questionType").value("MCQ"))
                .andExpect(jsonPath("$.questions[0].options", hasSize(4)))
                .andExpect(jsonPath("$.questions[0].correctIndex").value(0))
                .andExpect(jsonPath("$.questions[0].correctAnswer").value("Heap"))
                .andExpect(jsonPath("$.questions[0].explanation").value("Because."));
    }

    @Test
    void outputIsCappedAtTheRequestedCount() throws Exception {
        StringBuilder raw = new StringBuilder("[");
        for (int i = 0; i < 8; i++) {
            if (i > 0) raw.append(',');
            raw.append(item("Question number " + i + "?", List.of("Yes", "No"), 1));
        }
        modelReturns(raw.append(']').toString());

        mockMvc.perform(request(body("Yes or no.", 2, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(2)));
    }

    // --- persistence into Question.extra ---

    @Test
    void withATestIdValidQuestionsAreSavedWithOptionsInExtra() throws Exception {
        modelReturns("[" + String.join(",",
                item("Which structure backs Dijkstra?", List.of("Heap", "Stack", "Queue"), 0),
                item("Broken?", List.of("A"), 0),
                item("Negative weights allowed?", List.of("Yes", "No"), 1)
        ) + "]");

        mockMvc.perform(request(body("Dijkstra notes", 3, ownTest.getTestId())).with(as("teacher@learnsphere.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.saved").value(true))
                .andExpect(jsonPath("$.questions", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].questionId").isNumber());

        List<Question> saved = questionRepository.findByTest_TestId(ownTest.getTestId());
        assertThat(saved).hasSize(2);
        Question first = saved.stream().filter(q -> q.getBody().startsWith("Which")).findFirst().orElseThrow();
        assertThat(first.getQuestionType()).isEqualTo("MCQ");
        assertThat(first.getCorrectAnswer()).isEqualTo("Heap");
        assertThat(objectMapper.readValue(first.getExtra(), List.class)).containsExactly("Heap", "Stack", "Queue");
        assertThat(first.getMarks()).isEqualByComparingTo("1");
    }

    // --- graceful unavailability ---

    @Test
    void unconfiguredModelReturnsAnEmptyLabelledResultAndSavesNothing() throws Exception {
        when(nim.isConfigured()).thenReturn(false);

        mockMvc.perform(request(body("Dijkstra notes", 3, ownTest.getTestId())).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiPowered").value(false))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.saved").value(false))
                .andExpect(jsonPath("$.questions", hasSize(0)));
        assertThat(questionRepository.findByTest_TestId(ownTest.getTestId())).isEmpty();
    }

    @Test
    void modelFailureOrUnparseableOutputDegradesToEmpty() throws Exception {
        when(nim.callChatCompletion(anyList(), anyDouble(), anyInt())).thenThrow(new RuntimeException("upstream 502"));
        mockMvc.perform(request(body("Dijkstra notes", 3, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.questions", hasSize(0)));

        modelReturns("Sorry, I can't help with that.");
        mockMvc.perform(request(body("Dijkstra notes", 3, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aiPowered").value(true))
                .andExpect(jsonPath("$.questions", hasSize(0)));
    }

    // --- prompt hygiene ---

    @Test
    @SuppressWarnings("unchecked")
    void contactDetailsAreRedactedFromThePromptSentToTheModel() throws Exception {
        modelReturns("[]");
        mockMvc.perform(request(body("Mail prof.rao@college.edu or call +91 98765 43210 about heaps.", 3, null))
                        .with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk());

        ArgumentCaptor<List<Map<String, String>>> messages = ArgumentCaptor.forClass(List.class);
        verify(nim).callChatCompletion(messages.capture(), anyDouble(), anyInt());
        String prompt = messages.getValue().toString();
        assertThat(prompt).contains("about heaps").doesNotContain("prof.rao@college.edu").doesNotContain("98765");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void logsCarryCountsButNeverTheTranscriptOrRawModelOutput(CapturedOutput output) throws Exception {
        modelReturns("not json " + SECRET);
        mockMvc.perform(request(body("Lecture text " + SECRET, 3, null)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk());

        assertThat(output.getOut()).contains("AI quiz generation").doesNotContain(SECRET);
    }

    // --- W8-16: generate from a lesson's stored transcript by contentId ---

    /** A lesson in the fixture course (owned by teacher@), optionally with a stored transcript. */
    private CourseContent lessonWithTranscript(String text) {
        Module module = new Module();
        module.setCourse(ownTest.getCourse());
        module.setTitle("Week 1");
        module.setPosition(1);
        module = moduleRepository.save(module);
        CourseContent lesson = new CourseContent();
        lesson.setModule(module);
        lesson.setContentType("VIDEO");
        lesson.setTitle("Dijkstra");
        lesson.setPosition(1);
        lesson = courseContentRepository.save(lesson);
        if (text != null) {
            ContentTranscript row = new ContentTranscript();
            row.setContentId(lesson.getContentId());
            row.setTranscriptText(text);
            row.setUpdatedAt(LocalDateTime.now());
            transcriptRepository.save(row);
        }
        return lesson;
    }

    private Map<String, Object> byContent(Long contentId, Integer count) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contentId", contentId);
        if (count != null) body.put("count", count);
        return body;
    }

    @Test
    @SuppressWarnings("unchecked")
    void courseStaffGenerateFromTheStoredTranscriptByContentId() throws Exception {
        CourseContent lesson = lessonWithTranscript("Stored notes: Dijkstra relaxes edges with a heap.");
        modelReturns("[" + item("Which structure backs Dijkstra?", List.of("Heap", "Stack"), 0) + "]");

        mockMvc.perform(request(byContent(lesson.getContentId(), 1)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions", hasSize(1)));

        ArgumentCaptor<List<Map<String, String>>> messages = ArgumentCaptor.forClass(List.class);
        verify(nim).callChatCompletion(messages.capture(), anyDouble(), anyInt());
        assertThat(messages.getValue().toString()).contains("Dijkstra relaxes edges with a heap.");
    }

    @Test
    void aForeignTeachersContentIdIs404BeforeAnyModelCall() throws Exception {
        CourseContent lesson = lessonWithTranscript("Someone else's lecture.");
        mockMvc.perform(request(byContent(lesson.getContentId(), 3)).with(as("pending@learnsphere.com")))
                .andExpect(status().isNotFound());
        mockMvc.perform(request(byContent(999_999_999L, 3)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isNotFound());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }

    @Test
    void contentIdWithTextOrWithoutAStoredTranscriptIs400() throws Exception {
        CourseContent bare = lessonWithTranscript(null);
        mockMvc.perform(request(byContent(bare.getContentId(), 3)).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());

        Map<String, Object> both = byContent(lessonWithTranscript("Stored").getContentId(), 3);
        both.put("transcript", "Pasted text too");
        mockMvc.perform(request(both).with(as("teacher@learnsphere.com")))
                .andExpect(status().isBadRequest());
        verify(nim, never()).callChatCompletion(anyList(), anyDouble(), anyInt());
    }
}
