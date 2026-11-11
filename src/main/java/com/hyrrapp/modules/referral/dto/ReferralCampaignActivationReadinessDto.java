package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignActivationReadinessDto {

    private Long campaignId;
    private String campaignCode;
    private Long companyId;
    private ReferralCampaignStatus currentStatus;
    private boolean canActivate;
    private List<ActivationCheckItemDto> checks;
    private LocalDateTime checkedAt;
}

