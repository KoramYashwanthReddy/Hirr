package com.hyrrapp.modules.referral.funding.dto;

import com.hyrrapp.modules.referral.funding.enums.FundingMethod;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionStatus;
import com.hyrrapp.modules.referral.funding.enums.FundingTransactionType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyReferralFundingTransactionDto {

    private Long id;
    private String transactionReference;
    private Long fundingAccountId;
    private Long companyId;
    private FundingTransactionType transactionType;
    private FundingTransactionStatus status;
    private BigDecimal amount;
    private String currency;
    private FundingMethod fundingMethod;
    private String paymentGatewayProvider;
    private String gatewayOrderId;
    private String gatewayPaymentId;
    private String idempotencyKey;
    private String failureReason;
    private String notes;
    private Long initiatedByUserId;
    private Long verifiedByUserId;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

