package com.hyrrapp.modules.support.identityresolution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChannelIdentityDto {
    private String identityId;
    private Long customerId;
    private String customerEmail;
    private ChannelType channelType;
    private String channelIdentifier;
    private ChannelIdentityVerificationStatus verificationStatus;
    private String verificationMethod;
    private Instant verifiedAt;
    private boolean isPrimary;
    private String companyId;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant lastUsedAt;
}

