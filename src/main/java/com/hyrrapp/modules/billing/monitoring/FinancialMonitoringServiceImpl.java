package com.hyrrapp.modules.billing.monitoring;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialMonitoringServiceImpl implements FinancialMonitoringService {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final RefundRepository refundRepository;
    private final ReconciliationRunRepository reconciliationRunRepository;
    private final ReconciliationDiscrepancyRepository discrepancyRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private OutboxEventRepository outboxEventRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingDistributedJobCoordinator jobCoordinator;

    public void setOutboxEventRepository(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    public void setJobCoordinator(BillingDistributedJobCoordinator jobCoordinator) {
        this.jobCoordinator = jobCoordinator;
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialMonitoringDashboardDto getFinancialMonitoringDashboard() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Payment Metrics
        List<PaymentTransactionEntity> allPayments = paymentTransactionRepository.findAll();
        long totalPayments = allPayments.size();
        long successPayments = 0;
        long failedPayments = 0;
        long pendingPayments = 0;
        long verificationFailures = 0;
        Map<String, BigDecimal> paymentVolumeByCurrency = new HashMap<>();

        Map<String, Integer> providerPaymentCounts = new HashMap<>();
        long duplicateProviderPayments = 0;

        for (PaymentTransactionEntity tx : allPayments) {
            String currency = (tx.getCurrency() != null && !tx.getCurrency().isBlank()) ? tx.getCurrency().toUpperCase() : "INR";
            if (tx.getStatus() == TransactionStatus.SUCCEEDED) {
                successPayments++;
                BigDecimal amt = tx.getAmount() != null ? tx.getAmount() : BigDecimal.ZERO;
                paymentVolumeByCurrency.merge(currency, amt, BigDecimal::add);

                if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank()) {
                    int count = providerPaymentCounts.getOrDefault(tx.getProviderPaymentId(), 0) + 1;
                    providerPaymentCounts.put(tx.getProviderPaymentId(), count);
                    if (count == 2) {
                        duplicateProviderPayments++;
                    }
                }
            } else if (tx.getStatus() == TransactionStatus.FAILED) {
                failedPayments++;
            } else {
                pendingPayments++;
            }

            if ("VERIFICATION_FAILED".equalsIgnoreCase(tx.getVerificationOutcome()) ||
                    "SIGNATURE_MISMATCH".equalsIgnoreCase(tx.getVerificationOutcome())) {
                verificationFailures++;
            }
        }

        double successRate = totalPayments > 0
                ? BigDecimal.valueOf((double) successPayments / totalPayments * 100).setScale(2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;
        double failureRate = totalPayments > 0
                ? BigDecimal.valueOf((double) failedPayments / totalPayments * 100).setScale(2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;

        FinancialMonitoringDashboardDto.PaymentMetricsSummary paymentMetrics = FinancialMonitoringDashboardDto.PaymentMetricsSummary.builder()
                .totalAttempts(totalPayments)
                .successfulPayments(successPayments)
                .failedPayments(failedPayments)
                .pendingPayments(pendingPayments)
                .successRatePercentage(successRate)
                .failureRatePercentage(failureRate)
                .volumeByCurrency(paymentVolumeByCurrency)
                .duplicatePaymentDetections(duplicateProviderPayments)
                .verificationFailures(verificationFailures)
                .build();

        // 2. Subscription Metrics
        List<SubscriptionEntity> allSubs = subscriptionRepository.findAll();
        long activeSubs = 0;
        long pendingSubs = 0;
        long expiredSubs = 0;
        long cancelledSubs = 0;
        long gracePeriodSubs = 0;

        for (SubscriptionEntity sub : allSubs) {
            if (sub.getStatus() == SubscriptionStatus.ACTIVE) {
                activeSubs++;
            } else if (sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD) {
                gracePeriodSubs++;
            } else if (sub.getStatus() == SubscriptionStatus.EXPIRED) {
                expiredSubs++;
            } else if (sub.getStatus() == SubscriptionStatus.CANCELED || sub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
                cancelledSubs++;
            } else {
                pendingSubs++;
            }
        }

        FinancialMonitoringDashboardDto.SubscriptionMetricsSummary subscriptionMetrics = FinancialMonitoringDashboardDto.SubscriptionMetricsSummary.builder()
                .activeSubscriptions(activeSubs)
                .pendingSubscriptions(pendingSubs)
                .expiredSubscriptions(expiredSubs)
                .cancelledSubscriptions(cancelledSubs)
                .inGracePeriodSubscriptions(gracePeriodSubs)
                .totalRenewals(0)
                .failedRenewals(0)
                .planChanges(0)
                .build();

        // 3. Refund Metrics
        List<RefundEntity> allRefunds = refundRepository.findAll();
        long totalRefunds = allRefunds.size();
        long completedRefunds = 0;
        long failedRefunds = 0;
        long pendingRefunds = 0;
        long partialRefunds = 0;
        long refundDiscrepancies = 0;
        Map<String, BigDecimal> refundVolumeByCurrency = new HashMap<>();

        for (RefundEntity ref : allRefunds) {
            String currency = (ref.getCurrency() != null && !ref.getCurrency().isBlank()) ? ref.getCurrency().toUpperCase() : "INR";
            if (ref.getStatus() == RefundStatus.SUCCEEDED) {
                completedRefunds++;
                BigDecimal amt = ref.getAmount() != null ? ref.getAmount() : BigDecimal.ZERO;
                refundVolumeByCurrency.merge(currency, amt, BigDecimal::add);
            } else if (ref.getStatus() == RefundStatus.FAILED || ref.getStatus() == RefundStatus.REJECTED) {
                failedRefunds++;
            } else if (ref.getStatus() == RefundStatus.REQUIRES_RECONCILIATION) {
                refundDiscrepancies++;
            } else {
                pendingRefunds++;
            }

            if (ref.getRequestedAmount() != null && ref.getAmount() != null && ref.getAmount().compareTo(ref.getRequestedAmount()) < 0) {
                partialRefunds++;
            }
        }

        FinancialMonitoringDashboardDto.RefundMetricsSummary refundMetrics = FinancialMonitoringDashboardDto.RefundMetricsSummary.builder()
                .totalRequests(totalRefunds)
                .completedRefunds(completedRefunds)
                .failedRefunds(failedRefunds)
                .pendingRefunds(pendingRefunds)
                .volumeByCurrency(refundVolumeByCurrency)
                .partialRefunds(partialRefunds)
                .reconciliationDiscrepancies(refundDiscrepancies)
                .build();

        // 4. Invoice Metrics
        List<InvoiceEntity> allInvoices = invoiceRepository.findAll();
        long totalInvoices = allInvoices.size();
        long paidInvoices = 0;
        long outstandingInvoices = 0;
        long overdueInvoices = 0;
        Map<String, BigDecimal> invoiceTotalsByCurrency = new HashMap<>();

        for (InvoiceEntity inv : allInvoices) {
            String currency = (inv.getCurrency() != null && !inv.getCurrency().isBlank()) ? inv.getCurrency().toUpperCase() : "INR";
            BigDecimal total = inv.getTotalAmount() != null ? inv.getTotalAmount() : BigDecimal.ZERO;
            invoiceTotalsByCurrency.merge(currency, total, BigDecimal::add);

            if (inv.getStatus() == InvoiceStatus.PAID) {
                paidInvoices++;
            } else if (inv.getStatus() == InvoiceStatus.VOID || inv.getStatus() == InvoiceStatus.CANCELLED) {
                // non-outstanding
            } else {
                outstandingInvoices++;
                if (inv.getDueDate() != null && inv.getDueDate().isBefore(now)) {
                    overdueInvoices++;
                }
            }
        }

        // 5. Reconciliation Metrics
        List<ReconciliationRunEntity> runs = reconciliationRunRepository.findAll();
        long totalRuns = runs.size();
        long successfulRuns = 0;
        long failedRuns = 0;
        long recordsExamined = 0;
        long totalDiscrepanciesRecorded = 0;
        long totalDurationMs = 0;
        long completedRunsWithDuration = 0;

        for (ReconciliationRunEntity run : runs) {
            recordsExamined += run.getItemsScanned();
            totalDiscrepanciesRecorded += run.getDiscrepanciesDetected();
            if (run.getStatus() == ReconciliationRunStatus.COMPLETED) {
                successfulRuns++;
                if (run.getStartTime() != null && run.getEndTime() != null) {
                    totalDurationMs += Duration.between(run.getStartTime(), run.getEndTime()).toMillis();
                    completedRunsWithDuration++;
                }
            } else if (run.getStatus() == ReconciliationRunStatus.FAILED) {
                failedRuns++;
            }
        }

        long avgDuration = completedRunsWithDuration > 0 ? (totalDurationMs / completedRunsWithDuration) : 0;

        List<ReconciliationDiscrepancyEntity> openDiscList = discrepancyRepository.findAll().stream()
                .filter(d -> d.getStatus() == DiscrepancyStatus.DETECTED ||
                             d.getStatus() == DiscrepancyStatus.OPEN ||
                             d.getStatus() == DiscrepancyStatus.INVESTIGATING ||
                             d.getStatus() == DiscrepancyStatus.MANUAL_REVIEW_REQUIRED ||
                             d.getStatus() == DiscrepancyStatus.AWAITING_APPROVAL)
                .toList();

        Map<String, Long> discBySeverity = new HashMap<>();
        Map<String, Long> discByCategory = new HashMap<>();
        Long oldestAgeHours = null;

        for (ReconciliationDiscrepancyEntity d : openDiscList) {
            discBySeverity.merge(d.getSeverity().name(), 1L, Long::sum);
            discByCategory.merge(d.getCategory().name(), 1L, Long::sum);

            LocalDateTime created = d.getCreatedAt();
            if (created != null) {
                long hours = Duration.between(created, now).toHours();
                if (oldestAgeHours == null || hours > oldestAgeHours) {
                    oldestAgeHours = hours;
                }
            }
        }

        long openDiscrepanciesCount = openDiscList.size();
        long matchingRecords = Math.max(0, recordsExamined - totalDiscrepanciesRecorded);

        FinancialMonitoringDashboardDto.ReconciliationMetricsSummary reconciliationMetrics = FinancialMonitoringDashboardDto.ReconciliationMetricsSummary.builder()
                .totalRuns(totalRuns)
                .successfulRuns(successfulRuns)
                .failedRuns(failedRuns)
                .recordsExamined(recordsExamined)
                .matchingRecords(matchingRecords)
                .openDiscrepancies(openDiscrepanciesCount)
                .discrepanciesBySeverity(discBySeverity)
                .discrepanciesByCategory(discByCategory)
                .averageDurationMs(avgDuration)
                .oldestUnresolvedDiscrepancyAgeHours(oldestAgeHours)
                .build();

        String ledgerStatus = openDiscrepanciesCount == 0 ? "HEALTHY" : "DISCREPANCIES_DETECTED";

        FinancialMonitoringDashboardDto.InvoiceMetricsSummary invoiceMetrics = FinancialMonitoringDashboardDto.InvoiceMetricsSummary.builder()
                .totalInvoices(totalInvoices)
                .paidInvoices(paidInvoices)
                .outstandingInvoices(outstandingInvoices)
                .overdueInvoices(overdueInvoices)
                .totalsByCurrency(invoiceTotalsByCurrency)
                .refundTotalsByCurrency(refundVolumeByCurrency)
                .ledgerConsistencyStatus(ledgerStatus)
                .build();

        // 6. Background Processing Metrics
        long pendingOutbox = 0;
        long failedOutbox = 0;
        long deadLetterOutbox = 0;
        Long oldestPendingAgeSeconds = null;

        if (outboxEventRepository != null) {
            pendingOutbox = outboxEventRepository.countByStatus(OutboxStatus.PENDING);
            failedOutbox = outboxEventRepository.countByStatus(OutboxStatus.FAILED);
            deadLetterOutbox = outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER);

            org.springframework.data.domain.Page<OutboxEvent> oldestPending = outboxEventRepository
                    .findByStatusOrderByCreatedAtDesc(OutboxStatus.PENDING, org.springframework.data.domain.PageRequest.of(0, 1));
            if (oldestPending != null && !oldestPending.isEmpty() && oldestPending.getContent().get(0).getCreatedAt() != null) {
                oldestPendingAgeSeconds = Duration.between(oldestPending.getContent().get(0).getCreatedAt(), now).toSeconds();
            }
        }

        Map<String, Map<String, Object>> jobsTelemetry = Collections.emptyMap();
        if (jobCoordinator != null) {
            jobsTelemetry = jobCoordinator.getJobExecutionStats();
        }

        FinancialMonitoringDashboardDto.BackgroundProcessingMetricsSummary bgMetrics = FinancialMonitoringDashboardDto.BackgroundProcessingMetricsSummary.builder()
                .pendingOutboxEvents(pendingOutbox)
                .failedOutboxEvents(failedOutbox)
                .deadLetterOutboxEvents(deadLetterOutbox)
                .oldestPendingEventAgeSeconds(oldestPendingAgeSeconds)
                .relayFailures(failedOutbox)
                .scheduledJobsTelemetry(jobsTelemetry)
                .build();

        return FinancialMonitoringDashboardDto.builder()
                .generatedAt(now)
                .paymentMetrics(paymentMetrics)
                .subscriptionMetrics(subscriptionMetrics)
                .refundMetrics(refundMetrics)
                .invoiceMetrics(invoiceMetrics)
                .reconciliationMetrics(reconciliationMetrics)
                .backgroundProcessingMetrics(bgMetrics)
                .build();
    }
}
