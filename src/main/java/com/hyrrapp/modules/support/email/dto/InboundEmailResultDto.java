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
public class InboundEmailResultDto {

    /**
     * Processing status: CREATED_NEW_TICKET, CORRELATED_TO_EXISTING_TICKET, DUPLICATE_IGNORED
     */
    private String status;

    private String ticketReference;
    private String messageId;
    private String conversationMessageId;
    private boolean isNewTicket;
    private String correlationStrategy;
    private String description;
    private Instant processedAt;
}

