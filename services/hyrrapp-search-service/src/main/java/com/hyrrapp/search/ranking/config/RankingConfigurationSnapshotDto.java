package com.hyrrapp.search.ranking.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Immutable snapshot of the effective HUSP ranking configuration and feature flags (Module 30).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingConfigurationSnapshotDto {

    private boolean enabled;
    private String defaultPolicyId;
    private double maxBoundedScore;
    private boolean preserveExplicitSortOrder;
    private boolean fallbackToRetrievalOrderOnStrategyFailure;

    private Map<String, Boolean> featureFlags;
    private CrossDomainConfigDto crossDomain;
    private CandidateWeightsConfigDto candidateWeights;
    private JobWeightsConfigDto jobWeights;
    private CompanyWeightsConfigDto companyWeights;
    private DocumentWeightsConfigDto documentWeights;

    private long version;
    private Instant lastUpdated;
    private String lastUpdatedBy;
}

