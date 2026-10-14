package com.hyrrapp.modules.webhook.delivery;

public enum WebhookDeliveryStatus {
    PENDING, DELIVERING, RETRY_SCHEDULED, SUCCEEDED, FAILED, DEAD_LETTERED, CANCELLED
}
