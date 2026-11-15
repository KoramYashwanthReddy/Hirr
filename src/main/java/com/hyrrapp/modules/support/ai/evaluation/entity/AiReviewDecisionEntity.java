package com.hyrrapp.modules.support.ai.evaluation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_ai_review_decisions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiReviewDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_id", nullable = false, unique = true, length = 64)
    private String decisionId;

    @Column(name = "review_id", nullable = false, length = 64)
    private String reviewId;

    @Column(name = "reviewer_id", nullable = false, length = 64)
    private String reviewerId;

    @Column(name = "reviewer_name", nullable = false, length = 128)
    private String reviewerName;

    @Column(name = "reviewer_role", nullable = false, length = 64)
    private String reviewerRole;

    @Column(name = "decision", nullable = false, length = 32)
    private String decision; // APPROVE, REJECT, REQUEST_CHANGES, EDIT_AND_APPROVE, CANCEL

    @Column(name = "feedback_code", nullable = false, length = 64)
    private String feedbackCode; // UNSUPPORTED_CLAIM, INCORRECT_CLASSIFICATION, IRRELEVANT_RECOMMENDATION, MISSING_EVIDENCE, PRIVACY_CONCERN, INCOMPLETE_SUMMARY, UNSAFE_TROUBLESHOOTING_STEP, FORMATTING_PROBLEM, OTHER

    @Column(name = "decision_reason", nullable = false, columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "edited_content", columnDefinition = "TEXT")
    private String editedContent;

    @Column(name = "policy_version_applied", nullable = false)
    @Builder.Default
    private Integer policyVersionApplied = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

