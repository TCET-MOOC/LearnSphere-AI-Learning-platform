package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Dto.CourseResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Dto.PageResponse;
import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * W8-05 (spec §7; NFR-02; PLAN §6.2): the public catalogue as a {@link PageResponse}. Every search
 * word must appear in the title or description; {@code relevance} ranks the whole phrase in the
 * title first, then all words in the title, then description matches, ties broken by newest id, so
 * the order is stable. Non-admins only ever see LIVE courses. One page costs three statements:
 * count, page (teacher and department joined), and canonical content counts.
 */
@Service
public class CourseCatalogueService {

    public static final int MAX_SIZE = 100;
    public static final int DEFAULT_SIZE = 20;

    public enum Price { FREE, PAID }
    public enum Sort { RELEVANCE, NEWEST, TITLE }

    /** Validated catalogue request; {@link #cacheKey()} covers every field that changes the result. */
    public record Query(String search, String department, Long teacherId, Course.Status status,
                        Price price, int page, int size, Sort sort) {
        public String cacheKey() {
            return String.join("|", String.valueOf(status), String.valueOf(department), String.valueOf(teacherId),
                    String.valueOf(search), String.valueOf(price), String.valueOf(page), String.valueOf(size), sort.name());
        }
    }

    private final CourseRepository courseRepository;
    private final CourseContentRepository courseContentRepository;

    public CourseCatalogueService(CourseRepository courseRepository, CourseContentRepository courseContentRepository) {
        this.courseRepository = courseRepository;
        this.courseContentRepository = courseContentRepository;
    }

    /** Parses and bounds the raw parameters (400 on anything out of range). Non-admins are pinned to LIVE. */
    public Query parse(String search, String department, Long teacherId, String status, String price,
                       Integer page, Integer size, String sort, boolean admin) {
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 0) throw new BadRequestException("page must be 0 or more.");
        if (s < 1 || s > MAX_SIZE) throw new BadRequestException("size must be between 1 and " + MAX_SIZE + ".");

        Course.Status parsedStatus = Course.Status.LIVE;
        if (status != null && !status.isBlank()) {
            try {
                parsedStatus = Course.Status.valueOf(status.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Unknown status: " + status);
            }
        }
        // Non-admins asking for anything but LIVE get an empty page, never other statuses.
        Course.Status effective = admin || parsedStatus == Course.Status.LIVE ? parsedStatus : null;

        Price parsedPrice = null;
        if (price != null && !price.isBlank()) {
            try {
                parsedPrice = Price.valueOf(price.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("price must be FREE or PAID.");
            }
        }

        String q = search == null || search.isBlank() ? null : search.trim().toLowerCase(Locale.ROOT);
        Sort parsedSort;
        if (sort == null || sort.isBlank()) {
            parsedSort = q == null ? Sort.NEWEST : Sort.RELEVANCE;
        } else {
            try {
                parsedSort = Sort.valueOf(sort.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("sort must be relevance, newest or title.");
            }
        }
        String dept = department == null || department.isBlank() ? null : department.trim();
        return new Query(q, dept, teacherId, effective, parsedPrice, p, s, parsedSort);
    }

    @Transactional(readOnly = true)
    public PageResponse<CourseResponseDto> search(Query query) {
        if (query.status() == null) {
            return new PageResponse<>(List.of(), query.page(), query.size(), 0, 0);
        }
        Page<Course> page = courseRepository.findAll(specification(query), PageRequest.of(query.page(), query.size()));

        Map<Long, Long> counts = new HashMap<>();
        List<Long> ids = page.getContent().stream().map(Course::getId).toList();
        if (!ids.isEmpty()) {
            for (Object[] row : courseContentRepository.countByCourseIds(ids)) {
                counts.put((Long) row[0], (Long) row[1]);
            }
        }
        return PageResponse.from(page.map(c -> CourseResponseDto.from(c, counts.getOrDefault(c.getId(), 0L))));
    }

    private static Specification<Course> specification(Query query) {
        return (root, cq, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.equal(root.get("status"), query.status()));

            if (query.teacherId() != null) {
                where.add(cb.equal(root.get("teacher").get("userId"), query.teacherId()));
            }
            if (query.department() != null) {
                Long deptId = parseLong(query.department());
                if (deptId != null) {
                    where.add(cb.equal(root.get("department").get("departmentId"), deptId));
                } else {
                    var dept = root.join("department", JoinType.LEFT);
                    String label = query.department().toLowerCase(Locale.ROOT);
                    where.add(cb.or(cb.equal(cb.lower(root.get("departmentLabel")), label),
                            cb.equal(cb.lower(dept.get("name")), label)));
                }
            }
            if (query.price() == Price.FREE) {
                where.add(cb.or(cb.isNull(root.get("price")), cb.equal(root.get("price"), BigDecimal.ZERO)));
            } else if (query.price() == Price.PAID) {
                where.add(cb.greaterThan(root.get("price"), BigDecimal.ZERO));
            }

            Expression<String> title = cb.lower(cb.coalesce(root.get("title"), ""));
            Expression<String> description = cb.lower(cb.coalesce(root.get("description"), ""));
            String[] words = query.search() == null ? new String[0] : query.search().split("\\s+");
            List<Predicate> allWordsInTitle = new ArrayList<>();
            for (String word : words) {
                String pattern = "%" + escapeLike(word) + "%";
                where.add(cb.or(cb.like(title, pattern, '\\'), cb.like(description, pattern, '\\')));
                allWordsInTitle.add(cb.like(title, pattern, '\\'));
            }

            // Ordering only for the page query, not the count query.
            if (cq.getResultType() != Long.class && cq.getResultType() != long.class) {
                switch (query.sort()) {
                    case TITLE -> cq.orderBy(cb.asc(title), cb.asc(root.get("id")));
                    case NEWEST -> cq.orderBy(cb.desc(root.get("id")));
                    case RELEVANCE -> {
                        if (words.length == 0) {
                            cq.orderBy(cb.desc(root.get("id")));
                        } else {
                            Expression<Integer> rank = cb.<Integer>selectCase()
                                    .when(cb.like(title, "%" + escapeLike(query.search()) + "%", '\\'), 0)
                                    .when(cb.and(allWordsInTitle.toArray(new Predicate[0])), 1)
                                    .otherwise(2);
                            cq.orderBy(cb.asc(rank), cb.desc(root.get("id")));
                        }
                    }
                }
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static Long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
