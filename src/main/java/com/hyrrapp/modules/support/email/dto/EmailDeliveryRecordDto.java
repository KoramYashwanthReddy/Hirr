package com.hyrrapp.modules.support.email.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDeliveryRecordDto {

    private String id;
    private String ticketReference;
    private String conversationMessageId;
    private String recipientEmail;
    private String recipientName;
    private String subject;
    private String messageId;
    private String inReplyTo;

    /**
     * Delivery state: PENDING, SENT, DELIVERED, FAILED, BOUNCED, RETRY_SCHEDULED
     */
    private String status;

    private int attemptCount;
    private Instant lastAttemptAt;
    private Instant nextAttemptAt;
    private Instant sentAt;
    private Instant deliveredAt;
    private Instant failedAt;
    private String failureReason;
    private boolean retryPermitted;
    private Instant createdAt;
}

