package com.hyrrapp.common.financial.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessWebhookRequest {

    @Builder.Default
    private String provider = "RAZORPAY";

    @NotBlank(message = "providerEventId is required")
    private String providerEventId;

    @NotBlank(message = "eventType is required")
    private String eventType;

    private String signature;

    @NotBlank(message = "payload is required")
    private String payload;

    private Long timestamp;
}

