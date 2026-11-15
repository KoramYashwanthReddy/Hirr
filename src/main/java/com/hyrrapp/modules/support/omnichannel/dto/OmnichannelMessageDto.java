package com.hyrrapp.modules.support.omnichannel.dto;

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
public class OmnichannelMessageDto {
    private String messageId;
    private String conversationId;
    private String ticketReference;
    private String companyId;
    private String channelId;
    private String direction; // INBOUND, OUTBOUND
    private String visibility; // PUBLIC, INTERNAL
    private Long senderUserId;
    private String senderIdentity;
    private String senderName;
    private String senderRole;
    private String recipientIdentity;
    private String content;
    private String contentType;
    private String externalMessageId;
    private String idempotencyKey;
    private String replyToMessageId;
    private String correlationId;
    private List<String> attachmentReferences;
    private String deliveryStatus; // RECEIVED, ACCEPTED, QUEUED, SENDING, SENT, DELIVERED, READ, FAILED, RETRY_PENDING, CANCELLED
    private String readReceiptSupportStatus; // SUPPORTED, UNSUPPORTED_BY_CHANNEL
    private String failureCategory;
    private String failureReason;
    private int attemptCount;
    private int maxAttempts;
    private boolean retryEligible;
    private boolean reconciliationRequired;
    private boolean deduplicated;
    private Instant receivedAt;
    private Instant queuedAt;
    private Instant sentAt;
    private Instant deliveredAt;
    private Instant readAt;
    private Instant failedAt;
    private Instant createdAt;
}

