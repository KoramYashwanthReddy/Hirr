package com.hyrrapp.modules.billing.dto.superadmin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Super Admin Webhook Event Explorer DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminWebhookEventDto {

    private Long id;
    private String eventId;
    private String provider;
    private String providerEventId;
    private String eventType;
    private String status;
    private boolean signatureValid;
    private int attemptCount;
    private int maxAttempts;
    private LocalDateTime nextRetryAt;
    private LocalDateTime processedAt;
    private String lastErrorMessage;
    private String lastErrorCategory;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long paymentTransactionId;
    private boolean canReplay;
    private LocalDateTime createdAt;
}
