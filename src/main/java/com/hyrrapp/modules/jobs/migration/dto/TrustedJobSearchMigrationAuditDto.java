package com.hyrrapp.modules.jobs.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 46: Audit report capturing migration safety, data integrity,
 * check constraint compliance, and referential validity across Trusted Job Search domain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustedJobSearchMigrationAuditDto {

    private LocalDateTime auditedAt;
    private String environment;

    // Table Counts
    private long totalJobPostings;
    private long totalJobApplications;
    private long totalRecruiterResponseCommitments;
    private long totalApplicationResponseCommitments;
    private long totalRecruiterResponsivenessSnapshots;
    private long totalApplicationStatusHistories;

    // Data Quality & Backward Compatibility Metrics
    private long jobsWithMissingSalaryDisclosed;
    private long jobsWithMissingWorkMode;
    private long jobsWithNegativeCounters;

    // Referential Integrity & Orphan Counts
    private long orphanedRecruiterCommitments;
    private long orphanedApplicationCommitments;
    private long orphanedResponsivenessSnapshots;
    private long orphanedStatusHistories;

    // Constraint Violation Counts
    private long commitmentsWithNegativeDuration;
    private long commitmentsWithInvalidScope;
    private long commitmentsWithInvalidStatus;
    private long snapshotsWithNegativeVolume;

    // Parity & Safety State
    private boolean schemaParitySynchronized;
    private boolean nonDestructiveGuaranteed;
    private boolean isIntegrityClean;

    @Builder.Default
    private List<String> detectedAnomalies = new ArrayList<>();

    @Builder.Default
    private List<String> verifiedConstraints = new ArrayList<>();
}

