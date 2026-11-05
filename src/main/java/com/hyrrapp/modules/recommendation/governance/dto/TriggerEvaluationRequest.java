package com.hyrrapp.modules.recommendation.governance.dto;

import com.hyrrapp.modules.recommendation.governance.enums.EvaluationScope;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerEvaluationRequest {

    @NotNull(message = "Evaluation scope is required")
    @Builder.Default
    private EvaluationScope scope = EvaluationScope.GLOBAL;

    private Long companyId;

    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;

    @Builder.Default
    private String metricDefinitionsVersion = "v1.0";

    @Builder.Default
    private String recommendationRuleVersion = "v1.0-deterministic";

    private String notes;
}

