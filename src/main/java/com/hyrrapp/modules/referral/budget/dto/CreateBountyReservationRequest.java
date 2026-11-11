package com.hyrrapp.modules.referral.budget.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateBountyReservationRequest {

    @JsonProperty("referralId")
    private Long referralId;

    @JsonProperty("applicationId")
    private Long applicationId;

    @NotBlank(message = "Reward obligation reference is mandatory")
    @JsonProperty("rewardObligationReference")
    private String rewardObligationReference;

    @NotNull(message = "Reservation amount is required")
    @DecimalMin(value = "0.01", message = "Reservation amount must be positive")
    @JsonProperty("amount")
    private BigDecimal amount;

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("idempotencyKey")
    private String idempotencyKey;

    @JsonProperty("holdDurationDays")
    @Builder.Default
    private Integer holdDurationDays = 30;
}

