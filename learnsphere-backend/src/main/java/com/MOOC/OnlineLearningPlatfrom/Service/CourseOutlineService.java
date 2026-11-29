package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * W8-11 (A-29; BR-28; AC-25): the public outline of a LIVE course in three projection statements
 * (course, modules, items). Items carry title, type, length, position and the preview flag only —
 * no source, key or URL. Any other status or an unknown id is the same not-found.
 */
@Service
public class CourseOutlineService {

    public record Item(Long contentId, String title, String type, int durationSeconds, int position, boolean isPreview) {}
    public record ModuleOutline(Long moduleId, String title, int position, List<Item> items) {}
    public record Outline(Long courseId, List<ModuleOutline> modules) {}

    private final EntityManager entityManager;

    public CourseOutlineService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public Outline outline(Long courseId) {
        List<Object[]> course = entityManager.createQuery(
                        "select c.status, c.previewContentId from Course c where c.id = :id", Object[].class)
                .setParameter("id", courseId).getResultList();
        if (course.isEmpty() || course.get(0)[0] != Course.Status.LIVE) {
            throw new ResourceNotFoundException("Course not found");
        }
        Long previewId = (Long) course.get(0)[1];

        Map<Long, ModuleOutline> modules = new LinkedHashMap<>();
        for (Object[] m : entityManager.createQuery(
                        "select m.moduleId, m.title, m.position from Module m where m.course.id = :id order by m.position, m.moduleId",
                        Object[].class)
                .setParameter("id", courseId).getResultList()) {
            modules.put((Long) m[0], new ModuleOutline((Long) m[0], (String) m[1], intOf(m[2]), new ArrayList<>()));
        }
        for (Object[] i : entityManager.createQuery(
                        "select c.contentId, m.moduleId, c.title, c.contentType, c.durationSeconds, c.position "
                                + "from CourseContent c join c.module m where m.course.id = :id order by m.position, c.position, c.contentId",
                        Object[].class)
                .setParameter("id", courseId).getResultList()) {
            ModuleOutline module = modules.get((Long) i[1]);
            if (module == null) continue;
            Long contentId = (Long) i[0];
            module.items().add(new Item(contentId, (String) i[2], (String) i[3], intOf(i[4]), intOf(i[5]),
                    contentId.equals(previewId)));
        }
        return new Outline(courseId, new ArrayList<>(modules.values()));
    }

    private static int intOf(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }
}
