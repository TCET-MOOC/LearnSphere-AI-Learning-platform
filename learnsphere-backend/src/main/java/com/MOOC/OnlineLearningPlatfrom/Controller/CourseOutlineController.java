package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Service.CourseOutlineService;
import com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/** W8-11: public outline (GET /api/courses/** is permitAll). Cached ≤ 60 s with an ETag (AC-29). */
@RestController
public class CourseOutlineController {

    private final CourseOutlineService outlineService;
    private final PublicCacheService publicCacheService;

    public CourseOutlineController(CourseOutlineService outlineService, PublicCacheService publicCacheService) {
        this.outlineService = outlineService;
        this.publicCacheService = publicCacheService;
    }

    @GetMapping("/api/courses/{id}/outline")
    public ResponseEntity<CourseOutlineService.Outline> outline(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        PublicCacheService.CacheResult<CourseOutlineService.Outline> cached =
                publicCacheService.getCourseOutline(id, () -> outlineService.outline(id));
        CacheControl cache = CacheControl.maxAge(60, TimeUnit.SECONDS).cachePublic().staleWhileRevalidate(30, TimeUnit.SECONDS);
        if (ifNoneMatch != null && ifNoneMatch.replace("W/", "").trim().equals(cached.etag())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(cached.etag()).cacheControl(cache).build();
        }
        return ResponseEntity.ok().eTag(cached.etag()).cacheControl(cache).body(cached.data());
    }
}
