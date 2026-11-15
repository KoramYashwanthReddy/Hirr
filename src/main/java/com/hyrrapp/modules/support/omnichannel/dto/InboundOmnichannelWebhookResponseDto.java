package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundOmnichannelWebhookResponseDto {
    private String webhookEventId;
    private String processingOutcome; // PROCESSED, DUPLICATE_IGNORED, QUARANTINED_UNVERIFIED
    private boolean deduplicated;
    private boolean identityVerified;
    private String ticketReference;
    private String conversationId;
    private String messageId;
    private String correlationId;
    private String statusNote;
}

