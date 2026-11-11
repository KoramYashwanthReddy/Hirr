package com.hyrrapp.modules.referral.ledger.period.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CloseFinancialPeriodRequest {

    private String closingNotes;

    @Builder.Default
    private Boolean allowCloseWithException = false;

    private String exceptionAuthorizationReference;

    private String idempotencyKey;
}

