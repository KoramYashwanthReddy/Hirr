package com.hyrrapp.modules.support.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_usage_records",
        indexes = {
                @Index(name = "idx_saiur_request_id", columnList = "request_id"),
                @Index(name = "idx_saiur_operation_type", columnList = "operation_type"),
                @Index(name = "idx_saiur_execution_status", columnList = "execution_status"),
                @Index(name = "idx_saiur_requester", columnList = "requester_user_id"),
                @Index(name = "idx_saiur_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiUsageRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_id", nullable = false, unique = true, length = 64)
    private String requestId;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "model_identifier", nullable = false, length = 128)
    private String modelIdentifier;

    @Column(name = "requester_user_id", nullable = false, length = 64)
    private String requesterUserId;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "data_classification", nullable = false, length = 32)
    private String dataClassification;

    @Column(name = "privacy_policy_applied", length = 64)
    private String privacyPolicyApplied;

    @Column(name = "redaction_performed", nullable = false)
    @Builder.Default
    private Boolean redactionPerformed = false;

    @Column(name = "execution_status", nullable = false, length = 32)
    private String executionStatus; // SUCCESS, FALLBACK, REJECTED_PRIVACY, FAILED_TIMEOUT, FAILED_ERROR

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "total_tokens")
    private Integer totalTokens;

    @Column(name = "estimated_cost_usd", precision = 10, scale = 6)
    private BigDecimal estimatedCostUsd;

    @Column(name = "error_category", length = 64)
    private String errorCategory;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

