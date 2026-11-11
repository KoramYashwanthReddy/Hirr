package com.hyrrapp.modules.referral.dto;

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
public class PublicReferralTokenResolutionDto {
    private String tokenValue;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private TokenScope tokenScope;
    private boolean active;
    private boolean valid;
    private String status;

    // Module 14: Lifecycle & Expiration details (safe public visibility)
    private LocalDateTime expiresAt;
    private String invalidReason;
}
