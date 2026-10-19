package com.hyrrapp.modules.billing.dunning;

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
public class CustomerRecoverySummaryDto {

    private boolean hasActiveRecoveryCase;
    private Long recoveryCaseId;
    private String recoveryCaseRef;
    private Long subscriptionId;
    private String status;
    private String failureCategory;
    private String customerSafeMessage;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime nextRetryAt;
    private int attemptCount;
    private int maxAttempts;
    private int attemptsRemaining;
    private LocalDateTime gracePeriodEndDate;
    private boolean canRetryNow;
    private boolean requiresPaymentMethodUpdate;
    private boolean requiresAuthentication;
    private LocalDateTime lastAttemptAt;
}
