package com.hyrrapp.modules.referral.recovery.dto;

import com.hyrrapp.modules.referral.recovery.enums.SuspensionReasonCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SuspendCampaignRequest {

    private SuspensionReasonCode reasonCode;

    @NotBlank(message = "Suspension reason is mandatory")
    @Size(min = 5, max = 1000, message = "Suspension reason must be between 5 and 1000 characters")
    private String reason;

    private String notes;
}

