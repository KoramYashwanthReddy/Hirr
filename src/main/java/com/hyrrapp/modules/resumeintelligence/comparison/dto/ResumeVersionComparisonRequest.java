package com.hyrrapp.modules.resumeintelligence.comparison.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeVersionComparisonRequest {

    private Long documentId;

    @NotNull(message = "Baseline version number is required")
    @Positive(message = "Baseline version number must be positive")
    private Integer baselineVersionNumber;

    @NotNull(message = "Comparison version number is required")
    @Positive(message = "Comparison version number must be positive")
    private Integer comparisonVersionNumber;
}

