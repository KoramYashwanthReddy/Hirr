package com.hyrrapp.modules.support.email.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDeliveryStatusWebhookRequest {

    /**
     * Provider event identifier
     */
    @NotBlank(message = "providerEventId is required")
    private String providerEventId;

    /**
     * Provider or RFC message ID
     */
    private String providerMessageId;

    /**
     * Internal delivery attempt identifier (e.g., DELV-1001)
     */
    private String deliveryId;

    /**
     * Updated status: SENT, DELIVERED, FAILED, BOUNCED
     */
    @NotBlank(message = "status is required")
    private String status;

    private String reason;
    private String errorCode;

    @Builder.Default
    private Instant timestamp = Instant.now();
}

