package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.MigrationExecutionMode;
import com.hyrrapp.modules.referral.credits.enums.MigrationRunStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_credit_migration_runs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_cred_mig_run_ref", columnNames = {"run_reference"}),
                @UniqueConstraint(name = "uk_ref_cred_mig_run_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_ref_cred_mig_run_comp", columnList = "company_id, created_at DESC"),
                @Index(name = "idx_ref_cred_mig_run_status", columnList = "status, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditMigrationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, length = 64)
    private String runReference;

    @Column(name = "migration_version", nullable = false, length = 32)
    @Builder.Default
    private String migrationVersion = "V217_1";

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_mode", nullable = false, length = 32)
    private MigrationExecutionMode executionMode;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private MigrationRunStatus status = MigrationRunStatus.RUNNING;

    @Column(name = "batch_size", nullable = false)
    @Builder.Default
    private Integer batchSize = 100;

    @Column(name = "records_examined", nullable = false)
    @Builder.Default
    private Integer recordsExamined = 0;

    @Column(name = "legacy_monetary_preserved_count", nullable = false)
    @Builder.Default
    private Integer legacyMonetaryPreservedCount = 0;

    @Column(name = "authoritative_credit_verified_count", nullable = false)
    @Builder.Default
    private Integer authoritativeCreditVerifiedCount = 0;

    @Column(name = "historical_promise_flagged_count", nullable = false)
    @Builder.Default
    private Integer historicalPromiseFlaggedCount = 0;

    @Column(name = "ambiguous_quarantined_count", nullable = false)
    @Builder.Default
    private Integer ambiguousQuarantinedCount = 0;

    @Column(name = "duplicate_candidate_count", nullable = false)
    @Builder.Default
    private Integer duplicateCandidateCount = 0;

    @Column(name = "records_updated_count", nullable = false)
    @Builder.Default
    private Integer recordsUpdatedCount = 0;

    @Column(name = "exceptions_detected_count", nullable = false)
    @Builder.Default
    private Integer exceptionsDetectedCount = 0;

    @Column(name = "monetary_journals_verified_count", nullable = false)
    @Builder.Default
    private Integer monetaryJournalsVerifiedCount = 0;

    @Column(name = "closed_period_snapshots_verified_count", nullable = false)
    @Builder.Default
    private Integer closedPeriodSnapshotsVerifiedCount = 0;

    @Column(name = "monetary_integrity_verified", nullable = false)
    @Builder.Default
    private Boolean monetaryIntegrityVerified = false;

    @Column(name = "credit_integrity_verified", nullable = false)
    @Builder.Default
    private Boolean creditIntegrityVerified = false;

    @Column(name = "attribution_integrity_verified", nullable = false)
    @Builder.Default
    private Boolean attributionIntegrityVerified = false;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "initiated_by_user_id")
    private Long initiatedByUserId;

    @Column(name = "initiated_by_role", length = 64)
    private String initiatedByRole;

    @Column(name = "summary_json", columnDefinition = "TEXT")
    private String summaryJson;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

