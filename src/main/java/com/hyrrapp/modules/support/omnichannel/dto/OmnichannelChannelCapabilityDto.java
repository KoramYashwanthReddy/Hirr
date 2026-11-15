package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelChannelCapabilityDto {
    private String channelId;
    private String displayName;
    private String supportedDirection;
    private String providerCode;
    private boolean providerConfigured;
    private String operationalStatus; // OPERATIONAL, DEGRADED, UNCONFIGURED, DISABLED
    private String identityVerificationMethod;
    private boolean supportsReadReceipts;
    private boolean supportsAttachments;
    private int maxMessageLength;
    private long maxAttachmentSizeBytes;
    private List<String> allowedMimeTypes;
    private int maxRetryAttempts;
    private int retryBackoffSeconds;
    private boolean requiresExplicitConsent;
    private List<String> supportedDeliveryStatuses;
}

