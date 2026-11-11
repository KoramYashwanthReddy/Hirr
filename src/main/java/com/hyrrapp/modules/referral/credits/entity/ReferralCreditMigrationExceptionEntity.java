package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.HistoricalRecordClassification;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionCategory;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_credit_migration_exceptions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_cred_mig_exc_ref", columnNames = {"exception_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_cred_mig_exc_run", columnList = "migration_run_id"),
                @Index(name = "idx_ref_cred_mig_exc_comp_status", columnList = "company_id, resolution_status"),
                @Index(name = "idx_ref_cred_mig_exc_cat", columnList = "exception_category, resolution_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditMigrationExceptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_reference", nullable = false, length = 64)
    private String exceptionReference;

    @Column(name = "migration_run_id", nullable = false)
    private Long migrationRunId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "record_classification", nullable = false, length = 64)
    private HistoricalRecordClassification recordClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "exception_category", nullable = false, length = 64)
    private MigrationExceptionCategory exceptionCategory;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "source_table", nullable = false, length = 64)
    private String sourceTable;

    @Column(name = "source_record_id")
    private Long sourceRecordId;

    @Column(name = "source_reference", length = 128)
    private String sourceReference;

    @Column(name = "diagnostic_summary", nullable = false, columnDefinition = "TEXT")
    private String diagnosticSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_status", nullable = false, length = 48)
    @Builder.Default
    private MigrationExceptionResolutionStatus resolutionStatus = MigrationExceptionResolutionStatus.OPEN;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

