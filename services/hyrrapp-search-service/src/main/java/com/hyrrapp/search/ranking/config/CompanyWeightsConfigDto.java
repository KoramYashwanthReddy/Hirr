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
public class CompanyWeightsConfigDto {

    @DecimalMin(value = "0.0", message = "namePhraseMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "namePhraseMatchWeight must be <= 5.0")
    private Double namePhraseMatchWeight;

    @DecimalMin(value = "0.0", message = "nameTokenMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "nameTokenMatchWeight must be <= 3.0")
    private Double nameTokenMatchWeight;

    @DecimalMin(value = "0.0", message = "nameSynonymMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "nameSynonymMatchWeight must be <= 3.0")
    private Double nameSynonymMatchWeight;

    @DecimalMin(value = "0.0", message = "maxNameMatchBoost must be >= 0.0")
    @DecimalMax(value = "5.0", message = "maxNameMatchBoost must be <= 5.0")
    private Double maxNameMatchBoost;

    @DecimalMin(value = "0.0", message = "primaryIndustryMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "primaryIndustryMatchWeight must be <= 5.0")
    private Double primaryIndustryMatchWeight;

    @DecimalMin(value = "0.0", message = "synonymIndustryMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "synonymIndustryMatchWeight must be <= 3.0")
    private Double synonymIndustryMatchWeight;

    @DecimalMin(value = "0.0", message = "maxIndustryMatchBoost must be >= 0.0")
    @DecimalMax(value = "5.0", message = "maxIndustryMatchBoost must be <= 5.0")
    private Double maxIndustryMatchBoost;

    @DecimalMin(value = "0.0", message = "locationAlignmentWeight must be >= 0.0")
    @DecimalMax(value = "2.0", message = "locationAlignmentWeight must be <= 2.0")
    private Double locationAlignmentWeight;

    @DecimalMin(value = "0.0", message = "descriptionMatchWeight must be >= 0.0")
    @DecimalMax(value = "2.0", message = "descriptionMatchWeight must be <= 2.0")
    private Double descriptionMatchWeight;
}

