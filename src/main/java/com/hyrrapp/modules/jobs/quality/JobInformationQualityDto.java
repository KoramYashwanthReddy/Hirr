package com.hyrrapp.modules.jobs.quality;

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
 * Standardized DTO representing measured job freshness, completeness,
 * and data quality reasons for candidate-facing and internal APIs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobInformationQualityDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;

    private JobFreshnessStatus freshnessStatus;

    private JobCompletenessStatus completenessStatus;

    /**
     * Authoritative evidence timestamp used to evaluate freshness (e.g. publishedAt, approvedAt, or verified createdAt).
     */
    private LocalDateTime freshnessEvidenceAt;

    /**
     * Calculated age in days of the freshness evidence relative to evaluation clock.
     */
    private Long freshnessAgeDays;

    /**
     * Completeness score (0 - 100) representing percentage of satisfied data quality dimensions.
     */
    private Integer completenessScore;

    @Builder.Default
    private List<String> freshnessReasonCodes = new ArrayList<>();

    @Builder.Default
    private List<String> completenessReasonCodes = new ArrayList<>();

    @Builder.Default
    private List<String> missingFields = new ArrayList<>();

    private LocalDateTime evaluatedAt;

    private String policyVersion;
}

