package com.hyrrapp.common.closure.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskItemDto {
    private String riskId;
    private String description;
    private String probability; // LOW, MEDIUM, HIGH
    private String impact;      // LOW, MEDIUM, HIGH, CRITICAL
    private String existingControls;
    private String remainingExposure;
    private String requiredAction;
    private String owner;
    private Boolean releaseImpact;
}

