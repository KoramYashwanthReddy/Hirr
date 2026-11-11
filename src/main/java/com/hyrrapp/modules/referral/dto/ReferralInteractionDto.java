package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralInteractionOutcome;
import com.hyrrapp.modules.referral.model.ReferralInteractionType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralInteractionDto {

    private Long id;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long tokenId;
    private Long referrerUserId;
    private Long candidateUserId;
    private String candidateEmail;
    private Long attributionId;
    private ReferralInteractionType interactionType;
    private ReferralInteractionOutcome interactionOutcome;
    private String visitorContextToken;
    private LocalDateTime createdAt;
}

