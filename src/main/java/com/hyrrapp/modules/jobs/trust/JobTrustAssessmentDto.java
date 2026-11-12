package com.hyrrapp.modules.jobs.trust;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 15 Canonical Trust Assessment DTO.
 * Unifies verified signals across company, publisher, lifecycle, freshness, completeness,
 * and provenance reconciliation without inventing artificial numerical trust scores.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobTrustAssessmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;

    // Independent Trust Dimensions
    private String companyStatus;          // VERIFIED, UNVERIFIED, NOT_ASSOCIATED
    private String publisherStatus;        // AUTHORIZED, UNVERIFIED, REVOKED, NOT_FOUND
    private String jobLifecycleStatus;     // ACTIVE, CLOSED, EXPIRED, RESTRICTED, UNAPPROVED
    private String freshnessStatus;        // FRESH, STALE, UNKNOWN, NOT_APPLICABLE
    private String completenessStatus;     // COMPLETE, PARTIALLY_COMPLETE, INCOMPLETE, UNEVALUABLE

    // Consistency & Overall Synthesis
    private String consistencyStatus;      // CONSISTENT, CONFLICTING, LIMITED, UNKNOWN
    private String overallAssessment;      // CONSISTENT_EVIDENCE, LIMITED_EVIDENCE, CONFLICTING_EVIDENCE, UNABLE_TO_EVALUATE

    @Builder.Default
    private List<String> reasonCodes = new ArrayList<>();

    @Builder.Default
    private List<TrustProvenanceRecord> provenanceRecords = new ArrayList<>();

    private LocalDateTime evaluatedAt;
    private String policyVersion;
}

