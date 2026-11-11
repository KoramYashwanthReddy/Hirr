package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReverseReferralCreditAwardRequest {

    @NotBlank
    private String creditAwardReference;

    private Long companyId;

    @NotNull
    private CreditReversalReasonType reversalReasonType;

    private String reversalNotes;

    private Boolean allowNegativeBalanceOverride;

    private String compensationCorrelationRef;

    private String sourceEventId;

    @NotBlank
    private String idempotencyKey;
}

