package com.hyrrapp.modules.support.copilot.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "app_ai_copilot_usage_quotas")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CopilotUsageQuotaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usage_id", nullable = false, unique = true, length = 64)
    private String usageId;

    @Column(name = "company_id", nullable = false, length = 128)
    private String companyId;

    @Column(name = "user_id", nullable = false, length = 128)
    private String userId;

    @Column(name = "ticket_reference", length = 64)
    private String ticketReference;

    @Column(name = "operation_type", nullable = false, length = 64)
    private String operationType;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "model_id", nullable = false, length = 64)
    private String modelId;

    @Column(name = "input_char_count", nullable = false)
    @Builder.Default
    private int inputCharCount = 0;

    @Column(name = "output_char_count", nullable = false)
    @Builder.Default
    private int outputCharCount = 0;

    @Column(name = "prompt_tokens", nullable = false)
    @Builder.Default
    private int promptTokens = 0;

    @Column(name = "completion_tokens", nullable = false)
    @Builder.Default
    private int completionTokens = 0;

    @Column(name = "estimated_cost_usd", nullable = false, precision = 12, scale = 6)
    @Builder.Default
    private BigDecimal estimatedCostUsd = BigDecimal.ZERO;

    @Column(name = "latency_ms", nullable = false)
    @Builder.Default
    private long latencyMs = 0L;

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome; // SUCCESS, FALLBACK, REJECTED, FAILED

    @Column(name = "failure_category", nullable = false, length = 64)
    @Builder.Default
    private String failureCategory = "NONE";

    @Column(name = "redaction_applied", nullable = false)
    @Builder.Default
    private boolean redactionApplied = true;

    @Column(name = "prompt_injection_detected", nullable = false)
    @Builder.Default
    private boolean promptInjectionDetected = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}

