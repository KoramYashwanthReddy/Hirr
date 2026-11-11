package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignLifecycleHistoryDto {

    private Long id;
    private Long campaignId;
    private Long companyId;
    private ReferralCampaignStatus fromStatus;
    private ReferralCampaignStatus toStatus;
    private Long actorUserId;
    private String actorRole;
    private String transitionReason;
    private String correlationId;
    private LocalDateTime transitionTimestamp;
}

