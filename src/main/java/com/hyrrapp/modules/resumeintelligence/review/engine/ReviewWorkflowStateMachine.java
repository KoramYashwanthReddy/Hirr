package com.hyrrapp.modules.resumeintelligence.review.engine;

import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;

public interface ReviewWorkflowStateMachine {

    /**
     * Validates and applies a workflow state transition to a staging entity.
     *
     * @param staging Staging entity to update
     * @param targetStatus Desired next status
     * @throws IllegalStateException if the transition is prohibited by state machine rules
     */
    void transition(ResumeExtractionStagingEntity staging, ReviewWorkflowStatus targetStatus);
}

