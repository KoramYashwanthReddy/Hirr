package com.hyrrapp.modules.referral.completeness.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompletenessPolicyVersionDto {
    private Long id;
    private Long policyId;
    private Integer versionNumber;
    @Builder.Default
    private List<CompletenessRuleConfigDto> rules = new ArrayList<>();
    private String changeSummary;
    private Long createdByUserId;
    private LocalDateTime effectiveFrom;
}

