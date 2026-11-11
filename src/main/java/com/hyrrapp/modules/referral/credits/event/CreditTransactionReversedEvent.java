package com.hyrrapp.modules.referral.credits.event;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Value
@Builder
public class CreditTransactionReversedEvent {
    String compensatingTransactionReference;
    String originalTransactionReference;
    String walletReference;
    Long ownerUserId;
    Long companyId;
    HirrCreditTransactionType compensatingTransactionType;
    BigDecimal reversalAmount;
    CreditReversalReasonType reversalReasonType;
    LocalDateTime reversedAt;
}

