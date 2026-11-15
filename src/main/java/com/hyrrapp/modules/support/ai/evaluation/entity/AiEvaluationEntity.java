package com.hyrrapp.modules.support.ai.evaluation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_ai_evaluations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false, unique = true, length = 64)
    private String evaluationId;

    @Column(name = "request_id", length = 64)
    private String requestId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "provider_confidence")
    private Double providerConfidence;

    @Column(name = "relevance_score")
    private Double relevanceScore;

    @Column(name = "evidence_coverage")
    private Double evidenceCoverage;

    @Column(name = "structural_validity", nullable = false, length = 32)
    @Builder.Default
    private String structuralValidity = "PASSED"; // PASSED, WARNING, FAILED

    @Column(name = "evidence_validity", nullable = false, length = 32)
    @Builder.Default
    private String evidenceValidity = "PASSED"; // PASSED, WARNING, FAILED, NOT_APPLICABLE

    @Column(name = "operation_check_validity", nullable = false, length = 32)
    @Builder.Default
    private String operationCheckValidity = "PASSED"; // PASSED, WARNING, FAILED

    @Column(name = "disposition", nullable = false, length = 32)
    private String disposition; // ACCEPTED, ACCEPTED_WITH_WARNINGS, REQUIRES_REVIEW, REJECTED, FALLBACK_APPLIED, PROCESSING_FAILED

    @Column(name = "requires_human_review", nullable = false)
    @Builder.Default
    private Boolean requiresHumanReview = false;

    @Column(name = "fallback_applied", nullable = false)
    @Builder.Default
    private Boolean fallbackApplied = false;

    @Column(name = "fallback_strategy", length = 32)
    private String fallbackStrategy;

    @Column(name = "fallback_reason", columnDefinition = "TEXT")
    private String fallbackReason;

    @Column(name = "validation_warnings", columnDefinition = "TEXT")
    private String validationWarnings;

    @Column(name = "evaluated_content", columnDefinition = "TEXT")
    private String evaluatedContent;

    @Column(name = "evaluated_by_user_id", length = 64)
    private String evaluatedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

