package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.RiskSeverity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRiskRuleRequest {

    private String ruleName;
    private String description;

    @Min(value = 1, message = "Weight must be at least 1")
    @Max(value = 100, message = "Weight cannot exceed 100")
    private Integer weight;

    private RiskSeverity severity;
    private Boolean enabled;
    private String reason;
}

