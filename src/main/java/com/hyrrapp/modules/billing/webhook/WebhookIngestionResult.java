package com.hyrrapp.modules.billing.webhook;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookIngestionResult {

    private boolean accepted;
    private boolean duplicate;
    private String eventId;
    private String providerEventId;
    private String eventType;
    private WebhookProcessingStatus status;
    private String message;
    private int httpStatusCode;
    private Map<String, Object> metadata;

    public static WebhookIngestionResult accepted(String eventId, String providerEventId, String eventType) {
        return WebhookIngestionResult.builder()
                .accepted(true)
                .duplicate(false)
                .eventId(eventId)
                .providerEventId(providerEventId)
                .eventType(eventType)
                .status(WebhookProcessingStatus.ACCEPTED)
                .message("Webhook event durably accepted for processing")
                .httpStatusCode(200)
                .build();
    }

    public static WebhookIngestionResult duplicate(String eventId, String providerEventId, WebhookProcessingStatus currentStatus) {
        return WebhookIngestionResult.builder()
                .accepted(true)
                .duplicate(true)
                .eventId(eventId)
                .providerEventId(providerEventId)
                .status(currentStatus)
                .message("Duplicate webhook event delivery recognized; side-effects will not be repeated")
                .httpStatusCode(200)
                .build();
    }

    public static WebhookIngestionResult rejected(String reason, int statusCode) {
        return WebhookIngestionResult.builder()
                .accepted(false)
                .duplicate(false)
                .status(WebhookProcessingStatus.FAILED)
                .message(reason)
                .httpStatusCode(statusCode)
                .build();
    }
}
