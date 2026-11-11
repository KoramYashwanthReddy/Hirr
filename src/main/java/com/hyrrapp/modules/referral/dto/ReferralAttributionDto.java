package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.AttributionScope;
import com.hyrrapp.modules.referral.model.AttributionSource;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import com.hyrrapp.modules.referral.model.TokenScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAttributionDto {
    private Long id;
    private Long companyId;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private Long tokenId;
    private String maskedToken;
    private TokenScope tokenScope;
    private Long referrerUserId;
    private String referrerName;
    private String referrerEmail;
    private Long candidateUserId;
    private String candidateEmail;
    private Long jobApplicationId;
    private AttributionScope attributionScope;
    private AttributionSource attributionSource;
    private AttributionStatus status;
    private LocalDateTime firstInteractionAt;
    private LocalDateTime attributedAt;
    private LocalDateTime applicationAssociatedAt;
    private Integer attributionWindowDays;
    private Integer coolingOffPeriodDays;
    private boolean applicationAssociated;
    private boolean expired;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

