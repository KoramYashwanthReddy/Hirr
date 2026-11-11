package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditTransactionValidationResultDto {
    private boolean valid;
    private HirrCreditTransactionType transactionType;
    private HirrCreditAccountType accountType;
    private BigDecimal normalizedCreditQuantity;
    private BigDecimal projectedAvailableCredits;
    private CreditRewardLifecycleState validatedTargetState;
    private String errorCode;
    private List<String> violations;
}

