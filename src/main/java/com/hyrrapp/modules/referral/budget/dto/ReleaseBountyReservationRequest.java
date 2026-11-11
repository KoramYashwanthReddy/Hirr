package com.hyrrapp.modules.referral.budget.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseBountyReservationRequest {

    @NotBlank(message = "Release reason is required for audit trail")
    @JsonProperty("releaseReason")
    private String releaseReason;

    @JsonProperty("amount")
    private java.math.BigDecimal amount; // If null, releases entire remaining reservation

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("idempotencyKey")
    private String idempotencyKey;
}

