package com.MOOC.OnlineLearningPlatfrom.Service;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * W8-06 (NFR-03): any enrolment or rating write, from any code path, drops the trending snapshot
 * after the transaction commits (immediately when there is no transaction).
 */
@Component
public class TrendingInvalidationListener {

    private final PublicCacheService publicCacheService;

    public TrendingInvalidationListener(@Lazy PublicCacheService publicCacheService) {
        this.publicCacheService = publicCacheService;
    }

    @PostPersist
    @PostUpdate
    @PostRemove
    public void changed(Object entity) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publicCacheService.invalidateTrending();
                }
            });
        } else {
            publicCacheService.invalidateTrending();
        }
    }
}
