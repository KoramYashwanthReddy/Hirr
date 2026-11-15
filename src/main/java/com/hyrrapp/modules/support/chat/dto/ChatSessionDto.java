package com.hyrrapp.modules.support.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSessionDto {

    private String sessionId;
    private Long customerId;
    private String customerEmail;
    private String customerName;
    private String companyId;

    private Long assignedAgentId;
    private String assignedAgentEmail;
    private String assignedAgentName;

    private String queueId;
    private String queueName;

    private ChatSessionStatus status;
    private String subject;
    private String initialMessage;

    private int messageCount;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant startedAt;
    private Instant lastActivityAt;
    private Instant endedAt;
    private String endReason;

    private String convertedTicketReference;
    private Instant convertedAt;

    private String clientIdempotencyKey;
}

