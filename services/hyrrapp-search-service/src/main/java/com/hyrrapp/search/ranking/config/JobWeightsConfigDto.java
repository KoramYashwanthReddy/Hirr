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
public class JobWeightsConfigDto {

    @DecimalMin(value = "0.0", message = "titlePhraseMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "titlePhraseMatchWeight must be <= 5.0")
    private Double titlePhraseMatchWeight;

    @DecimalMin(value = "0.0", message = "titleTokenMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "titleTokenMatchWeight must be <= 3.0")
    private Double titleTokenMatchWeight;

    @DecimalMin(value = "0.0", message = "titleSynonymMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "titleSynonymMatchWeight must be <= 3.0")
    private Double titleSynonymMatchWeight;

    @DecimalMin(value = "0.0", message = "maxTitleMatchBoost must be >= 0.0")
    @DecimalMax(value = "5.0", message = "maxTitleMatchBoost must be <= 5.0")
    private Double maxTitleMatchBoost;

    @DecimalMin(value = "0.0", message = "primarySkillMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "primarySkillMatchWeight must be <= 5.0")
    private Double primarySkillMatchWeight;

    @DecimalMin(value = "0.0", message = "synonymSkillMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "synonymSkillMatchWeight must be <= 3.0")
    private Double synonymSkillMatchWeight;

    @DecimalMin(value = "0.0", message = "maxSkillMatchBoost must be >= 0.0")
    @DecimalMax(value = "10.0", message = "maxSkillMatchBoost must be <= 10.0")
    private Double maxSkillMatchBoost;

    @DecimalMin(value = "0.0", message = "departmentAlignmentWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "departmentAlignmentWeight must be <= 3.0")
    private Double departmentAlignmentWeight;

    @DecimalMin(value = "0.0", message = "locationOrModeAlignmentWeight must be >= 0.0")
    @DecimalMax(value = "2.0", message = "locationOrModeAlignmentWeight must be <= 2.0")
    private Double locationOrModeAlignmentWeight;

    @DecimalMin(value = "0.0", message = "maxContextualAlignmentBoost must be >= 0.0")
    @DecimalMax(value = "3.0", message = "maxContextualAlignmentBoost must be <= 3.0")
    private Double maxContextualAlignmentBoost;
}

