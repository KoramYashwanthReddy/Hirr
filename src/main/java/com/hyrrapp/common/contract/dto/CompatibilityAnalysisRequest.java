package com.hyrrapp.common.contract.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompatibilityAnalysisRequest {
    private String contractId;
    @NotBlank
    private String baseSchema;
    @NotBlank
    private String candidateSchema;
    private String contractType; // API or EVENT
}

