package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;

/**
 * Request payload to release an active or partially-consumed reservation, returning unconsumed credits to AVAILABLE.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseCreditReservationRequest {

    @NotBlank(message = "reservationReference is required")
    private String reservationReference;

    /**
     * Optional partial release amount. If null, releases all remaining unconsumed credits.
     */
    @DecimalMin(value = "0.01", message = "releaseAmount must be greater than zero")
    private BigDecimal releaseAmount;

    @NotBlank(message = "releaseReason is required")
    private String releaseReason;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

