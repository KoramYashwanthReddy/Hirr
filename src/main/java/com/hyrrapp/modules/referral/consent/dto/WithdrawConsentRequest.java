package com.hyrrapp.modules.referral.consent.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WithdrawConsentRequest {

    @Size(max = 1000)
    private String withdrawalReason;

    @Size(max = 128)
    private String idempotencyKey;
}

