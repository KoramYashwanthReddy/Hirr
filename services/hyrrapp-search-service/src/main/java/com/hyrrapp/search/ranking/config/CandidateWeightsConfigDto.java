package com.hyrrapp.search.ranking.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateWeightsConfigDto {

    @DecimalMin(value = "0.0", message = "primarySkillMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "primarySkillMatchWeight must be <= 5.0")
    private Double primarySkillMatchWeight;

    @DecimalMin(value = "0.0", message = "synonymSkillMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "synonymSkillMatchWeight must be <= 3.0")
    private Double synonymSkillMatchWeight;

    @DecimalMin(value = "0.0", message = "maxSkillMatchBoost must be >= 0.0")
    @DecimalMax(value = "10.0", message = "maxSkillMatchBoost must be <= 10.0")
    private Double maxSkillMatchBoost;

    @DecimalMin(value = "0.0", message = "headlinePhraseMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "headlinePhraseMatchWeight must be <= 5.0")
    private Double headlinePhraseMatchWeight;

    @DecimalMin(value = "0.0", message = "headlineTokenMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "headlineTokenMatchWeight must be <= 3.0")
    private Double headlineTokenMatchWeight;

    @DecimalMin(value = "0.0", message = "maxHeadlineMatchBoost must be >= 0.0")
    @DecimalMax(value = "5.0", message = "maxHeadlineMatchBoost must be <= 5.0")
    private Double maxHeadlineMatchBoost;

    @DecimalMin(value = "0.0", message = "locationAlignmentWeight must be >= 0.0")
    @DecimalMax(value = "2.0", message = "locationAlignmentWeight must be <= 2.0")
    private Double locationAlignmentWeight;
}

