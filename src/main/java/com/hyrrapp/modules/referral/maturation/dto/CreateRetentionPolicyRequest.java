package com.hyrrapp.modules.referral.maturation.dto;

import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRetentionPolicyRequest {

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private Long campaignId;

    @NotNull(message = "Retention days is required")
    @Min(value = 0, message = "Retention days cannot be negative")
    private Integer retentionDays;

    @Builder.Default
    private Boolean requiresJoiningConfirmation = true;

    @Builder.Default
    private Boolean disqualifyOnEarlyTermination = true;

    @Builder.Default
    private DeadlineConvention deadlineConvention = DeadlineConvention.END_OF_DAY;

    @Builder.Default
    private String timeZone = "UTC";

    private String description;
}

