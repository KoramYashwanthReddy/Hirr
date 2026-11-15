package com.hyrrapp.modules.support.identityresolution.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnifiedConversationTimelineItemDto {
    private String itemId;
    private String itemType; // TICKET, LIVE_CHAT_SESSION, EMAIL_DELIVERY, CONVERSATION_MESSAGE
    private ChannelType channel;
    private String reference;
    private String title;
    private String snippet;
    private String status;
    private Instant timestamp;
    private String actorName;
    private String actorType; // CUSTOMER, AGENT, SYSTEM
    private String relatedTicketReference;
}

