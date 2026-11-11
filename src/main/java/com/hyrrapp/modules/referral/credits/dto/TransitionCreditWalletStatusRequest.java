package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransitionCreditWalletStatusRequest {

    @NotNull(message = "Target wallet status is required")
    private HirrCreditWalletStatus targetStatus;

    @NotBlank(message = "Reason is required for wallet status transitions")
    private String reason;
}

