package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentWebhookEventDto {
    private Long id;
    private String eventId;
    private String provider;
    private String providerEventId;
    private String eventType;
    private String status;
    private boolean signatureValid;
    private int attemptCount;
    private int maxAttempts;
    private String failureCategory;
    private String failureReason;
    private String providerOrderId;
    private String providerPaymentId;
    private LocalDateTime createdAt;
    private LocalDateTime processedAt;
}

