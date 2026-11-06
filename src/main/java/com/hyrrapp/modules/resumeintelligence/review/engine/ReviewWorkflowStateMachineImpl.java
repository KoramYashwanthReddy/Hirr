package com.hyrrapp.modules.resumeintelligence.review.engine;

import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
public class ReviewWorkflowStateMachineImpl implements ReviewWorkflowStateMachine {

    @Override
    public void transition(ResumeExtractionStagingEntity staging, ReviewWorkflowStatus targetStatus) {
        if (staging == null) {
            throw new IllegalArgumentException("Staging record cannot be null");
        }
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target workflow status cannot be null");
        }

        ReviewWorkflowStatus current = staging.getStatus();
        if (current == targetStatus) {
            log.debug("Staging {} is already in status {}, transition is idempotent no-op", staging.getId(), targetStatus);
            return;
        }

        if (!current.isValidTransition(targetStatus)) {
            String errorMsg = String.format("Illegal review state transition: Cannot transition staging [%d] from [%s] to [%s]",
                    staging.getId(), current, targetStatus);
            log.warn(errorMsg);
            throw new IllegalStateException(errorMsg);
        }

        staging.setStatus(targetStatus);
        LocalDateTime now = LocalDateTime.now();

        switch (targetStatus) {
            case SUBMITTED -> staging.setSubmittedAt(now);
            case APPROVED -> staging.setApprovedAt(now);
            case SUPERSEDED -> staging.setSupersededAt(now);
            default -> {}
        }

        log.info("Transitioned review staging [{}] from [{}] to [{}]", staging.getId(), current, targetStatus);
    }
}

