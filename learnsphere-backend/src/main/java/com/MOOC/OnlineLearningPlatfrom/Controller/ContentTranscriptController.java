package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Entity.ContentTranscript;
import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.ContentTranscriptRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * W8-04 (A-05; spec §6): teacher-provided transcripts, one per content item. Course staff write
 * (foreign content → 404); enrolled students and staff read (others → 404). Both are
 * {@code private, no-store}. Decided with the user 2026-11-29.
 */
@RestController
public class ContentTranscriptController {

    public static final int MAX_TRANSCRIPT_CHARS = 100_000;

    private final ContentTranscriptRepository transcriptRepository;
    private final CourseContentRepository courseContentRepository;
    private final OwnershipService ownershipService;

    public ContentTranscriptController(ContentTranscriptRepository transcriptRepository,
                                       CourseContentRepository courseContentRepository,
                                       OwnershipService ownershipService) {
        this.transcriptRepository = transcriptRepository;
        this.courseContentRepository = courseContentRepository;
        this.ownershipService = ownershipService;
    }

    public record TranscriptRequest(String transcript) {}
    public record TranscriptResponse(Long contentId, boolean available, String transcript, LocalDateTime updatedAt) {}

    @PutMapping("/api/teacher/contents/{contentId}/transcript")
    @Transactional
    public ResponseEntity<TranscriptResponse> put(@PathVariable Long contentId, @RequestBody TranscriptRequest request,
                                                  @AuthenticationPrincipal CustomUserDetails principal) {
        ownershipService.requireContentStaff(contentId, principal);
        String text = request == null || request.transcript() == null ? "" : request.transcript().trim();
        if (text.isEmpty()) throw new BadRequestException("transcript cannot be empty.");
        if (text.length() > MAX_TRANSCRIPT_CHARS) {
            throw new BadRequestException("transcript is limited to " + MAX_TRANSCRIPT_CHARS + " characters.");
        }
        ContentTranscript row = transcriptRepository.findById(contentId).orElseGet(ContentTranscript::new);
        row.setContentId(contentId);
        row.setTranscriptText(text);
        row.setUpdatedAt(LocalDateTime.now());
        row.setUpdatedBy(principal.getUser().getUserId());
        row = transcriptRepository.save(row);
        return noStore(new TranscriptResponse(contentId, true, row.getTranscriptText(), row.getUpdatedAt()));
    }

    @GetMapping("/api/contents/{contentId}/transcript")
    @Transactional(readOnly = true)
    public ResponseEntity<TranscriptResponse> get(@PathVariable Long contentId,
                                                  @AuthenticationPrincipal CustomUserDetails principal) {
        CourseContent content = courseContentRepository.findById(contentId)
                .filter(c -> c.getModule() != null && c.getModule().getCourse() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Content not found with id: " + contentId));
        try {
            ownershipService.requireEnrolled(content.getModule().getCourse().getId(), principal);
        } catch (ResourceNotFoundException e) {
            throw new ResourceNotFoundException("Content not found with id: " + contentId);
        }
        return noStore(transcriptRepository.findById(contentId)
                .map(t -> new TranscriptResponse(contentId, true, t.getTranscriptText(), t.getUpdatedAt()))
                .orElseGet(() -> new TranscriptResponse(contentId, false, null, null)));
    }

    private static ResponseEntity<TranscriptResponse> noStore(TranscriptResponse body) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "private, no-store").body(body);
    }
}
