package com.hyrrapp.modules.referral.funding.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralBalanceDto {

    private Long companyId;
    private Long fundingAccountId;
    private String accountNumber;
    private String currency;
    private BigDecimal availableBalance;
    private BigDecimal reservedBalance;
    private BigDecimal restrictedBalance;
    private BigDecimal totalFundedBalance;
    private BigDecimal lifetimeFunded;
    private BigDecimal lifetimeDisbursed;
    private String accountStatus;
    private LocalDateTime asOfTimestamp;
    private boolean isOperational;
}

