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
public class DocumentWeightsConfigDto {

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

    @DecimalMin(value = "0.0", message = "categoryMatchWeight must be >= 0.0")
    @DecimalMax(value = "5.0", message = "categoryMatchWeight must be <= 5.0")
    private Double categoryMatchWeight;

    @DecimalMin(value = "0.0", message = "filenameMatchWeight must be >= 0.0")
    @DecimalMax(value = "3.0", message = "filenameMatchWeight must be <= 3.0")
    private Double filenameMatchWeight;
}

