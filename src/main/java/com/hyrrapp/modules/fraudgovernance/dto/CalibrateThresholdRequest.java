package com.hyrrapp.modules.fraudgovernance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalibrateThresholdRequest {

    @NotBlank(message = "Candidate threshold name is required")
    private String candidateThresholdName;

    @NotNull(message = "Candidate threshold value is required")
    private Double candidateThresholdValue;

    @Builder.Default
    private Integer evaluationPeriodDays = 30;

    private Long companyId;
}

