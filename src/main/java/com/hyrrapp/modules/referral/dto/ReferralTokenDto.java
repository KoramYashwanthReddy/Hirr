package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTokenDto {
    private Long id;
    private String tokenValue;
    private String maskedToken;
    private String canonicalUrl;
    private Long companyId;
    private Long campaignId;
    private String campaignName;
    private String campaignCode;
    private Long jobId;
    private String jobTitle;
    private TokenScope tokenScope;
    private TokenStatus status;
    private String tokenFormatVersion;
    private Integer entropyBits;
    private String idempotencyKey;
    private Long createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Module 14: Lifecycle & Expiration fields
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;
    private Long revokedByUserId;
    private String revocationReason;
    private String revocationReasonCode;
    private boolean expired;
    private boolean revoked;
    private boolean currentlyValid;
    private Long remainingValiditySeconds;
}
