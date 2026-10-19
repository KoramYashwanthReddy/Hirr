package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.modules.billing.dto.ledger.FinancialLedgerMetricsDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinancialReconciliationServiceImpl implements FinancialReconciliationService {

    private final FinancialLedgerEntryRepository ledgerEntryRepository;
    private final AccountCreditBalanceRepository creditBalanceRepository;
    private final FinancialAdjustmentRepository adjustmentRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final RefundRepository refundRepository;
    private final ReconciliationDiscrepancyRepository discrepancyRepository;
    private final FinancialLedgerPostingService postingService;

    @Override
    @Transactional
    public List<ReconciliationDiscrepancyEntity> scanFinancialDiscrepancies(Long billingAccountId) {
        log.info("Initiating financial ledger reconciliation scan. Target billingAccountId: {}", billingAccountId);
        List<ReconciliationDiscrepancyEntity> detected = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        // 1. Detect Confirmed Payments missing Ledger Postings
        List<PaymentTransactionEntity> payments = (billingAccountId != null)
                ? paymentTransactionRepository.findByBillingAccountId(billingAccountId)
                : paymentTransactionRepository.findAll();

        for (PaymentTransactionEntity p : payments) {
            if (p.getStatus() == TransactionStatus.SUCCEEDED) {
                List<FinancialLedgerEntryEntity> entries = ledgerEntryRepository
                        .findBySourceTransactionTypeAndSourceTransactionId("PAYMENT", p.getTransactionNo());
                if (entries.isEmpty()) {
                    detected.add(buildDiscrepancy(
                            DiscrepancyCategory.FINANCIAL_LEDGER,
                            DiscrepancySeverity.HIGH,
                            "PAYMENT",
                            p.getId(),
                            p.getBillingAccountId(),
                            "RULE_UNPOSTED_CONFIRMED_PAYMENT",
                            "Payment " + p.getTransactionNo() + " (" + p.getAmount() + " " + p.getCurrency() + ") is SUCCEEDED but lacks a financial ledger posting.",
                            "{\"paymentRef\":\"" + p.getTransactionNo() + "\",\"amount\":" + p.getAmount() + ",\"currency\":\"" + p.getCurrency() + "\"}",
                            "Post missing PAYMENT_RECEIVED financial ledger entry from verified payment.",
                            true
                    ));
                }
            }
        }

        // 2. Detect Confirmed Refunds missing Ledger Postings
        List<RefundEntity> refunds = (billingAccountId != null)
                ? refundRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId)
                : refundRepository.findAll();

        for (RefundEntity r : refunds) {
            if (r.getStatus() == RefundStatus.SUCCEEDED) {
                List<FinancialLedgerEntryEntity> entries = ledgerEntryRepository
                        .findBySourceTransactionTypeAndSourceTransactionId("REFUND", r.getRefundNo());
                if (entries.isEmpty()) {
                    detected.add(buildDiscrepancy(
                            DiscrepancyCategory.FINANCIAL_LEDGER,
                            DiscrepancySeverity.HIGH,
                            "REFUND",
                            r.getId(),
                            r.getBillingAccountId(),
                            "RULE_UNPOSTED_CONFIRMED_REFUND",
                            "Refund " + r.getRefundNo() + " (" + r.getAmount() + " " + r.getCurrency() + ") is SUCCEEDED but lacks a financial ledger posting.",
                            "{\"refundRef\":\"" + r.getRefundNo() + "\",\"amount\":" + r.getAmount() + ",\"currency\":\"" + r.getCurrency() + "\"}",
                            "Post missing REFUND_CONFIRMED financial ledger entry from verified refund.",
                            true
                    ));
                }
            }
        }

        // 3. Detect Balance Projection Mismatch between AccountCreditBalanceEntity and actual ledger entries
        List<AccountCreditBalanceEntity> balances = (billingAccountId != null)
                ? creditBalanceRepository.findByBillingAccountId(billingAccountId)
                : creditBalanceRepository.findAll();

        for (AccountCreditBalanceEntity b : balances) {
            BigDecimal actualLedgerSum = ledgerEntryRepository.sumSignedAmount(
                    b.getBillingAccountId(), b.getCurrency(), FinancialLedgerAccountCategory.CUSTOMER_CREDIT);

            BigDecimal materializedBal = b.getAvailableBalance().setScale(2, RoundingMode.HALF_UP);
            actualLedgerSum = actualLedgerSum.setScale(2, RoundingMode.HALF_UP);

            if (materializedBal.compareTo(actualLedgerSum) != 0) {
                detected.add(buildDiscrepancy(
                        DiscrepancyCategory.FINANCIAL_LEDGER,
                        DiscrepancySeverity.CRITICAL,
                        "CREDIT_BALANCE",
                        b.getId(),
                        b.getBillingAccountId(),
                        "RULE_CREDIT_BALANCE_PROJECTION_MISMATCH",
                        "Balance projection mismatch on account " + b.getBillingAccountId() + ": Materialized=" + materializedBal + " " + b.getCurrency() + ", LedgerSum=" + actualLedgerSum + " " + b.getCurrency(),
                        "{\"materialized\":" + materializedBal + ",\"actualLedgerSum\":" + actualLedgerSum + ",\"currency\":\"" + b.getCurrency() + "\"}",
                        "Recalculate and re-project available balance from authoritative ledger history.",
                        true
                ));
            }

            // 4. Detect Negative Credit Balance
            if (materializedBal.compareTo(BigDecimal.ZERO) < 0) {
                detected.add(buildDiscrepancy(
                        DiscrepancyCategory.FINANCIAL_LEDGER,
                        DiscrepancySeverity.CRITICAL,
                        "CREDIT_BALANCE",
                        b.getId(),
                        b.getBillingAccountId(),
                        "RULE_NEGATIVE_CREDIT_BALANCE",
                        "Negative credit balance detected on account " + b.getBillingAccountId() + ": " + materializedBal + " " + b.getCurrency(),
                        "{\"balance\":" + materializedBal + ",\"currency\":\"" + b.getCurrency() + "\"}",
                        "Requires financial administrative investigation and manual adjustment.",
                        false
                ));
            }
        }

        // Save detected discrepancies
        List<ReconciliationDiscrepancyEntity> savedDiscrepancies = new ArrayList<>();
        for (ReconciliationDiscrepancyEntity disc : detected) {
            // Avoid duplicate active discrepancies for same rule and entity
            Optional<ReconciliationDiscrepancyEntity> existing = discrepancyRepository
                    .findOpenDiscrepancy(disc.getEntityType(), disc.getEntityId(), disc.getDetectionRule());
            if (existing.isEmpty() || existing.get().getStatus() == DiscrepancyStatus.RESOLVED) {
                savedDiscrepancies.add(discrepancyRepository.save(disc));
            }
        }

        log.info("Financial reconciliation scan completed. Found {} discrepancies ({} newly saved)",
                detected.size(), savedDiscrepancies.size());
        return savedDiscrepancies;
    }

    @Override
    @Transactional
    public ReconciliationRepairResultDto repairFinancialDiscrepancy(Long discrepancyId, String actor) {
        ReconciliationDiscrepancyEntity discrepancy = discrepancyRepository.findById(discrepancyId)
                .orElseThrow(() -> new IllegalArgumentException("Discrepancy not found with ID: " + discrepancyId));

        if (discrepancy.getStatus() == DiscrepancyStatus.RESOLVED) {
            return ReconciliationRepairResultDto.builder()
                    .discrepancyRef(discrepancy.getDiscrepancyRef())
                    .repaired(true)
                    .status(DiscrepancyStatus.RESOLVED)
                    .actionTaken("ALREADY_RESOLVED: Discrepancy was already marked as resolved")
                    .build();
        }

        String effectiveActor = (actor != null && !actor.isBlank()) ? actor.trim() : "RECONCILIATION_ENGINE";
        String actionTaken;
        String details;

        switch (discrepancy.getDetectionRule()) {
            case "RULE_UNPOSTED_CONFIRMED_PAYMENT":
                PaymentTransactionEntity payment = paymentTransactionRepository.findById(discrepancy.getEntityId())
                        .orElseThrow(() -> new IllegalStateException("Underlying payment not found: " + discrepancy.getEntityId()));
                FinancialLedgerEntryEntity payEntry = postingService.recordPaymentReceived(
                        payment, "REC-REPAIR-" + payment.getTransactionNo(), effectiveActor);
                actionTaken = "POSTED_MISSING_PAYMENT_ENTRY";
                details = "Created financial ledger entry " + payEntry.getEntryReference() + " for payment " + payment.getTransactionNo();
                break;

            case "RULE_UNPOSTED_CONFIRMED_REFUND":
                RefundEntity refund = refundRepository.findById(discrepancy.getEntityId())
                        .orElseThrow(() -> new IllegalStateException("Underlying refund not found: " + discrepancy.getEntityId()));
                FinancialLedgerEntryEntity refEntry = postingService.recordRefundConfirmed(
                        refund, "REC-REPAIR-" + refund.getRefundNo(), effectiveActor);
                actionTaken = "POSTED_MISSING_REFUND_ENTRY";
                details = "Created financial ledger entry " + refEntry.getEntryReference() + " for refund " + refund.getRefundNo();
                break;

            case "RULE_CREDIT_BALANCE_PROJECTION_MISMATCH":
                AccountCreditBalanceEntity balance = creditBalanceRepository.findById(discrepancy.getEntityId())
                        .orElseThrow(() -> new IllegalStateException("Underlying credit balance not found: " + discrepancy.getEntityId()));
                BigDecimal actualLedgerSum = ledgerEntryRepository.sumSignedAmount(
                        balance.getBillingAccountId(), balance.getCurrency(), FinancialLedgerAccountCategory.CUSTOMER_CREDIT);
                BigDecimal previous = balance.getAvailableBalance();
                balance.setAvailableBalance(actualLedgerSum.setScale(2, RoundingMode.HALF_UP));
                creditBalanceRepository.save(balance);
                actionTaken = "REPAIRED_BALANCE_PROJECTION";
                details = "Corrected available balance from " + previous + " to " + actualLedgerSum + " " + balance.getCurrency();
                break;

            default:
                throw new UnsupportedOperationException("Automated repair not supported for rule: " + discrepancy.getDetectionRule());
        }

        discrepancy.setStatus(DiscrepancyStatus.RESOLVED);
        discrepancy.setResolvedBy(effectiveActor);
        discrepancy.setResolvedAt(LocalDateTime.now());
        discrepancy.setResolutionNotes(details);
        discrepancyRepository.save(discrepancy);

        log.info("Repaired financial discrepancy {}: {}", discrepancy.getDiscrepancyRef(), details);

        return ReconciliationRepairResultDto.builder()
                .discrepancyRef(discrepancy.getDiscrepancyRef())
                .repaired(true)
                .status(DiscrepancyStatus.RESOLVED)
                .actionTaken(actionTaken + ": " + details)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialLedgerMetricsDto getMetrics() {
        long totalEntries = ledgerEntryRepository.count();
        List<AccountCreditBalanceEntity> allBalances = creditBalanceRepository.findAll();

        Map<String, BigDecimal> outstandingByCurr = new HashMap<>();
        Map<String, BigDecimal> grantedByCurr = new HashMap<>();
        Map<String, BigDecimal> consumedByCurr = new HashMap<>();

        for (AccountCreditBalanceEntity b : allBalances) {
            String curr = b.getCurrency();
            outstandingByCurr.merge(curr, b.getAvailableBalance(), BigDecimal::add);
            grantedByCurr.merge(curr, b.getLifetimeGranted(), BigDecimal::add);
            consumedByCurr.merge(curr, b.getLifetimeConsumed(), BigDecimal::add);
        }

        long pendingAdjustments = adjustmentRepository.findByStatus(FinancialAdjustmentStatus.PENDING_APPROVAL).size();
        long openDiscrepancies = discrepancyRepository.findByCategoryAndStatus(
                DiscrepancyCategory.FINANCIAL_LEDGER, DiscrepancyStatus.DETECTED).size();

        return FinancialLedgerMetricsDto.builder()
                .totalLedgerEntries(totalEntries)
                .totalAccountsWithCredit(allBalances.stream().filter(b -> b.getAvailableBalance().compareTo(BigDecimal.ZERO) > 0).count())
                .totalOutstandingBalancesByCurrency(outstandingByCurr)
                .lifetimeCreditsGrantedByCurrency(grantedByCurr)
                .lifetimeCreditsConsumedByCurrency(consumedByCurr)
                .pendingAdjustmentsCount(pendingAdjustments)
                .openReconciliationDiscrepancies(openDiscrepancies)
                .build();
    }

    private ReconciliationDiscrepancyEntity buildDiscrepancy(
            DiscrepancyCategory category,
            DiscrepancySeverity severity,
            String entityType,
            Long entityId,
            Long billingAccountId,
            String detectionRule,
            String summary,
            String detailsJson,
            String recommendedAction,
            boolean autoRepairEligible) {

        String ref = "DISC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        return ReconciliationDiscrepancyEntity.builder()
                .discrepancyRef(ref)
                .category(category)
                .severity(severity)
                .status(DiscrepancyStatus.DETECTED)
                .entityType(entityType)
                .entityId(entityId)
                .billingAccountId(billingAccountId)
                .detectionRule(detectionRule)
                .evidenceSummary(summary)
                .evidenceDetailsJson(detailsJson)
                .recommendedAction(recommendedAction)
                .autoRepairEligible(autoRepairEligible)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }
}
