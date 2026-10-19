package com.hyrrapp.modules.billing.dunning;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.renewal.RenewalFailureCategory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

public interface PaymentRecoveryService {

    PaymentRecoveryCaseEntity createOrUpdateRecoveryCase(
            Long subscriptionId,
            RenewalFailureCategory renewalCategory,
            String rawReason,
            BigDecimal amount,
            String currency,
            String renewalOccurrenceRef,
            Long invoiceId,
            Long txId,
            String providerPaymentId
    );

    PaymentRecoveryCaseEntity processRecoveryAttempt(
            Long recoveryCaseId,
            RecoveryAttemptType attemptType,
            String actor
    );

    PaymentRecoveryCaseEntity customerRetry(
            Long recoveryCaseId,
            Long customerId,
            String actor
    );

    PaymentRecoveryCaseEntity updatePaymentMethodAndRetry(
            Long recoveryCaseId,
            Long customerId,
            String paymentMethodToken,
            String mandateId,
            String actor
    );

    PaymentRecoveryCaseEntity adminRetry(
            Long recoveryCaseId,
            String actor
    );

    PaymentRecoveryCaseEntity adminReschedule(
            Long recoveryCaseId,
            LocalDateTime newRetryAt,
            String actor
    );

    PaymentRecoveryCaseEntity reconcileCase(
            Long recoveryCaseId,
            String action,
            String providerPaymentId,
            String notes,
            String actor
    );

    PaymentRecoveryCaseEntity closeCase(
            Long recoveryCaseId,
            String reason,
            String actor
    );

    int reclaimStalledLeases();

    int runDunningBatch(int maxBatchSize);

    DunningMetricsDto getMetrics();

    Optional<PaymentRecoveryCaseEntity> getActiveCaseForSubscription(Long subscriptionId);

    CustomerRecoverySummaryDto getCustomerSummary(Long subscriptionId, Long customerId);

    PaymentRecoveryCaseEntity getCaseById(Long recoveryCaseId);

    PageResponse<PaymentRecoveryCaseDto> getCases(
            String search,
            RecoveryStatus status,
            PaymentFailureCategory category,
            int page,
            int size
    );
}
