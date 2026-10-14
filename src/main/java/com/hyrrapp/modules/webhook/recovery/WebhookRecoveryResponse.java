package com.hyrrapp.modules.webhook.recovery;

import java.time.LocalDateTime;

public record WebhookRecoveryResponse(String deliveryId, Long endpointId, String eventId, String eventType, String status, String failureCode, String failureMessage, Integer httpStatus, Integer attemptCount, Integer maxAttempts, LocalDateTime failedAt, LocalDateTime deadLetteredAt, boolean replayEligible, String replayIneligibilityReason) { }
