package com.MOOC.OnlineLearningPlatfrom.curriculum;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Module;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Iterator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-11 (A-29; BR-28; AC-25, AC-29; NFR-02/03): the public outline of a LIVE course — modules,
 * then item title, type, length and whether it is the preview — with no media source, key or URL
 * field at all; any other status or an unknown id is the same 404; public cache with ETag/304,
 * invalidated by curriculum and preview edits; a constant number of statements per request.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PublicCourseOutlineTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private jakarta.persistence.EntityManager entityManager;

    private UserAccount teacher;
    private Course course;
    private CourseContent intro;
    private CourseContent notes;

    @BeforeEach
    void setUp() {
        teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
        course = course("Outline W8-11", Course.Status.LIVE);
        Module week1 = module(course, "Week 1", 1);
        module(course, "Week 2 (coming soon)", 2);
        intro = content(week1, "Intro video", "VIDEO", 420, 1);
        intro.setSourceType("YOUTUBE");
        intro.setProviderVideoId("secretvideo");
        intro.setFilePath("https://www.youtube.com/watch?v=secretvideo");
        courseContentRepository.save(intro);
        notes = content(week1, "Notes", "PDF", 0, 2);
        notes.setStorageKey("secret-key-w811");
        courseContentRepository.save(notes);
        course.setPreviewContentId(intro.getContentId());
        courseRepository.save(course);
    }

    private Course course(String title, Course.Status status) {
        Course c = new Course();
        c.setTitle(title);
        c.setTeacher(teacher);
        c.setStatus(status);
        c.setPrice(BigDecimal.ZERO);
        return courseRepository.save(c);
    }

    private Module module(Course c, String title, int pos) {
        Module m = new Module();
        m.setCourse(c);
        m.setTitle(title);
        m.setPosition(pos);
        return moduleRepository.save(m);
    }

    private CourseContent content(Module m, String title, String type, int seconds, int pos) {
        CourseContent c = new CourseContent();
        c.setModule(m);
        c.setTitle(title);
        c.setContentType(type);
        c.setDurationSeconds(seconds);
        c.setPosition(pos);
        return courseContentRepository.save(c);
    }

    private JsonNode outline(Long id) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/courses/{id}/outline", id))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static void assertOnlyKeys(JsonNode node, String... allowed) {
        Iterator<String> names = node.fieldNames();
        java.util.Set<String> ok = java.util.Set.of(allowed);
        while (names.hasNext()) {
            String n = names.next();
            assertThat(ok).as("unexpected field " + n).contains(n);
        }
    }

    @Test
    void liveOutlineHasModulesItemsAndThePreviewFlagOnly() throws Exception {
        JsonNode o = outline(course.getId());

        assertThat(o.get("courseId").asLong()).isEqualTo(course.getId());
        JsonNode modules = o.get("modules");
        assertThat(modules).hasSize(2);
        assertThat(modules.get(0).get("title").asText()).isEqualTo("Week 1");
        assertThat(modules.get(1).get("items")).isEmpty();
        JsonNode first = modules.get(0).get("items").get(0);
        assertThat(first.get("title").asText()).isEqualTo("Intro video");
        assertThat(first.get("type").asText()).isEqualTo("VIDEO");
        assertThat(first.get("durationSeconds").asInt()).isEqualTo(420);
        assertThat(first.get("isPreview").asBoolean()).isTrue();
        assertThat(modules.get(0).get("items").get(1).get("isPreview").asBoolean()).isFalse();

        assertOnlyKeys(o, "courseId", "modules");
        assertOnlyKeys(modules.get(0), "moduleId", "title", "position", "items");
        assertOnlyKeys(first, "contentId", "title", "type", "durationSeconds", "position", "isPreview");
        assertThat(o.toString()).doesNotContain("secretvideo").doesNotContain("secret-key-w811").doesNotContain("youtube.com");
    }

    @Test
    void anyOtherStatusOrUnknownIdIsTheSame404() throws Exception {
        String unknown = notFoundDetail(999_999_999L);
        for (Course.Status s : new Course.Status[]{Course.Status.DRAFT, Course.Status.PENDING, Course.Status.ARCHIVED}) {
            assertThat(notFoundDetail(course("Hidden " + s, s).getId())).isEqualTo(unknown);
        }
    }

    private String notFoundDetail(Long id) throws Exception {
        MvcResult r = mockMvc.perform(get("/api/courses/{id}/outline", id)).andExpect(status().isNotFound()).andReturn();
        JsonNode body = objectMapper.readTree(r.getResponse().getContentAsString());
        return body.get("code").asText() + "|" + body.get("detail").asText();
    }

    @Test
    void outlineIsCachedWithEtagAndInvalidatedByCurriculumAndPreviewEdits() throws Exception {
        MvcResult first = mockMvc.perform(get("/api/courses/{id}/outline", course.getId())).andExpect(status().isOk()).andReturn();
        String etag = first.getResponse().getHeader("ETag");
        assertThat(first.getResponse().getHeader("Cache-Control")).contains("public").contains("max-age=60");
        mockMvc.perform(get("/api/courses/{id}/outline", course.getId()).header("If-None-Match", etag))
                .andExpect(status().isNotModified());

        mockMvc.perform(put("/api/contents/{id}", intro.getContentId())
                        .with(user(userDetailsService.loadUserByUsername("teacher@learnsphere.com")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Intro video (updated)\"}"))
                .andExpect(status().isOk());
        assertThat(outline(course.getId()).get("modules").get(0).get("items").get(0).get("title").asText())
                .isEqualTo("Intro video (updated)");

        mockMvc.perform(put("/api/teacher/courses/{id}", course.getId())
                        .with(user(userDetailsService.loadUserByUsername("teacher@learnsphere.com")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"previewContentId\":null}"))
                .andExpect(status().isOk());
        assertThat(outline(course.getId()).get("modules").get(0).get("items").get(0).get("isPreview").asBoolean()).isFalse();
    }

    @Test
    void outlineCostsAConstantNumberOfStatements() throws Exception {
        Course big = course("Big W8-11", Course.Status.LIVE);
        for (int m = 1; m <= 6; m++) {
            Module mod = module(big, "M" + m, m);
            for (int i = 1; i <= 3; i++) content(mod, "L" + m + "." + i, "VIDEO", 60, i);
        }
        entityManager.flush(); // fixture inserts must not be counted against the first request
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mockMvc.perform(get("/api/courses/{id}/outline", course.getId())).andExpect(status().isOk());
        long small = stats.getPrepareStatementCount();
        stats.clear();
        mockMvc.perform(get("/api/courses/{id}/outline", big.getId())).andExpect(status().isOk());
        long large = stats.getPrepareStatementCount();

        assertThat(large).isEqualTo(small).isLessThanOrEqualTo(3);
    }
}
