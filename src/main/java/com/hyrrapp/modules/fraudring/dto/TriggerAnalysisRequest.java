package com.hyrrapp.modules.fraudring.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerAnalysisRequest {

    private Long campaignId;

    @Min(value = 1, message = "Lookback days must be at least 1")
    @Max(value = 90, message = "Lookback days cannot exceed 90")
    @Builder.Default
    private Integer lookbackDays = 30;

    @Min(value = 1, message = "Max traversal depth must be at least 1")
    @Max(value = 5, message = "Max traversal depth cannot exceed 5")
    @Builder.Default
    private Integer maxTraversalDepth = 3;
}

