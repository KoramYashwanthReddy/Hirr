package com.hyrrapp.modules.referral.ledger.period.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyHistoricalBalanceRequest {

    private Integer snapshotVersion;

    private String notes;
}

