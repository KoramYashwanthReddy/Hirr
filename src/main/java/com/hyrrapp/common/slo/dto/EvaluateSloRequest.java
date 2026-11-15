package com.hyrrapp.common.slo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateSloRequest {
    @NotBlank(message = "SLO ID is required")
    private String sloId;

    @Builder.Default
    private Integer windowMinutes = 60;

    private Long simulatedEligibleEvents;
    private Long simulatedBadEvents;
}

