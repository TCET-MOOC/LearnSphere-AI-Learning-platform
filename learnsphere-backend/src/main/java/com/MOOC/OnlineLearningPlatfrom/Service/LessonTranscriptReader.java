package com.MOOC.OnlineLearningPlatfrom.Service;

import com.MOOC.OnlineLearningPlatfrom.Entity.CourseContent;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.ContentTranscriptRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseContentRepository;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Security.OwnershipService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * W8-16 (A-05; spec §6): the AI features read a lesson's stored transcript (W8-04) server-side,
 * after the same access rule as the transcript itself — enrolled learners and course staff for the
 * summary, course staff for quiz generation. Every refusal is the unknown-content 404, so a caller
 * cannot tell a foreign lesson from a missing one. A lesson with no transcript is a 400 (nothing to
 * send to the model). The text is cut to the model input cap ({@link #MODEL_INPUT_CHARS}).
 */
@Service
public class LessonTranscriptReader {

    /** Same cap as the client-text inputs of W8-01/W8-02. */
    public static final int MODEL_INPUT_CHARS = 20_000;

    private final CourseContentRepository courseContentRepository;
    private final ContentTranscriptRepository transcriptRepository;
    private final OwnershipService ownershipService;

    public LessonTranscriptReader(CourseContentRepository courseContentRepository,
                                  ContentTranscriptRepository transcriptRepository,
                                  OwnershipService ownershipService) {
        this.courseContentRepository = courseContentRepository;
        this.transcriptRepository = transcriptRepository;
        this.ownershipService = ownershipService;
    }

    /** Enrolled learner or course staff (the player's summary). */
    @Transactional(readOnly = true)
    public String forLearner(Long contentId, CustomUserDetails principal) {
        CourseContent content = contentId == null ? null : courseContentRepository.findById(contentId)
                .filter(c -> c.getModule() != null && c.getModule().getCourse() != null)
                .orElse(null);
        if (content == null) throw notFound(contentId);
        try {
            ownershipService.requireEnrolled(content.getModule().getCourse().getId(), principal);
        } catch (ResourceNotFoundException e) {
            throw notFound(contentId);
        }
        return stored(contentId);
    }

    /** Course staff only (quiz generation). */
    @Transactional(readOnly = true)
    public String forStaff(Long contentId, CustomUserDetails principal) {
        try {
            ownershipService.requireContentStaff(contentId, principal);
        } catch (ResourceNotFoundException e) {
            throw notFound(contentId);
        }
        return stored(contentId);
    }

    private String stored(Long contentId) {
        String text = transcriptRepository.findById(contentId)
                .map(t -> t.getTranscriptText() == null ? "" : t.getTranscriptText().trim())
                .orElse("");
        if (text.isEmpty()) throw new BadRequestException("This lesson has no transcript yet.");
        return text.length() > MODEL_INPUT_CHARS ? text.substring(0, MODEL_INPUT_CHARS) : text;
    }

    private static ResourceNotFoundException notFound(Long contentId) {
        return new ResourceNotFoundException("Content not found with id: " + contentId);
    }
}
