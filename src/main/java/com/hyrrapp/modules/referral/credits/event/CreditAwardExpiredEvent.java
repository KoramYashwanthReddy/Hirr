package com.hyrrapp.modules.referral.credits.event;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Domain event published when an available Hirr Credit award reaches expiration.
 */
@Value
@Builder
public class CreditAwardExpiredEvent {

    String creditAwardReference;
    String walletReference;
    Long companyId;
    Long referrerUserId;
    Long referralSubmissionId;
    BigDecimal expiredCreditQuantity;
    BigDecimal remainingUnexpiredCredits;
    String ledgerTransactionReference;
    LocalDateTime expiredAt;
    String policyReference;
    String triggerSource;
}

