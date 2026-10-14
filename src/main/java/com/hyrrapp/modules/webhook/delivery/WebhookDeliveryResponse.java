package com.hyrrapp.modules.webhook.delivery;

import java.time.LocalDateTime;

public record WebhookDeliveryResponse(String deliveryId, String eventId, String eventType,
                                      WebhookDeliveryStatus status, int attemptCount, int maxAttempts,
                                      LocalDateTime nextAttemptAt, LocalDateTime createdAt,
                                      LocalDateTime completedAt, Integer lastHttpStatus,
                                      String failureCode, String failureMessage) {
    public static WebhookDeliveryResponse from(WebhookDelivery d) {
        return new WebhookDeliveryResponse(d.getDeliveryId(), d.getEventId(), d.getEventType(), d.getStatus(),
                d.getAttemptCount() == null ? 0 : d.getAttemptCount(), d.getMaxAttempts() == null ? 5 : d.getMaxAttempts(),
                d.getNextAttemptAt(), d.getCreatedAt(), d.getCompletedAt(), d.getLastHttpStatus(),
                d.getFailureCode(), d.getFailureMessage());
    }
}
