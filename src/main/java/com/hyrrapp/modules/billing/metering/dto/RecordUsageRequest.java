package com.hyrrapp.modules.billing.metering.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordUsageRequest {

    private Long billingAccountId;
    private Long companyId;
    private Long userId;

    @NotBlank(message = "Metric key is required")
    private String metricKey;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
    private BigDecimal quantity;

    private String measurementUnit;

    private LocalDateTime eventTimestamp;

    @NotBlank(message = "Source type is required")
    @Builder.Default
    private String sourceType = "API";

    private String sourceEventId;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;

    private String resourceId;

    private Long subscriptionId;

    private String metadataJson;
}
