package com.hyrrapp.modules.referral.privacy.dto;

import com.hyrrapp.modules.referral.privacy.enums.ReferralRetentionAction;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateReferralRetentionPolicyRequest {

    @Min(value = 1, message = "retentionDays must be at least 1")
    private Integer retentionDays;

    private ReferralRetentionAction action;

    private Boolean enabled;

    private String description;
}

