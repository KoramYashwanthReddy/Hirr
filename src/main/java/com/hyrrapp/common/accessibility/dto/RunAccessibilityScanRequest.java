package com.hyrrapp.common.accessibility.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunAccessibilityScanRequest {
    @NotBlank(message = "Scope URL is required")
    private String scopeUrl;

    @NotBlank(message = "Page name is required")
    private String pageName;

    @Builder.Default
    private String evaluationType = "AUTOMATED_SCAN"; // AUTOMATED_SCAN, MANUAL_AUDIT, ASSISTIVE_TECH_VERIFICATION

    @Builder.Default
    private String wcagConformanceLevel = "AA";

    private String evaluator;
    private String notes;
}

