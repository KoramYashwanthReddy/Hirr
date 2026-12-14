package com.hyrrapp.common.financial.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
    @Size(max = 128)
    private String providerEventId;

    @NotBlank(message = "eventType is required")
    @Size(max = 64)
    private String eventType;

    @NotBlank(message = "signature is required")
    private String signature;

    @NotBlank(message = "payload is required")
    @Size(max = 65536)
    private String payload;

    private Long timestamp;
}

