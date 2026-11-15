package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_transaction_investigations", indexes = {
        @Index(name = "idx_sti_reference", columnList = "investigation_reference", unique = true),
        @Index(name = "idx_sti_transaction_id", columnList = "transaction_id"),
        @Index(name = "idx_sti_case_id", columnList = "case_id"),
        @Index(name = "idx_sti_status", columnList = "status"),
        @Index(name = "idx_sti_category", columnList = "category"),
        @Index(name = "idx_sti_discrepancy_type", columnList = "discrepancy_type"),
        @Index(name = "idx_sti_investigator", columnList = "investigator_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportTransactionInvestigationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_reference", nullable = false, unique = true, length = 100)
    private String investigationReference;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "case_id")
    private Long caseId;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "OPEN";

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "investigator_id", length = 100)
    private String investigatorId;

    @Column(name = "investigator_name", length = 150)
    private String investigatorName;

    @Column(name = "failure_classification", length = 64)
    private String failureClassification;

    @Column(name = "discrepancy_type", length = 64)
    @Builder.Default
    private String discrepancyType = "NONE";

    @Column(name = "findings_summary", columnDefinition = "TEXT")
    private String findingsSummary;

    @Column(name = "provider_status_snapshot", length = 64)
    private String providerStatusSnapshot;

    @Column(name = "diagnostic_evidence_json", columnDefinition = "TEXT")
    private String diagnosticEvidenceJson;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolution_outcome", length = 64)
    private String resolutionOutcome;

    @Column(name = "escalation_department", length = 64)
    private String escalationDepartment;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

