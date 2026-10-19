package com.hyrrapp.modules.billing.reconciliation;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_reconciliation_discrepancies", indexes = {
        @Index(name = "idx_rec_disc_status_sev", columnList = "status, severity"),
        @Index(name = "idx_rec_disc_cat_status", columnList = "category, status"),
        @Index(name = "idx_rec_disc_entity", columnList = "entity_type, entity_id"),
        @Index(name = "idx_rec_disc_run", columnList = "run_id"),
        @Index(name = "idx_rec_disc_account", columnList = "billing_account_id"),
        @Index(name = "idx_rec_disc_created_at", columnList = "created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReconciliationDiscrepancyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discrepancy_ref", nullable = false, unique = true, length = 128)
    private String discrepancyRef;

    @Column(name = "run_id")
    private Long runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private DiscrepancyCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private DiscrepancySeverity severity = DiscrepancySeverity.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private DiscrepancyStatus status = DiscrepancyStatus.DETECTED;

    @Column(name = "entity_type", nullable = false, length = 64)
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "detection_rule", nullable = false, length = 128)
    private String detectionRule;

    @Column(name = "evidence_summary", length = 1000)
    private String evidenceSummary;

    @Column(name = "evidence_details_json", columnDefinition = "TEXT")
    private String evidenceDetailsJson;

    @Column(name = "recommended_action", length = 500)
    private String recommendedAction;

    @Column(name = "auto_repair_eligible", nullable = false)
    @Builder.Default
    private boolean autoRepairEligible = false;

    @Column(name = "repair_attempts", nullable = false)
    @Builder.Default
    private int repairAttempts = 0;

    @Column(name = "last_repair_attempt_at")
    private LocalDateTime lastRepairAttemptAt;

    @Column(name = "last_repair_error", length = 1000)
    private String lastRepairError;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by", length = 128)
    private String resolvedBy;

    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;

    @Column(name = "assigned_to", length = 128)
    private String assignedTo;

    @Column(name = "fingerprint", length = 128)
    private String fingerprint;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private int occurrenceCount = 1;

    @Column(name = "first_seen_at")
    private LocalDateTime firstSeenAt;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "sla_target_at")
    private LocalDateTime slaTargetAt;

    @Column(name = "sla_breached", nullable = false)
    @Builder.Default
    private boolean slaBreached = false;

    @Column(name = "priority", length = 32)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "suppressed_until")
    private LocalDateTime suppressedUntil;

    @Column(name = "suppression_reason", length = 500)
    private String suppressionReason;

    @Column(name = "suppressed_by", length = 128)
    private String suppressedBy;

    @Column(name = "remediation_action", length = 128)
    private String remediationAction;

    @Column(name = "remediation_approval_required", nullable = false)
    @Builder.Default
    private boolean remediationApprovalRequired = false;

    @Column(name = "remediation_approved_by", length = 128)
    private String remediationApprovedBy;

    @Column(name = "remediation_approved_at")
    private LocalDateTime remediationApprovedAt;

    @Column(name = "remediation_dry_run_json", columnDefinition = "TEXT")
    private String remediationDryRunJson;

    @Column(name = "investigation_notes_json", columnDefinition = "TEXT")
    private String investigationNotesJson;

    @Column(name = "currency", length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "amount_discrepancy", precision = 14, scale = 2)
    private java.math.BigDecimal amountDiscrepancy;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
        if (this.updatedAt == null) this.updatedAt = LocalDateTime.now();
        if (this.firstSeenAt == null) this.firstSeenAt = this.createdAt;
        if (this.lastSeenAt == null) this.lastSeenAt = this.createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        this.lastSeenAt = LocalDateTime.now();
    }

    public String getDiscrepancyReference() {
        return this.discrepancyRef;
    }

    public void setDiscrepancyReference(String discrepancyReference) {
        this.discrepancyRef = discrepancyReference;
    }

    public String getSummary() {
        return this.evidenceSummary;
    }

    public void setSummary(String summary) {
        this.evidenceSummary = summary;
    }

    public String getDetailsJson() {
        return this.evidenceDetailsJson;
    }

    public void setDetailsJson(String detailsJson) {
        this.evidenceDetailsJson = detailsJson;
    }
}
