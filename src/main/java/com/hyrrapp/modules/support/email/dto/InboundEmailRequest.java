package com.hyrrapp.modules.support.email.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundEmailRequest {

    /**
     * Unique RFC 2822 / 5322 Message-ID (e.g., <20261114090000.abc123@client.com>)
     */
    @NotBlank(message = "messageId is required")
    private String messageId;

    /**
     * Sender email address
     */
    @NotBlank(message = "senderEmail is required")
    private String senderEmail;

    /**
     * Sender display name
     */
    private String senderName;

    /**
     * Recipient email address (e.g., support+HIRR-7K4P9X2M@hirrapp.com or support@hirrapp.com)
     */
    private String recipientEmail;

    /**
     * Inbound channel address or mail route
     */
    private String channelAddress;

    /**
     * Email subject
     */
    @NotBlank(message = "subject is required")
    private String subject;

    /**
     * Plain text message body
     */
    private String bodyText;

    /**
     * HTML message body
     */
    private String bodyHtml;

    /**
     * RFC 2822 In-Reply-To header
     */
    private String inReplyTo;

    /**
     * RFC 2822 References header (comma or space separated, or individual tokens)
     */
    private String references;

    /**
     * External mail provider event ID or idempotency key
     */
    private String providerEventId;

    /**
     * Ingestion timestamp
     */
    @Builder.Default
    private Instant receivedAt = Instant.now();

    /**
     * Attachment metadata list
     */
    private List<InboundAttachmentDto> attachments;
}

