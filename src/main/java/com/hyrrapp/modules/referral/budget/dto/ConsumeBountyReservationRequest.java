package com.hyrrapp.modules.referral.budget.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConsumeBountyReservationRequest {

    @NotBlank(message = "Payout reference or settlement ID is mandatory")
    @JsonProperty("payoutReference")
    private String payoutReference;

    @JsonProperty("amount")
    private java.math.BigDecimal amount; // If null, fully consumes remaining reservation

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("releaseRemaining")
    private Boolean releaseRemaining; // If true and partial, releases remaining amount

    @JsonProperty("idempotencyKey")
    private String idempotencyKey;

    @JsonProperty("notes")
    private String notes;
}

