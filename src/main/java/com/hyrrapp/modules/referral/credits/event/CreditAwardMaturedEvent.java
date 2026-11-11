package com.hyrrapp.modules.referral.credits.event;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Domain event published when a pending Hirr Credit award successfully matures to AVAILABLE.
 */
@Value
@Builder
public class CreditAwardMaturedEvent {

    String creditAwardReference;
    String walletReference;
    Long companyId;
    Long referrerUserId;
    Long referralSubmissionId;
    BigDecimal creditQuantity;
    String ledgerTransactionReference;
    LocalDateTime maturedAt;
    String policyReference;
    String triggerSource;
}

