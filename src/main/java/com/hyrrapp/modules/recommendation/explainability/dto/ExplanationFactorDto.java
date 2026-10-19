package com.hyrrapp.modules.recommendation.explainability.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.explainability.model.ExplanationFactorCategory;
import com.hyrrapp.modules.recommendation.explainability.model.FactorStatus;
import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Granular evidence unit explaining one contributing factor towards a recommendation or ranking position.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExplanationFactorDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Categorical grouping of the factor */
    private ExplanationFactorCategory category;

    /** Human-readable label (e.g. "Required Skills", "Location Alignment", "Workflow SLA Deadline") */
    private String factorName;

    /** Status: MATCHED, NOT_MATCHED, UNVERIFIED, NOT_APPLICABLE */
    private FactorStatus status;

    /**
     * Genuine weight percentage (e.g. 40.0) if and only if explicitly calibrated by the source engine.
     * Null when factors are evaluated qualitatively.
     */
    private Double weightPercentage;

    /** Detailed transparent narrative explaining the evidence */
    private String evidenceDescription;

    /** Explicitly supported matched attributes (e.g. ["Java", "Spring Boot", "PostgreSQL"]) */
    @Builder.Default
    private List<String> matchedValues = new ArrayList<>();

    /** Requirements that are missing from profile or pending verification */
    @Builder.Default
    private List<String> missingOrUnverifiedValues = new ArrayList<>();
}
