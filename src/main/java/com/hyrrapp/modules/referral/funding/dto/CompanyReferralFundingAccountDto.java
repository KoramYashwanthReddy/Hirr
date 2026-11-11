package com.hyrrapp.modules.referral.funding.dto;

import com.hyrrapp.modules.referral.funding.enums.FundingAccountStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralFundingAccountDto {

    private Long id;
    private Long companyId;
    private String accountNumber;
    private String currency;
    private FundingAccountStatus status;
    private BigDecimal totalFundedBalance;
    private BigDecimal reservedBalance;
    private BigDecimal restrictedBalance;
    private BigDecimal availableBalance;
    private BigDecimal lifetimeFunded;
    private BigDecimal lifetimeDisbursed;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

