package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateCompletenessPolicyRequest {
    private String name;
    private String description;
    private CompletenessPolicyStatus status;
    private List<CompletenessRuleConfigDto> rules;
    private String changeSummary;
}

