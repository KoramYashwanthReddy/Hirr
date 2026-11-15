package com.hyrrapp.modules.support.omnichannel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundOmnichannelWebhookRequest {

    @NotBlank(message = "Provider code is required")
    private String providerCode;

    @NotBlank(message = "Webhook event ID is required")
    private String webhookEventId;

    @NotBlank(message = "Channel ID is required")
    private String channelId;

    @NotBlank(message = "External message ID is required")
    private String externalMessageId;

    @NotBlank(message = "Sender endpoint is required")
    private String senderEndpoint;

    private String senderName;
    private String recipientEndpoint;
    private String subject;

    @NotBlank(message = "Message content is required")
    private String content;

    private String ticketReference;
    private String inReplyToMessageId;
    private String companyId;
    private Long webhookTimestampEpochSeconds;
    private String webhookSignature;
    private List<OmnichannelAttachmentInputDto> attachments;
}

