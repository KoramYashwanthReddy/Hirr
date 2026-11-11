package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.RiskRuleCategory;
import com.hyrrapp.modules.referral.model.RiskSeverity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRiskRuleDto {
    private Long id;
    private String ruleCode;
    private String ruleName;
    private String description;
    private RiskRuleCategory category;
    private Integer weight;
    private RiskSeverity severity;
    private String evidenceType;
    private Boolean enabled;
    private Integer ruleVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

