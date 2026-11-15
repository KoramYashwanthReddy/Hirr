package com.hyrrapp.modules.support.omnichannel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelDeliveryStatusCallbackRequest {

    @NotBlank(message = "Provider code is required")
    private String providerCode;

    @NotBlank(message = "Webhook event ID is required")
    private String webhookEventId;

    @NotBlank(message = "Channel ID is required")
    private String channelId;

    private String messageId;
    private String externalMessageId;

    @NotBlank(message = "Reported delivery status is required")
    private String reportedStatus; // SENT, DELIVERED, READ, FAILED

    private String failureCategory;
    private String failureReason;
    private Long webhookTimestampEpochSeconds;
    private String webhookSignature;
}

