package com.hyrrapp.modules.referral.credits.event;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Value
@Builder
public class CreditReservationReleasedEvent {
    String reservationReference;
    String walletReference;
    Long ownerUserId;
    Long companyId;
    BigDecimal releasedAmount;
    String releaseReason;
    String ledgerTransactionReference;
    LocalDateTime releasedAt;
}

