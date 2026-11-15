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
public class ChatToTicketResultDto {

    private String sessionId;
    private String ticketReference;
    private Long ticketId;
    private String subject;
    private String status;
    private int conversationMessagesImported;
    private boolean isAlreadyConverted;
    private Instant convertedAt;
    private String message;
}

