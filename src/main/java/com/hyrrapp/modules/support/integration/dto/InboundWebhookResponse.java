package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundWebhookResponse {
    private String recordId;
    private String status; // ACCEPTED, DUPLICATE, REJECTED
    private String message;
    private Instant receivedAt;
}

