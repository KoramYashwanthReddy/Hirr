package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTrendPointDto {
    private LocalDate date;
    private long referralCount;
    private BigDecimal creditsIssued;
    private long hiredCount;
}

