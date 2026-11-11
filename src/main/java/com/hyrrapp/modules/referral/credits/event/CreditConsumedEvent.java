package com.hyrrapp.modules.referral.credits.event;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Value
@Builder
public class CreditConsumedEvent {
    String reservationReference;
    String walletReference;
    Long ownerUserId;
    Long companyId;
    BigDecimal amountConsumed;
    BigDecimal amountReleased;
    RedeemableFeatureType featureType;
    String businessOperationReference;
    String ledgerTransactionReference;
    LocalDateTime consumedAt;
}

