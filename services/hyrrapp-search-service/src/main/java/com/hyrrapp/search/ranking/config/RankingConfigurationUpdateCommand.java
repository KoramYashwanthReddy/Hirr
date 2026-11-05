package com.hyrrapp.search.ranking.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Command payload for privileged runtime ranking configuration updates (Module 30).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RankingConfigurationUpdateCommand {

    private Boolean enabled;

    @DecimalMin(value = "1.0", message = "maxBoundedScore must be >= 1.0")
    @DecimalMax(value = "1000000.0", message = "maxBoundedScore must be <= 1,000,000.0")
    private Double maxBoundedScore;

    /**
     * Cannot be set to false; explicit sort order preservation is a mandatory search invariant.
     */
    private Boolean preserveExplicitSortOrder;

    private Boolean fallbackToRetrievalOrderOnStrategyFailure;

    private Map<String, Boolean> featureFlags;

    @Valid
    private CrossDomainConfigDto crossDomain;

    @Valid
    private CandidateWeightsConfigDto candidateWeights;

    @Valid
    private JobWeightsConfigDto jobWeights;

    @Valid
    private CompanyWeightsConfigDto companyWeights;

    @Valid
    private DocumentWeightsConfigDto documentWeights;
}

