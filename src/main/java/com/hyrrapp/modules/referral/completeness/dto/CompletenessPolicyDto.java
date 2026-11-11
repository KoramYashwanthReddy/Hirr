package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompletenessPolicyDto {
    private Long id;
    private String policyCode;
    private String name;
    private String description;
    private CompletenessPolicyScope scope;
    private Long companyId;
    private Long jobId;
    private Long campaignId;
    private Integer activeVersion;
    private CompletenessPolicyStatus status;
    @Builder.Default
    private List<CompletenessRuleConfigDto> rules = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

