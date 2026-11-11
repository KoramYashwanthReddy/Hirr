package com.hyrrapp.modules.referral.dto;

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
public class ReferralRiskFindingDto {
    private Long id;
    private Long assessmentId;
    private String ruleCode;
    private Integer ruleVersion;
    private RiskSeverity findingSeverity;
    private Integer scoreContribution;
    private String reasonCode;
    private String title;
    private String explanation;
    private String evidenceReference;
    private String evidenceMetadata;
    private LocalDateTime evidenceTimestamp;
    private LocalDateTime createdAt;
}

