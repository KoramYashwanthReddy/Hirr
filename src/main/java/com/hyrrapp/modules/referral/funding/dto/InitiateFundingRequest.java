package com.hyrrapp.modules.referral.funding.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InitiateFundingRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "1.00", message = "Funding amount must be at least 1.00")
    @JsonProperty("amount")
    private BigDecimal amount;

    @JsonProperty("currency")
    private String currency; // Defaults to USD or company funding account currency

    @JsonProperty("fundingMethod")
    private FundingMethod fundingMethod; // Defaults to GATEWAY_CHECKOUT

    @JsonProperty("idempotencyKey")
    private String idempotencyKey;

    @JsonProperty("notes")
    private String notes;

    @JsonProperty("isSimulation")
    private boolean isSimulation; // Supported for sandbox/test environments

    public boolean isSimulation() {
        return isSimulation;
    }

    public void setSimulation(boolean simulation) {
        this.isSimulation = simulation;
    }
}
