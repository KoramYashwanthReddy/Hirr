package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignTransitionRequest {

    @NotNull(message = "Target status is required")
    private ReferralCampaignStatus toStatus;

    private String reason;

    private LocalDateTime scheduledStartDate;

    private LocalDateTime scheduledEndDate;
}

