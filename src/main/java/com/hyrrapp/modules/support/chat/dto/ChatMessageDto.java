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
public class ChatMessageDto {

    private String messageId;
    private String sessionId;
    private Long senderUserId;
    private String senderEmail;
    private String senderName;
    private String senderRole;
    private String senderType; // CUSTOMER, AGENT, SYSTEM
    private String content;
    private String deliveryStatus; // SENT, DELIVERED, READ
    private String clientIdempotencyKey;
    private Instant sentAt;
}

