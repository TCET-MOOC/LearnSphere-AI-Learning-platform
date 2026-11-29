package com.MOOC.OnlineLearningPlatfrom.Service.impl;

import com.MOOC.OnlineLearningPlatfrom.Entity.UserAccount;
import com.MOOC.OnlineLearningPlatfrom.Exception.ResourceNotFoundException;
import com.MOOC.OnlineLearningPlatfrom.Repository.UserAccountRepository;
import com.MOOC.OnlineLearningPlatfrom.Service.UserAccountService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountServiceImpl implements UserAccountService {

    private final UserAccountRepository userAccountRepository;

    private com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService publicCacheService;

    /** W8-12: public profile/course caches show the teacher's name, avatar, bio and headline. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setPublicCacheService(@org.springframework.context.annotation.Lazy com.MOOC.OnlineLearningPlatfrom.Service.PublicCacheService publicCacheService) {
        this.publicCacheService = publicCacheService;
    }

    @Override
    @Transactional
    public UserAccount updateOwnProfile(Long id, String fullName, String bio, String avatarUrl, String headline) {
        UserAccount saved = updateOwnProfile(id, fullName, bio, avatarUrl);
        if (headline != null) {
            saved.setHeadline(headline.isBlank() ? null : headline);
            saved = userAccountRepository.save(saved);
        }
        if (publicCacheService != null) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            publicCacheService.invalidateInstructor(id);
                            publicCacheService.invalidateAllCourses();
                        }
                    });
        }
        return saved;
    }

    public UserAccountServiceImpl(UserAccountRepository userAccountRepository) {
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserAccount getUserById(Long id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    @Override
    @Transactional
    public UserAccount updateOwnProfile(Long id, String fullName, String bio, String avatarUrl) {
        UserAccount user = getUserById(id);
        if (fullName != null) {
            user.setFullName(fullName);
        }
        if (bio != null) {
            user.setBio(bio);
        }
        if (avatarUrl != null) {
            user.setAvatarUrl(avatarUrl);
        }
        return userAccountRepository.save(user);
    }
}
