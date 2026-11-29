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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * W8-05 (spec §7 p95 &lt; 1 s on seed data; NFR-02; PLAN §6.2): the public catalogue is a
 * {@code PageResponse}; every search word must match; relevance order is stable; non-admins only ever
 * see LIVE courses (a {@code teacherId} filter no longer exposes drafts); a page costs a constant
 * number of SQL statements; and search stays inside the latency budget.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CatalogueSearchAndPaginationTests extends PostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private UserAccount teacher;

    private RequestPostProcessor as(String email) {
        return user(userDetailsService.loadUserByUsername(email));
    }

    @BeforeEach
    void setUp() {
        teacher = userAccountRepository.findByEmail("teacher@learnsphere.com");
    }

    private Course course(String title, String description, Course.Status status, BigDecimal price) {
        Course c = new Course();
        c.setTitle(title);
        c.setDescription(description);
        c.setTeacher(teacher);
        c.setStatus(status);
        c.setPrice(price);
        return courseRepository.save(c);
    }

    private Course live(String title, String description) {
        return course(title, description, Course.Status.LIVE, BigDecimal.ZERO);
    }

    private JsonNode page(MockHttpServletRequestBuilder request) throws Exception {
        String body = mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private static List<String> titles(JsonNode page) {
        List<String> out = new ArrayList<>();
        page.get("content").forEach(n -> out.add(n.get("title").asText()));
        return out;
    }

    // --- envelope and bounds ---

    @Test
    void catalogueIsAPageResponse() throws Exception {
        live("zqenv one", null);
        live("zqenv two", null);
        live("zqenv three", null);

        JsonNode first = page(get("/api/courses").param("search", "zqenv").param("size", "2").param("sort", "title"));
        assertThat(first.get("page").asInt()).isZero();
        assertThat(first.get("size").asInt()).isEqualTo(2);
        assertThat(first.get("totalElements").asLong()).isEqualTo(3);
        assertThat(first.get("totalPages").asInt()).isEqualTo(2);
        JsonNode second = page(get("/api/courses").param("search", "zqenv").param("size", "2").param("sort", "title").param("page", "1"));

        List<String> all = new ArrayList<>(titles(first));
        all.addAll(titles(second));
        assertThat(all).containsExactly("zqenv one", "zqenv three", "zqenv two");
    }

    @Test
    void pageSizeAndSortOutsideBoundsAre400() throws Exception {
        mockMvc.perform(get("/api/courses").param("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/courses").param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/courses").param("page", "-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/courses").param("sort", "price; drop")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/courses").param("price", "CHEAP")).andExpect(status().isBadRequest());
    }

    // --- search and relevance ---

    @Test
    void everyWordMustMatchAndRelevanceIsStable() throws Exception {
        live("Graphs zqrel", "zqrel heaps explained");          // description match only
        live("heaps and zqrel", "Notes");                        // all words in title, not as a phrase
        live("zqrel heaps", "Intro");                            // phrase in title
        live("zqrel trees", "Nothing about the other word");     // missing a word

        JsonNode first = page(get("/api/courses").param("search", "zqrel heaps"));
        assertThat(titles(first)).containsExactly("zqrel heaps", "heaps and zqrel", "Graphs zqrel");
        assertThat(titles(page(get("/api/courses").param("search", "zqrel heaps")))).isEqualTo(titles(first));

        JsonNode none = page(get("/api/courses").param("search", "zqrel nosuchword"));
        assertThat(none.get("totalElements").asLong()).isZero();
        assertThat(none.get("content")).isEmpty();
    }

    @Test
    void priceFilterRunsOnTheServer() throws Exception {
        course("zqprice free", null, Course.Status.LIVE, BigDecimal.ZERO);
        course("zqprice paid", null, Course.Status.LIVE, new BigDecimal("499.00"));

        assertThat(titles(page(get("/api/courses").param("search", "zqprice").param("price", "FREE")))).containsExactly("zqprice free");
        assertThat(titles(page(get("/api/courses").param("search", "zqprice").param("price", "PAID")))).containsExactly("zqprice paid");
    }

    // --- visibility ---

    @Test
    void nonAdminsOnlyEverSeeLiveCoursesEvenByTeacher() throws Exception {
        live("zqvis live", null);
        course("zqvis draft", null, Course.Status.DRAFT, BigDecimal.ZERO);
        course("zqvis pending", null, Course.Status.PENDING, BigDecimal.ZERO);

        assertThat(titles(page(get("/api/courses").param("search", "zqvis").param("teacherId", String.valueOf(teacher.getUserId())))))
                .containsExactly("zqvis live");
        assertThat(titles(page(get("/api/courses").param("search", "zqvis").param("status", "DRAFT").with(as("student@learnsphere.com")))))
                .isEmpty();

        mockMvc.perform(get("/api/courses").param("search", "zqvis").param("status", "PENDING").with(as("admin@learnsphere.com")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andExpect(jsonPath("$.content[0].title").value("zqvis pending"));
    }

    // --- cost and latency ---

    private long statementsFor(MockHttpServletRequestBuilder request) throws Exception {
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        mockMvc.perform(request).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void aPageCostsAConstantNumberOfStatementsAndCountsCanonicalContent() throws Exception {
        for (int i = 0; i < 12; i++) {
            Course c = live("zqcost " + i, null);
            Module m = new Module();
            m.setCourse(c);
            m.setTitle("M");
            m.setPosition(1);
            m = moduleRepository.save(m);
            for (int j = 0; j < 2; j++) {
                CourseContent content = new CourseContent();
                content.setModule(m);
                content.setTitle("L" + j);
                content.setContentType("VIDEO");
                content.setPosition(j + 1);
                courseContentRepository.save(content);
            }
        }

        long three = statementsFor(get("/api/courses").param("search", "zqcost").param("size", "3"));
        long twelve = statementsFor(get("/api/courses").param("search", "zqcost").param("size", "12"));
        assertThat(twelve).as("statements for 12 vs 3 courses").isEqualTo(three).isLessThanOrEqualTo(5);

        JsonNode p = page(get("/api/courses").param("search", "zqcost").param("size", "1"));
        assertThat(p.get("content").get(0).get("lectureCount").asLong()).isEqualTo(2);
    }

    @Test
    void searchStaysInsideTheLatencyBudget() throws Exception {
        for (int i = 0; i < 300; i++) {
            live("zqperf course " + i + " topic" + (i % 17), "Description about topic" + (i % 23) + " and more words");
        }
        List<Long> millis = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            long start = System.nanoTime();
            // A different query each time so the 60 s public cache cannot answer it.
            mockMvc.perform(get("/api/courses").param("search", "zqperf topic" + (i % 17)).param("page", String.valueOf(i % 2)))
                    .andExpect(status().isOk());
            millis.add((System.nanoTime() - start) / 1_000_000);
        }
        Collections.sort(millis);
        long p95 = millis.get((int) Math.ceil(millis.size() * 0.95) - 1);
        System.out.println("W8-05 catalogue search p95 over 300 courses: " + p95 + " ms");
        assertThat(p95).isLessThan(1_000);
    }
}
