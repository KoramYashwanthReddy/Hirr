package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignSchedulerSweepResultDto {

    private String sweepId;
    private LocalDateTime executedAt;
    private int activatedCampaignCount;
    private int closedCampaignCount;
    private List<Long> activatedCampaignIds;
    private List<Long> closedCampaignIds;
    private List<String> failures;
}

