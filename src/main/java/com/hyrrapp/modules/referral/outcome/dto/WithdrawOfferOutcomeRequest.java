package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.OutcomeReasonCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WithdrawOfferOutcomeRequest {

    @NotNull(message = "offerId is required")
    private Long offerId;

    private OutcomeReasonCategory reasonCategory;

    @Size(max = 2000)
    private String withdrawalReason;

    @Size(max = 128)
    private String idempotencyKey;
}

