package com.hyrrapp.modules.integration.webhook.inbound.dto;

import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundWebhookIngestResult {
    private String eventId;
    private String provider;
    private InboundWebhookStatus status;
    private boolean accepted;
    private boolean duplicate;
    private String message;
    private String challenge; // For Slack url_verification handshake
}
