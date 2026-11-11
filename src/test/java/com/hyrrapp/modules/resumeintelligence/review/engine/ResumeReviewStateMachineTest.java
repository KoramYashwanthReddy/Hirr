package com.hyrrapp.modules.resumeintelligence.review.engine;

import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 15: Review Workflow State Machine Unit Tests")
class ResumeReviewStateMachineTest {

    private ReviewWorkflowStateMachine stateMachine;

    @BeforeEach
    void setUp() {
        stateMachine = new ReviewWorkflowStateMachineImpl();
    }

    @Test
    @DisplayName("Should successfully transition from PENDING_REVIEW to IN_REVIEW")
    void testPendingToInReview() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.IN_REVIEW);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Should transition from IN_REVIEW to DRAFT_SAVED")
    void testInReviewToDraftSaved() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.DRAFT_SAVED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.DRAFT_SAVED);
    }

    @Test
    @DisplayName("Should transition from DRAFT_SAVED to SUBMITTED and record submittedAt timestamp")
    void testDraftSavedToSubmitted() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.DRAFT_SAVED)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.SUBMITTED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.SUBMITTED);
        assertThat(staging.getSubmittedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should transition from SUBMITTED to APPROVED and record approvedAt timestamp")
    void testSubmittedToApproved() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.APPROVED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
        assertThat(staging.getApprovedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should allow candidate direct transition from PENDING_REVIEW to APPROVED")
    void testPendingToApproved() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.APPROVED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
        assertThat(staging.getApprovedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should allow candidate direct transition from DRAFT_SAVED to APPROVED")
    void testDraftSavedToApproved() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.DRAFT_SAVED)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.APPROVED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
        assertThat(staging.getApprovedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should transition from SUBMITTED to CHANGES_REQUESTED")
    void testSubmittedToChangesRequested() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.CHANGES_REQUESTED);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.CHANGES_REQUESTED);
    }

    @Test
    @DisplayName("Should allow transition from CHANGES_REQUESTED back to IN_REVIEW")
    void testChangesRequestedToInReview() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.CHANGES_REQUESTED)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.IN_REVIEW);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Should allow any active state to transition to SUPERSEDED")
    void testActiveStatesToSuperseded() {
        for (ReviewWorkflowStatus active : new ReviewWorkflowStatus[]{
                ReviewWorkflowStatus.PENDING_REVIEW,
                ReviewWorkflowStatus.IN_REVIEW,
                ReviewWorkflowStatus.DRAFT_SAVED,
                ReviewWorkflowStatus.SUBMITTED,
                ReviewWorkflowStatus.CHANGES_REQUESTED
        }) {
            ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                    .id(1L)
                    .status(active)
                    .build();

            stateMachine.transition(staging, ReviewWorkflowStatus.SUPERSEDED);
            assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.SUPERSEDED);
            assertThat(staging.getSupersededAt()).isNotNull();
        }
    }

    @Test
    @DisplayName("Should prohibit transition out of terminal APPROVED state")
    void testApprovedTerminalState() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.APPROVED)
                .build();

        assertThatThrownBy(() -> stateMachine.transition(staging, ReviewWorkflowStatus.IN_REVIEW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Illegal review state transition");
    }

    @Test
    @DisplayName("Should prohibit transition out of terminal REJECTED state")
    void testRejectedTerminalState() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.REJECTED)
                .build();

        assertThatThrownBy(() -> stateMachine.transition(staging, ReviewWorkflowStatus.SUBMITTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Illegal review state transition");
    }

    @Test
    @DisplayName("Should handle idempotent transition when current status equals target status")
    void testIdempotentSameStatusTransition() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(1L)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .build();

        stateMachine.transition(staging, ReviewWorkflowStatus.IN_REVIEW);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.IN_REVIEW);
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException if arguments are null")
    void testNullValidation() {
        assertThatThrownBy(() -> stateMachine.transition(null, ReviewWorkflowStatus.APPROVED))
                .isInstanceOf(IllegalArgumentException.class);

        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder().id(1L).build();
        assertThatThrownBy(() -> stateMachine.transition(staging, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

