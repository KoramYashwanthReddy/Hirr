package com.hyrrapp.modules.support.integration.dto;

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
public class WebhookSubscriptionDto {
    private String subscriptionId;
    private String integrationId;
    private String destinationUrl;
    private List<String> selectedEventTypes;
    private String contractVersion;
    private String status;
    private Instant createdAt;
    private Instant updatedAt;
}

