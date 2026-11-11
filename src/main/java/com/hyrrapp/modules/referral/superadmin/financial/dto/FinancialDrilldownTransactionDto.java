package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialDrilldownTransactionDto {

    private Long transactionId;
    private String transactionReference;
    private Long accountPositionId;
    private Long companyId;
    private String companyName;
    private String transactionType;
    private BigDecimal quantity;
    private BigDecimal signedCreditDelta;
    private String creditAwardReference;
    private String status;
    private String description;
    private LocalDateTime createdAt;
}

