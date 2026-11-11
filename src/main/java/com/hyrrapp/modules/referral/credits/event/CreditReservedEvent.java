package com.hyrrapp.modules.referral.credits.event;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Value
@Builder
public class CreditReservedEvent {
    String reservationReference;
    String walletReference;
    Long ownerUserId;
    Long companyId;
    BigDecimal amount;
    RedeemableFeatureType featureType;
    String businessOperationType;
    String businessOperationReference;
    String ledgerTransactionReference;
    LocalDateTime expiresAt;
    LocalDateTime reservedAt;
}

