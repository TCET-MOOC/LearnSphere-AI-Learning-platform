package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Service.InstructorProfileService;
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

/** W8-12: public instructor profile (SCR-62). Cached ≤ 60 s with an ETag (AC-29). */
@RestController
public class InstructorProfileController {

    private final InstructorProfileService profileService;
    private final PublicCacheService publicCacheService;

    public InstructorProfileController(InstructorProfileService profileService, PublicCacheService publicCacheService) {
        this.profileService = profileService;
        this.publicCacheService = publicCacheService;
    }

    @GetMapping("/api/instructors/{id}")
    public ResponseEntity<InstructorProfileService.Profile> profile(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch) {
        PublicCacheService.CacheResult<InstructorProfileService.Profile> cached =
                publicCacheService.getInstructorProfile(id, () -> profileService.profile(id));
        CacheControl cache = CacheControl.maxAge(60, TimeUnit.SECONDS).cachePublic().staleWhileRevalidate(30, TimeUnit.SECONDS);
        if (ifNoneMatch != null && ifNoneMatch.replace("W/", "").trim().equals(cached.etag())) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(cached.etag()).cacheControl(cache).build();
        }
        return ResponseEntity.ok().eTag(cached.etag()).cacheControl(cache).body(cached.data());
    }
}
