package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Canonical Pre-Application Responsiveness Signal DTO for Module 37.
 * Strictly separates declared employer commitments from verified historical responsiveness evidence.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobResponsivenessSignalDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private Long companyId;
    private String companyName;

    // Declared Commitment (What the employer promised)
    private Boolean hasDeclaredCommitment;
    private RecruiterResponseCommitmentDto declaredCommitment;
    private String commitmentPrecedence; // JOB_SPECIFIC, COMPANY_WIDE, NONE

    // Historical Responsiveness Evidence (What observed events prove)
    private Boolean hasHistoricalEvidence;
    private HistoricalResponsivenessEvidenceDto historicalEvidence;

    // User-facing presentation labels
    private String displayLabel;
    private String disclaimerText;
    private String compactBadgeText;
    private String compactBadgeType; // COMMITMENT_HIGH, COMMITMENT_STANDARD, HISTORICAL_ONLY, INSUFFICIENT_DATA, NO_DATA
    private com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode publicDisplayMode;
    private Boolean isPubliclyDisplayable;
}
