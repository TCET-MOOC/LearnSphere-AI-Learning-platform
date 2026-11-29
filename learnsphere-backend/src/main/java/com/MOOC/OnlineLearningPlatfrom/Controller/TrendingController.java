package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Dto.TrendingCourseDto;
import com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService;
import com.MOOC.OnlineLearningPlatfrom.Service.TrendingService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * W8-06: public trending snapshot (GET is permitAll under /api/courses/**). Cached ≤ 60 s with an
 * ETag; invalidated after commit on enrolment and rating writes ({@code PublicReadInvalidationListener}).
 */
@RestController
public class TrendingController {

    private final TrendingService trendingService;
    private final PublicCacheService publicCacheService;

    public TrendingController(TrendingService trendingService, PublicCacheService publicCacheService) {
        this.trendingService = trendingService;
        this.publicCacheService = publicCacheService;
    }

    @GetMapping("/api/courses/trending")
    public ResponseEntity<List<TrendingCourseDto>> getTrending(
            @RequestParam(required = false) Integer limit,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        int n = trendingService.validateLimit(limit);
        PublicCacheService.CacheResult<List<TrendingCourseDto>> cached =
                publicCacheService.getTrending(n, () -> trendingService.trending(n));
        CacheControl cache = CacheControl.maxAge(60, TimeUnit.SECONDS).cachePublic().staleWhileRevalidate(30, TimeUnit.SECONDS);
        if (ifNoneMatch != null && ifNoneMatch.replace("W/", "").trim().equals(cached.etag())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(cached.etag()).cacheControl(cache).build();
        }
        return ResponseEntity.ok().eTag(cached.etag()).cacheControl(cache).body(cached.data());
    }
}
