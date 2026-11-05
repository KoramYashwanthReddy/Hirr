package com.hyrrapp.modules.billing.enforcement.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuotaReservationRequest {

    @NotNull(message = "Company ID must not be null")
    private Long companyId;

    @NotBlank(message = "Feature key must not be blank")
    private String featureKey;

    @Builder.Default
    @Min(value = 1, message = "Quantity must be at least 1")
    private Long quantity = 1L;

    @NotBlank(message = "Idempotency key must not be blank")
    private String idempotencyKey;

    @Builder.Default
    private Long ttlSeconds = 900L; // default 15 minutes

    private String metadataJson;
}

