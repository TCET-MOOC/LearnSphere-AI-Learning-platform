package com.MOOC.OnlineLearningPlatfrom;

import com.MOOC.OnlineLearningPlatfrom.Config.DemoDataSeeder;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Lecture;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.LectureRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.ModuleRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetailsService;
import com.MOOC.OnlineLearningPlatfrom.support.PostgresIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * H-01: the demo seed must produce canonical {@code CourseContent} (A-05), not legacy lectures only.
 * V5 copied lectures into content at migration time, but the seeder runs after Flyway, so its
 * lectures had no canonical rows and the player, descriptor, transcripts and outline were empty.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoSeedCanonicalContentTests extends PostgresIntegrationTest {

    @Autowired private DemoDataSeeder demoDataSeeder;
    @Autowired private CourseRepository courseRepository;
    @Autowired private LectureRepository lectureRepository;
    @Autowired private ModuleRepository moduleRepository;
    @Autowired private CourseContentRepository courseContentRepository;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("Every seeded lecture has exactly one canonical YouTube content item in one module")
    void seededLecturesHaveCanonicalContent() {
        for (String title : List.of(DemoDataSeeder.CS201_TITLE, DemoDataSeeder.AI301_TITLE)) {
            Course course = courseRepository.findFirstByTitle(title).orElseThrow();
            List<Lecture> lectures = lectureRepository.findByCourse_IdOrderByNumberAsc(course.getId());
            assertThat(lectures).as("%s lectures", title).isNotEmpty();

            assertThat(moduleRepository.findByCourse_Id(course.getId())).as("%s modules", title).hasSize(1);
            List<CourseContent> contents =
                    courseContentRepository.findByModule_Course_IdOrderByModule_PositionAscPositionAsc(course.getId());
            assertThat(contents).as("%s content items", title).hasSameSizeAs(lectures);

            for (int i = 0; i < lectures.size(); i++) {
                Lecture lecture = lectures.get(i);
                CourseContent content = contents.get(i);
                assertThat(content.getLegacyLectureId()).isEqualTo(lecture.getId());
                assertThat(content.getTitle()).isEqualTo(lecture.getTitle());
                assertThat(content.getPosition()).isEqualTo(lecture.getNumber());
                assertThat(content.getDurationSeconds()).isEqualTo(lecture.getDuration());
                assertThat(content.getContentType()).isEqualTo("VIDEO");
                assertThat(content.getSourceType()).isEqualTo("YOUTUBE");
                assertThat(content.getMediaStatus()).isEqualTo("READY");
                assertThat(content.getProviderVideoId()).matches("[A-Za-z0-9_-]{11}");
                assertThat(lecture.getVideoUrl()).contains("/embed/" + content.getProviderVideoId());
            }
        }
    }

    @Test
    @DisplayName("Re-running the seeder adds no module or content (deterministic reset)")
    void seederIsIdempotentForContent() throws Exception {
        long modules = moduleRepository.count();
        long contents = courseContentRepository.count();

        demoDataSeeder.run();

        assertThat(moduleRepository.count()).isEqualTo(modules);
        assertThat(courseContentRepository.count()).isEqualTo(contents);
    }

    @Test
    @DisplayName("The enrolled demo student gets a YouTube playback descriptor for the first CS201 lesson")
    void enrolledDemoStudentCanPlayFirstLesson() throws Exception {
        Course cs201 = courseRepository.findFirstByTitle(DemoDataSeeder.CS201_TITLE).orElseThrow();
        CourseContent first = courseContentRepository
                .findByModule_Course_IdOrderByModule_PositionAscPositionAsc(cs201.getId()).get(0);

        mockMvc.perform(get("/api/contents/" + first.getContentId() + "/playback")
                        .with(user(userDetailsService.loadUserByUsername(DemoDataSeeder.STUDENT_EMAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceType").value("YOUTUBE"))
                .andExpect(jsonPath("$.providerVideoId").value(first.getProviderVideoId()));
    }
}
