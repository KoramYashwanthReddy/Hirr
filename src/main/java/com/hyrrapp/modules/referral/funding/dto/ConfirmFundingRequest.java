package com.hyrrapp.modules.referral.funding.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmFundingRequest {

    @NotBlank(message = "Gateway payment ID or proof reference is required")
    private String gatewayPaymentId;

    private String gatewayOrderId;

    private String gatewaySignature;

    private String verificationNotes;
}

