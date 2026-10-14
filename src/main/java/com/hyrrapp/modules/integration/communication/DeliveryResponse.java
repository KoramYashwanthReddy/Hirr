package com.hyrrapp.modules.integration.communication;

import lombok.Builder;
import lombok.Value;
import java.time.LocalDateTime;
@Value @Builder
public class DeliveryResponse {
    Long id; Long integrationId; String providerId; String channel; String destination; DeliveryStatus status;
    int attemptCount; String failureSummary; LocalDateTime acceptedAt; LocalDateTime createdAt;
}
