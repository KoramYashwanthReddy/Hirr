package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.SharingChannel;
import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShareableReferralLinkDto {
    private Long tokenId;
    private String tokenValue;
    private String maskedToken;
    private Long companyId;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private TokenScope tokenScope;
    private String canonicalUrl;
    private TokenStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private boolean shareable;
    private String unshareableReason;
    private List<SharingChannel> supportedChannels;
}

