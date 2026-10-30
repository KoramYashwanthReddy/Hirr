package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfferDeliveryRequest {

    @Builder.Default
    private String deliveryChannel = "EMAIL";

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String recipientEmailOverride;

    private String customMessage;
}

