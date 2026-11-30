package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Entity.Course;
import com.MOOC.OnlineLearningPlatfrom.Entity.DiscussionThread;
import com.MOOC.OnlineLearningPlatfrom.Entity.FlaggedContent;
import com.MOOC.OnlineLearningPlatfrom.Entity.Post;
import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.CourseRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.DiscussionThreadRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.PostRepository;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Service.DiscussionThreadService;
import com.MOOC.OnlineLearningPlatfrom.Service.ModerationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class DiscussionThreadServiceImpl implements DiscussionThreadService {

    private final DiscussionThreadRepository threadRepository;
    private final PostRepository postRepository;
    private final CourseRepository courseRepository;
    private final UserAccountRepository userAccountRepository;
    private final ModerationService moderationService;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    public DiscussionThreadServiceImpl(DiscussionThreadRepository threadRepository,
                                       PostRepository postRepository,
                                       CourseRepository courseRepository,
                                       UserAccountRepository userAccountRepository,
                                       ModerationService moderationService) {
        this.threadRepository = threadRepository;
        this.postRepository = postRepository;
        this.courseRepository = courseRepository;
        this.userAccountRepository = userAccountRepository;
        this.moderationService = moderationService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiscussionThread> getThreadsForCourse(Long courseId) {
        courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + courseId));
        return threadRepository.findByCourse_IdOrderByCreatedAtDesc(courseId);
    }

    @Override
    @Transactional(readOnly = true)
    public DiscussionThread getThreadById(Long threadId) {
        DiscussionThread thread = threadRepository.findById(threadId)
                .orElseThrow(() -> new ResourceNotFoundException("Thread not found with id: " + threadId));
        if (thread.getPosts() != null) {
            thread.getPosts().size();
        }
        return thread;
    }

    @Override
    public DiscussionThread createThread(Long courseId, Long userId, DiscussionThread thread) {
        if (thread.getTitle() == null || thread.getTitle().isBlank()) {
            throw new BadRequestException("Thread title is required");
        }
        if (thread.getContent() == null || thread.getContent().isBlank()) {
            throw new BadRequestException("Thread content is required");
        }

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id: " + courseId));
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        thread.setCourse(course);
        thread.setUser(user);

        FlaggedContent.Reason reason = moderationService.classify((thread.getTitle() != null ? thread.getTitle() : "") + " " + (thread.getContent() != null ? thread.getContent() : ""));
        if (reason != null) {
            thread.setFlagged(true);
        }
        DiscussionThread saved = threadRepository.save(thread);
        if (reason != null) {
            moderationService.recordAutoFlag(FlaggedContent.ContentType.DISCUSSION_THREAD, saved.getThreadId(), reason);
        }
        return saved;
    }

    @Override
    public DiscussionThread updateThread(Long threadId, Long userId, boolean isAdmin, DiscussionThread updated) {
        DiscussionThread existing = getThreadById(threadId);
        if (!isAdmin && (existing.getUser() == null || !existing.getUser().getUserId().equals(userId))) {
            throw new BadRequestException("Only the thread author or admin can update this thread");
        }

        if (updated.getTitle() != null && !updated.getTitle().isBlank()) {
            existing.setTitle(updated.getTitle());
        }
        if (updated.getContent() != null && !updated.getContent().isBlank()) {
            existing.setContent(updated.getContent());
        }
        existing.setUpdatedAt(LocalDateTime.now());

        FlaggedContent.Reason reason = moderationService.classify((existing.getTitle() != null ? existing.getTitle() : "") + " " + (existing.getContent() != null ? existing.getContent() : ""));
        if (reason != null) {
            existing.setFlagged(true);
            moderationService.recordAutoFlag(FlaggedContent.ContentType.DISCUSSION_THREAD, existing.getThreadId(), reason);
        }

        return threadRepository.save(existing);
    }

    @Override
    public void deleteThread(Long threadId, Long userId, boolean isAdmin) {
        DiscussionThread existing = getThreadById(threadId);
        if (!isAdmin && (existing.getUser() == null || !existing.getUser().getUserId().equals(userId))) {
            throw new BadRequestException("Only the thread author or admin can delete this thread");
        }
        postRepository.deleteByThread_ThreadId(threadId);
        threadRepository.delete(existing);
        threadRepository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Post> getPostsForThread(Long threadId) {
        if (!threadRepository.existsById(threadId)) {
            throw new ResourceNotFoundException("Thread not found with id: " + threadId);
        }
        return postRepository.findByThread_ThreadIdOrderByCreatedAtAsc(threadId);
    }

    @Override
    @Transactional(readOnly = true)
    public Post getPostById(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));
    }

    @Override
    public Post createPost(Long threadId, Long userId, Post post) {
        if (post.getBody() == null || post.getBody().isBlank()) {
            throw new BadRequestException("Post body cannot be empty");
        }

        DiscussionThread thread = getThreadById(threadId);
        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        post.setThread(thread);
        post.setUser(user);

        if (post.getParentPostId() != null) {
            Post parent = postRepository.findById(post.getParentPostId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent post not found with id: " + post.getParentPostId()));

            // Cross-thread validation (Rule A-13, [E-F5, E-F6])
            if (parent.getThread() == null || !parent.getThread().getThreadId().equals(threadId)) {
                throw new BadRequestException("Parent post does not belong to this thread");
            }

            // Max two-level nesting rule: a reply cannot have a parent post that is itself a reply
            if (parent.getParentPost() != null) {
                throw new BadRequestException("Nested replies are limited to two levels");
            }

            post.setParentPost(parent);
        }

        FlaggedContent.Reason reason = moderationService.classify(post.getBody());
        if (reason != null) {
            post.setFlagged(true);
        }

        Post saved = postRepository.save(post);
        if (reason != null) {
            moderationService.recordAutoFlag(FlaggedContent.ContentType.DISCUSSION_POST, saved.getPostId(), reason);
        }

        if (thread.getPosts() != null) {
            thread.getPosts().add(saved);
        }
        return saved;
    }

    @Override
    public Post updatePost(Long postId, Long userId, boolean isAdmin, Post updated) {
        Post existing = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

        if (!isAdmin && (existing.getUser() == null || !existing.getUser().getUserId().equals(userId))) {
            throw new BadRequestException("Only the post author or admin can edit this post");
        }

        if (updated.getBody() != null && !updated.getBody().isBlank()) {
            existing.setBody(updated.getBody());
            FlaggedContent.Reason reason = moderationService.classify(existing.getBody());
            if (reason != null) {
                existing.setFlagged(true);
                moderationService.recordAutoFlag(FlaggedContent.ContentType.DISCUSSION_POST, existing.getPostId(), reason);
            }
        }

        return postRepository.save(existing);
    }

    @Override
    public void deletePost(Long postId, Long userId, boolean isAdmin) {
        Post existing = postRepository.findById(postId)
                .orElseThrow(() -> new ResourceNotFoundException("Post not found with id: " + postId));

        if (!isAdmin && (existing.getUser() == null || !existing.getUser().getUserId().equals(userId))) {
            throw new BadRequestException("Only the post author or admin can delete this post");
        }

        // W8-18 (Hibernate 6.6, Boot 3.5): the post and its replies are removed with one explicit
        // batch delete. Removing them through the two self-referencing cascades (thread.posts and
        // post.replies, both orphanRemoval) made Hibernate 6.6 fail the flush with a
        // TransientObjectException. One statement satisfies the parent_post_id FK at statement end;
        // clearing the context drops the now-stale collections.
        java.util.List<Long> ids = new java.util.ArrayList<>();
        collectSubtreeIds(existing, ids);
        postRepository.flush();
        postRepository.deleteAllByIdInBatch(ids);
        entityManager.clear();
    }

    private static void collectSubtreeIds(Post post, java.util.List<Long> ids) {
        ids.add(post.getPostId());
        if (post.getReplies() != null) {
            for (Post reply : post.getReplies()) {
                collectSubtreeIds(reply, ids);
            }
        }
    }
}
