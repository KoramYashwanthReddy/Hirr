package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_billing_consolidated_audits", indexes = {
        @Index(name = "idx_sbca_case_id", columnList = "billing_case_id"),
        @Index(name = "idx_sbca_case_ref", columnList = "case_reference"),
        @Index(name = "idx_sbca_verification_id", columnList = "verification_id"),
        @Index(name = "idx_sbca_event_type", columnList = "event_type"),
        @Index(name = "idx_sbca_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportBillingConsolidatedAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_case_id")
    private Long billingCaseId;

    @Column(name = "case_reference", length = 64)
    private String caseReference;

    @Column(name = "verification_id")
    private Long verificationId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "actor_name", nullable = false, length = 255)
    private String actorName;

    @Column(name = "action_summary", nullable = false, columnDefinition = "TEXT")
    private String actionSummary;

    @Column(name = "from_status", length = 40)
    private String fromStatus;

    @Column(name = "to_status", length = 40)
    private String toStatus;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
