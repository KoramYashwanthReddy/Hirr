package com.hyrrapp.modules.follow.service.impl;

import com.hyrrapp.modules.follow.entity.Follow;
import com.hyrrapp.modules.follow.repository.FollowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Isolated persistence boundary helper for follow relationship insertion.
 * Runs relationship insertion within its own isolated transaction template so that concurrent
 * unique constraint collisions roll back only the isolated sub-transaction cleanly without
 * marking any caller transaction as unexpected rollback.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FollowPersistenceHelper {

    private final FollowRepository followRepository;
    private final PlatformTransactionManager transactionManager;

    /**
     * Attempts to persist the relationship safely and idempotently.
     *
     * @param follow the relationship entity
     * @return true if successfully persisted, false if a unique constraint conflict occurred
     */
    public boolean saveFollowIdempotent(Follow follow) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            return Boolean.TRUE.equals(template.execute(status -> {
                followRepository.saveAndFlush(follow);
                return true;
            }));
        } catch (DataIntegrityViolationException ex) {
            log.debug("Concurrent follow insert collided with database unique constraint uk_follower_target: {}", ex.getMessage());
            return false;
        }
    }
}
