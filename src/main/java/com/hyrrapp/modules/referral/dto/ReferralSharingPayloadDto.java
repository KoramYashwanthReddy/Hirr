package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.SharingChannel;
import com.hyrrapp.modules.referral.model.TokenScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralSharingPayloadDto {
    private Long tokenId;
    private String tokenValue;
    private String canonicalUrl;
    private Long companyId;
    private String companyDisplayName;
    private Long campaignId;
    private String campaignName;
    private Long jobId;
    private String jobTitle;
    private TokenScope tokenScope;
    private String suggestedSubject;
    private String suggestedMessage;
    private Map<String, String> channelUrls;
    private List<SharingChannel> supportedChannels;
    private boolean shareable;
    private LocalDateTime expiresAt;
}

