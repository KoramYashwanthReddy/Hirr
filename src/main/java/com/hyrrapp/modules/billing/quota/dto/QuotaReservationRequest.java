package com.hyrrapp.modules.billing.quota.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaReservationRequest {

    private Long billingAccountId;
    private Long companyId;
    private Long userId;

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    @NotBlank(message = "Reservation key is required")
    private String reservationKey;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Reserved quantity must be positive")
    @Builder.Default
    private BigDecimal requestedQuantity = BigDecimal.valueOf(1.0000);

    @Builder.Default
    private Long ttlSeconds = 900L; // 15 minutes default

    private Map<String, Object> metadata;
}
