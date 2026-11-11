package com.hyrrapp.modules.referral.completeness.dto;

import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCompletenessPolicyRequest {

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotBlank(message = "Name is required")
    private String name;

    private String description;

    @NotNull(message = "Scope is required")
    private CompletenessPolicyScope scope;

    private Long companyId;
    private Long jobId;
    private Long campaignId;

    @Builder.Default
    private List<CompletenessRuleConfigDto> rules = new ArrayList<>();
}

