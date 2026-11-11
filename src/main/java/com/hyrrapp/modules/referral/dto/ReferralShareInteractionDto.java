package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralShareInteractionDto {
    private Long id;
    private Long tokenId;
    private Long companyId;
    private Long campaignId;
    private Long actorUserId;
    private SharingChannel channel;
    private ShareInteractionOutcome outcome;
    private String idempotencyKey;
    private LocalDateTime createdAt;
}

