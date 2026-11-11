package com.hyrrapp.modules.billing.reconciliation;

import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementEntity;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.renewal.RenewalStatus;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalEntity;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DiscrepancyDetectionServiceImpl implements DiscrepancyDetectionService {

    private final PaymentTransactionRepository transactionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final InvoiceRepository invoiceRepository;
    private final SubscriptionRenewalRepository renewalRepository;
    private final SubscriptionEntitlementRepository entitlementRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingAccountRepository billingAccountRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentRecoveryCaseRepository recoveryCaseRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BillingWebhookEventRepository webhookEventRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.RefundRepository refundRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository seatAllocationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.repository.BackgroundJobRepository backgroundJobRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.RevenueMetricSnapshotRepository revenueSnapshotRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.ledger.service.FinancialReconciliationService financialReconciliationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.payment.PaymentProviderRegistry providerRegistry;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.PaymentAllocationRepository paymentAllocationRepository;

    public void setFinancialReconciliationService(com.hyrrapp.modules.billing.ledger.service.FinancialReconciliationService svc) {
        this.financialReconciliationService = svc;
    }

    public void setPaymentProviderRegistry(com.hyrrapp.modules.billing.payment.PaymentProviderRegistry reg) {
        this.providerRegistry = reg;
    }

    public void setPaymentAllocationRepository(com.hyrrapp.modules.billing.repository.PaymentAllocationRepository repo) {
        this.paymentAllocationRepository = repo;
    }

    public void setRefundRepository(com.hyrrapp.modules.billing.repository.RefundRepository repo) {
        this.refundRepository = repo;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReconciliationDiscrepancyEntity> detectDiscrepancies(ReconciliationScope scope, Long scopeTargetId) {
        log.info("Starting discrepancy detection scan. Scope: {}, ScopeTargetId: {}", scope, scopeTargetId);
        List<ReconciliationDiscrepancyEntity> discrepancies = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.PAYMENT) {
            discrepancies.addAll(detectPaymentDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.SUBSCRIPTION || scope == ReconciliationScope.LIFECYCLE) {
            discrepancies.addAll(detectSubscriptionAndLifecycleDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.RENEWAL) {
            discrepancies.addAll(detectRenewalDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.SUBSCRIPTION) {
            discrepancies.addAll(detectEntitlementDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.LIFECYCLE) {
            discrepancies.addAll(detectRecoveryDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.WEBHOOK) {
            discrepancies.addAll(detectWebhookDiscrepancies(now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.INVOICE) {
            discrepancies.addAll(detectInvoiceDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.USAGE) {
            discrepancies.addAll(detectSeatAndUsageDiscrepancies(scopeTargetId, now));
        }

        if (scope == ReconciliationScope.GLOBAL) {
            discrepancies.addAll(detectBackgroundJobDiscrepancies(now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.ANALYTICS) {
            discrepancies.addAll(detectAnalyticsDiscrepancies(now));
        }

        if (scope == ReconciliationScope.GLOBAL || scope == ReconciliationScope.LEDGER) {
            if (financialReconciliationService != null) {
                discrepancies.addAll(financialReconciliationService.scanFinancialDiscrepancies(scopeTargetId));
            }
        }

        log.info("Discrepancy detection completed. Total detected: {}", discrepancies.size());
        return discrepancies;
    }

    // =========================================================================
    // 1. Payment Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectPaymentDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        List<PaymentTransactionEntity> transactions;

        if (targetId != null) {
            transactions = transactionRepository.findById(targetId).map(List::of).orElse(Collections.emptyList());
        } else {
            transactions = transactionRepository.findAll();
        }

        Map<String, List<PaymentTransactionEntity>> providerPaymentMap = new HashMap<>();

        for (PaymentTransactionEntity tx : transactions) {
            // Rule 1: Verified Payment with Stale Subscription State
            if (tx.getStatus() == TransactionStatus.SUCCEEDED && "VERIFIED".equalsIgnoreCase(tx.getVerificationOutcome())) {
                if (tx.getSubscriptionId() != null) {
                    Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(tx.getSubscriptionId());
                    if (subOpt.isPresent()) {
                        SubscriptionEntity sub = subOpt.get();
                        if (sub.getStatus() == SubscriptionStatus.INCOMPLETE) {
                            result.add(buildDiscrepancy(
                                    DiscrepancyCategory.PAYMENT_PROVIDER,
                                    DiscrepancySeverity.HIGH,
                                    "SUBSCRIPTION",
                                    sub.getId(),
                                    tx.getBillingAccountId(),
                                    "RULE_PAYMENT_VERIFIED_SUBSCRIPTION_STALE",
                                    "Payment transaction " + tx.getTransactionNo() + " succeeded and verified, but subscription " + sub.getId() + " remains in INCOMPLETE status.",
                                    "{\"transactionId\":" + tx.getId() + ",\"transactionNo\":\"" + tx.getTransactionNo() + "\",\"subscriptionStatus\":\"" + sub.getStatus() + "\"}",
                                    "Activate subscription and provision entitlements.",
                                    true,
                                    tx.getCurrency(),
                                    tx.getAmount()
                            ));
                        }
                    }
                }

                // Rule 2: Verified Payment Missing Invoice
                Optional<InvoiceEntity> invoiceOpt = invoiceRepository.findByTransactionId(tx.getId());
                if (invoiceOpt.isEmpty()) {
                    result.add(buildDiscrepancy(
                                    DiscrepancyCategory.INVOICE_BILLING,
                                    DiscrepancySeverity.MEDIUM,
                                    "PAYMENT_TRANSACTION",
                                    tx.getId(),
                                    tx.getBillingAccountId(),
                                    "RULE_MISSING_INVOICE_FOR_VERIFIED_PAYMENT",
                                    "Payment transaction " + tx.getTransactionNo() + " is verified and successful, but has no corresponding invoice.",
                                    "{\"transactionId\":" + tx.getId() + ",\"amount\":" + tx.getAmount() + ",\"currency\":\"" + tx.getCurrency() + "\"}",
                                    "Generate invoice record for verified transaction snapshot.",
                                    true,
                                    tx.getCurrency(),
                                    tx.getAmount()
                    ));
                }
            }

            // Rule 3: Payment Stuck in Processing (> 30 mins)
            if ((tx.getStatus() == TransactionStatus.PENDING || tx.getStatus() == TransactionStatus.PROCESSING) &&
                    tx.getCreatedAt() != null && tx.getCreatedAt().isBefore(now.minusMinutes(30))) {
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.PAYMENT_PROVIDER,
                        DiscrepancySeverity.HIGH,
                        "PAYMENT_TRANSACTION",
                        tx.getId(),
                        tx.getBillingAccountId(),
                        "RULE_STUCK_PROCESSING_PAYMENT",
                        "Payment transaction " + tx.getTransactionNo() + " has been in " + tx.getStatus() + " for over 30 minutes without resolution.",
                        "{\"transactionNo\":\"" + tx.getTransactionNo() + "\",\"providerOrderId\":\"" + tx.getProviderOrderId() + "\",\"createdAt\":\"" + tx.getCreatedAt() + "\"}",
                        "Inquire provider gateway for authoritative payment status or mark unresolved.",
                        false,
                        tx.getCurrency(),
                        tx.getAmount()
                ));
            }

            // Rule 4: Unverified Success Payment
            if (tx.getStatus() == TransactionStatus.SUCCEEDED && (tx.getVerificationOutcome() == null || !"VERIFIED".equalsIgnoreCase(tx.getVerificationOutcome()))) {
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.PAYMENT_PROVIDER,
                        DiscrepancySeverity.CRITICAL,
                        "PAYMENT_TRANSACTION",
                        tx.getId(),
                        tx.getBillingAccountId(),
                        "RULE_UNVERIFIED_SUCCESS_PAYMENT",
                        "Payment transaction " + tx.getTransactionNo() + " marked SUCCEEDED without cryptographic or authoritative verification evidence.",
                        "{\"transactionNo\":\"" + tx.getTransactionNo() + "\",\"verificationOutcome\":\"" + tx.getVerificationOutcome() + "\"}",
                        "Flag for security audit and manual review. Do not auto-repair.",
                        false,
                        tx.getCurrency(),
                        tx.getAmount()
                ));
            }

            // Rule 4a: Payment Gateway Captured Amount Mismatch
            if (tx.getRawResponseJson() != null && tx.getRawResponseJson().contains("gatewayAmount") && tx.getAmount() != null) {
                try {
                    java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\"gatewayAmount\"\\s*:\\s*([0-9.]+)").matcher(tx.getRawResponseJson());
                    if (matcher.find()) {
                        BigDecimal gatewayAmount = new BigDecimal(matcher.group(1));
                        if (tx.getAmount().compareTo(gatewayAmount) != 0) {
                            BigDecimal delta = tx.getAmount().subtract(gatewayAmount).abs();
                            result.add(buildDiscrepancy(
                                    DiscrepancyCategory.PAYMENT_PROVIDER,
                                    DiscrepancySeverity.CRITICAL,
                                    "PAYMENT_TRANSACTION",
                                    tx.getId(),
                                    tx.getBillingAccountId(),
                                    "RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH",
                                    "Payment transaction " + tx.getTransactionNo() + " recorded amount (" + tx.getAmount() + ") does not match gateway captured amount (" + gatewayAmount + ").",
                                    tx.getRawResponseJson(),
                                    "Investigate gateway settlement reports and adjust transaction records.",
                                    false,
                                    tx.getCurrency(),
                                    delta
                            ));
                        }
                    }
                } catch (Exception ignored) {}
            }

            // Rule 4b: Payment Currency Mismatch with Billing Account
            if (billingAccountRepository != null && tx.getBillingAccountId() != null) {
                billingAccountRepository.findById(tx.getBillingAccountId()).ifPresent(acc -> {
                    if (acc.getCurrency() != null && tx.getCurrency() != null &&
                            !acc.getCurrency().equalsIgnoreCase(tx.getCurrency())) {
                        result.add(buildDiscrepancy(
                                DiscrepancyCategory.PAYMENT_PROVIDER,
                                DiscrepancySeverity.HIGH,
                                "PAYMENT_TRANSACTION",
                                tx.getId(),
                                tx.getBillingAccountId(),
                                "RULE_PAYMENT_CURRENCY_MISMATCH",
                                "Transaction " + tx.getTransactionNo() + " currency (" + tx.getCurrency() + ") does not match billing account currency (" + acc.getCurrency() + ").",
                                "{\"txCurrency\":\"" + tx.getCurrency() + "\",\"accountCurrency\":\"" + acc.getCurrency() + "\"}",
                                "Verify payment conversion rate and align account currency.",
                                false,
                                tx.getCurrency(),
                                tx.getAmount()
                        ));
                    }
                });
            }

            // Group for Duplicate Provider Payment Check
            if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank() && tx.getStatus() == TransactionStatus.SUCCEEDED) {
                providerPaymentMap.computeIfAbsent(tx.getProviderPaymentId(), k -> new ArrayList<>()).add(tx);
            }
        }

        // Rule 4c: Duplicate Provider Payment Record Check
        for (Map.Entry<String, List<PaymentTransactionEntity>> entry : providerPaymentMap.entrySet()) {
            if (entry.getValue().size() > 1) {
                PaymentTransactionEntity first = entry.getValue().get(0);
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.PAYMENT_PROVIDER,
                        DiscrepancySeverity.CRITICAL,
                        "PAYMENT_TRANSACTION",
                        first.getId(),
                        first.getBillingAccountId(),
                        "RULE_DUPLICATE_PROVIDER_PAYMENT_RECORD",
                        "Multiple internal transactions share external provider payment ID: " + entry.getKey(),
                        "{\"providerPaymentId\":\"" + entry.getKey() + "\",\"count\":" + entry.getValue().size() + "}",
                        "Perform security audit and deduplicate payment records without duplicate refunds.",
                        false,
                        first.getCurrency(),
                        first.getAmount()
                ));
            }
        }

        // Rule 4d: Razorpay Provider Active Status & Amount Comparison
        for (PaymentTransactionEntity tx : transactions) {
            if (providerRegistry != null && tx.getProvider() != com.hyrrapp.modules.billing.entity.PaymentProviderType.MANUAL && tx.getProviderOrderId() != null && !tx.getProviderOrderId().isBlank()) {
                if (tx.getProvider() == com.hyrrapp.modules.billing.entity.PaymentProviderType.RAZORPAY) {
                    String oid = tx.getProviderOrderId().trim();
                    if (!oid.startsWith("order_") || oid.startsWith("order_sim_") || oid.startsWith("order_mock") ||
                            oid.startsWith("order_dummy") || oid.startsWith("zero_order_") ||
                            !oid.matches("order_[A-Za-z0-9]{14}") || oid.matches("order_[0-9a-f]{14}")) {
                        continue;
                    }
                    if (tx.getProviderPaymentId() != null && !tx.getProviderPaymentId().isBlank()) {
                        String pid = tx.getProviderPaymentId().trim();
                        if (!pid.startsWith("pay_") || pid.startsWith("pay_sim_") || pid.startsWith("pay_mock") ||
                                pid.startsWith("pay_dummy") || !pid.matches("pay_[A-Za-z0-9]{14}") ||
                                pid.matches("pay_[0-9a-f]{14}")) {
                            continue;
                        }
                    }
                }
                try {
                    com.hyrrapp.modules.billing.payment.PaymentProviderAdapter adapter = providerRegistry.getAdapter(tx.getProvider());
                    if (adapter != null) {
                        com.hyrrapp.modules.billing.payment.PaymentStatusResult providerStatus = adapter.getPaymentStatus(tx.getProviderOrderId(), tx.getProviderPaymentId());
                        if (providerStatus != null) {
                            if (tx.getStatus() == TransactionStatus.SUCCEEDED && providerStatus.getStatus() == com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus.FAILED) {
                                result.add(buildDiscrepancy(
                                        DiscrepancyCategory.PAYMENT_PROVIDER,
                                        DiscrepancySeverity.CRITICAL,
                                        "PAYMENT_TRANSACTION",
                                        tx.getId(),
                                        tx.getBillingAccountId(),
                                        "RULE_PAYMENT_STATUS_MISMATCH_FAILED_ON_GATEWAY",
                                        "Transaction " + tx.getTransactionNo() + " is SUCCEEDED internally but FAILED on Razorpay.",
                                        "{\"internalStatus\":\"" + tx.getStatus() + "\",\"providerStatus\":\"" + providerStatus.getStatus() + "\"}",
                                        "Conduct immediate financial review. Verify gateway webhooks and dispute status.",
                                        false,
                                        tx.getCurrency(),
                                        tx.getAmount()
                                ));
                            } else if (tx.getStatus() == TransactionStatus.FAILED && providerStatus.getStatus() == com.hyrrapp.modules.billing.payment.PaymentNormalizedStatus.SUCCEEDED) {
                                result.add(buildDiscrepancy(
                                        DiscrepancyCategory.PAYMENT_PROVIDER,
                                        DiscrepancySeverity.CRITICAL,
                                        "PAYMENT_TRANSACTION",
                                        tx.getId(),
                                        tx.getBillingAccountId(),
                                        "RULE_PAYMENT_STATUS_MISMATCH_SUCCEEDED_ON_GATEWAY",
                                        "Transaction " + tx.getTransactionNo() + " is FAILED internally but CAPTURED/SUCCEEDED on Razorpay.",
                                        "{\"internalStatus\":\"" + tx.getStatus() + "\",\"providerStatus\":\"" + providerStatus.getStatus() + "\"}",
                                        "Verify payment settlement and activate subscription if authorized.",
                                        false,
                                        tx.getCurrency(),
                                        tx.getAmount()
                                ));
                            }

                            if (tx.getAmount() != null && providerStatus.getAmount() != null && tx.getAmount().compareTo(providerStatus.getAmount()) != 0) {
                                result.add(buildDiscrepancy(
                                        DiscrepancyCategory.PAYMENT_PROVIDER,
                                        DiscrepancySeverity.CRITICAL,
                                        "PAYMENT_TRANSACTION",
                                        tx.getId(),
                                        tx.getBillingAccountId(),
                                        "RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH",
                                        "Transaction " + tx.getTransactionNo() + " amount (" + tx.getAmount() + ") does not match provider captured amount (" + providerStatus.getAmount() + ").",
                                        "{\"internalAmount\":" + tx.getAmount() + ",\"providerAmount\":" + providerStatus.getAmount() + "}",
                                        "Investigate pricing discrepancies or fee deductions.",
                                        false,
                                        tx.getCurrency(),
                                        tx.getAmount().subtract(providerStatus.getAmount()).abs()
                                ));
                            }
                        }
                    }
                } catch (com.hyrrapp.modules.billing.payment.PaymentProviderException ppe) {
                    if (ppe.getCategory() == com.hyrrapp.modules.billing.payment.PaymentErrorCategory.PROVIDER_UNAVAILABLE ||
                        ppe.getCategory() == com.hyrrapp.modules.billing.payment.PaymentErrorCategory.TIMEOUT ||
                        ppe.getCategory() == com.hyrrapp.modules.billing.payment.PaymentErrorCategory.RATE_LIMIT_EXCEEDED) {
                        log.warn("Payment provider temporarily unavailable during reconciliation check for tx {}: {}", tx.getTransactionNo(), ppe.getMessage());
                    } else if (ppe.getCategory() == com.hyrrapp.modules.billing.payment.PaymentErrorCategory.INVALID_REQUEST) {
                        result.add(buildDiscrepancy(
                                DiscrepancyCategory.PAYMENT_PROVIDER,
                                DiscrepancySeverity.HIGH,
                                "PAYMENT_TRANSACTION",
                                tx.getId(),
                                tx.getBillingAccountId(),
                                "RULE_PROVIDER_ORDER_NOT_FOUND",
                                "Provider order " + tx.getProviderOrderId() + " not found or invalid on gateway: " + ppe.getMessage(),
                                "{\"providerOrderId\":\"" + tx.getProviderOrderId() + "\"}",
                                "Investigate synthetic order ID or gateway environment mismatch.",
                                false,
                                tx.getCurrency(),
                                tx.getAmount()
                        ));
                    }
                } catch (Exception ex) {
                    log.warn("Error checking provider status for transaction {}: {}", tx.getTransactionNo(), ex.getMessage());
                }
            }
        }

        // Rule 5: Refund Operations Requiring Reconciliation or Over-Refunded
        if (refundRepository != null) {
            List<com.hyrrapp.modules.billing.entity.RefundEntity> refunds = refundRepository.findAll();
            Map<Long, BigDecimal> txRefundTotal = new HashMap<>();

            for (com.hyrrapp.modules.billing.entity.RefundEntity ref : refunds) {
                if (targetId != null && !targetId.equals(ref.getTransactionId())) continue;

                if (ref.getStatus() == com.hyrrapp.modules.billing.entity.RefundStatus.REQUIRES_RECONCILIATION) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.FINANCIAL_LEDGER,
                            DiscrepancySeverity.HIGH,
                            "REFUND",
                            ref.getId(),
                            ref.getBillingAccountId(),
                            "RULE_REFUND_REQUIRES_RECONCILIATION",
                            "Refund " + ref.getRefundNo() + " requires reconciliation due to provider outcome uncertainty: " + ref.getReconciliationNotes(),
                            "{\"refundNo\":\"" + ref.getRefundNo() + "\",\"transactionId\":" + ref.getTransactionId() + ",\"amount\":" + ref.getAmount() + "}",
                            "Perform provider refund inquiry or authoritative ledger recovery.",
                            true,
                            ref.getCurrency(),
                            ref.getAmount()
                    ));
                }

                if (ref.getTransactionId() != null && ref.getAmount() != null) {
                    txRefundTotal.merge(ref.getTransactionId(), ref.getAmount(), BigDecimal::add);
                }
            }

            // Rule 5b: Refund Exceeds Payment
            for (Map.Entry<Long, BigDecimal> entry : txRefundTotal.entrySet()) {
                transactionRepository.findById(entry.getKey()).ifPresent(tx -> {
                    if (tx.getAmount() != null && entry.getValue().compareTo(tx.getAmount()) > 0) {
                        result.add(buildDiscrepancy(
                                DiscrepancyCategory.FINANCIAL_LEDGER,
                                DiscrepancySeverity.CRITICAL,
                                "PAYMENT_TRANSACTION",
                                tx.getId(),
                                tx.getBillingAccountId(),
                                "RULE_REFUND_EXCEEDS_PAYMENT",
                                "Total refunded amount (" + entry.getValue() + ") exceeds original transaction amount (" + tx.getAmount() + ").",
                                "{\"transactionId\":" + tx.getId() + ",\"transactionAmount\":" + tx.getAmount() + ",\"refundedTotal\":" + entry.getValue() + "}",
                                "Flag for immediate financial audit and freeze further refund attempts.",
                                false,
                                tx.getCurrency(),
                                entry.getValue().subtract(tx.getAmount())
                        ));
                    }
                });
            }
        }

        return result;
    }

    // =========================================================================
    // 2. Subscription & Lifecycle Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectSubscriptionAndLifecycleDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        List<SubscriptionEntity> subscriptions;

        if (targetId != null) {
            subscriptions = subscriptionRepository.findById(targetId).map(List::of).orElse(Collections.emptyList());
        } else {
            subscriptions = subscriptionRepository.findAll();
        }

        for (SubscriptionEntity sub : subscriptions) {
            // Rule: Active Paid Subscription Without Verified Payment
            if (sub.getStatus() == SubscriptionStatus.ACTIVE && sub.getCurrentPrice() != null && sub.getCurrentPrice().compareTo(BigDecimal.ZERO) > 0) {
                List<PaymentTransactionEntity> subTxs = transactionRepository.findBySubscriptionId(sub.getId());
                boolean hasVerifiedPayment = subTxs != null && subTxs.stream()
                        .anyMatch(tx -> tx.getStatus() == TransactionStatus.SUCCEEDED && "VERIFIED".equalsIgnoreCase(tx.getVerificationOutcome()));
                if (!hasVerifiedPayment) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE,
                            DiscrepancySeverity.HIGH,
                            "SUBSCRIPTION",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_ACTIVE_SUB_WITHOUT_VERIFIED_PAYMENT",
                            "Subscription " + sub.getId() + " is ACTIVE with price " + sub.getCurrentPrice() + " " + sub.getCurrency() + " but has no verified payment transactions.",
                            "{\"subscriptionId\":" + sub.getId() + ",\"price\":" + sub.getCurrentPrice() + ",\"status\":\"ACTIVE\"}",
                            "Transition to IN_GRACE_PERIOD or initiate payment recovery.",
                            true,
                            sub.getCurrency(),
                            sub.getCurrentPrice()
                    ));
                }
            }

            // Rule 6: Scheduled Cancellation Overdue
            if (sub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
                LocalDateTime effectiveDate = sub.getCancellationEffectiveDate() != null
                        ? sub.getCancellationEffectiveDate()
                        : sub.getCurrentPeriodEnd();
                if (effectiveDate != null && effectiveDate.isBefore(now.minusMinutes(5))) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE,
                            DiscrepancySeverity.HIGH,
                            "SUBSCRIPTION",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_CANCEL_SCHEDULED_OVERDUE",
                            "Subscription " + sub.getId() + " is in CANCEL_SCHEDULED with effective date " + effectiveDate + " that is past due.",
                            "{\"subscriptionId\":" + sub.getId() + ",\"cancellationEffectiveDate\":\"" + effectiveDate + "\"}",
                            "Finalize cancellation and deprovision entitlements.",
                            true,
                            sub.getCurrency(),
                            null
                    ));
                }
            }

            // Rule 7: Grace Period Expiration Overdue
            if (sub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD || sub.getStatus() == SubscriptionStatus.PAST_DUE) {
                if (sub.getGracePeriodEndDate() != null && sub.getGracePeriodEndDate().isBefore(now.minusMinutes(5))) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE,
                            DiscrepancySeverity.HIGH,
                            "SUBSCRIPTION",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_GRACE_PERIOD_OVERDUE",
                            "Subscription " + sub.getId() + " grace period expired on " + sub.getGracePeriodEndDate() + " without payment recovery.",
                            "{\"subscriptionId\":" + sub.getId() + ",\"gracePeriodEndDate\":\"" + sub.getGracePeriodEndDate() + "\"}",
                            "Expire subscription and deprovision entitlements.",
                            true,
                            sub.getCurrency(),
                            null
                    ));
                }
            }

            // Rule 8: Non-Renewing Active Subscription Expired Overdue
            if (sub.getStatus() == SubscriptionStatus.ACTIVE && Boolean.FALSE.equals(sub.getAutoRenew())) {
                LocalDateTime periodEnd = sub.getEffectiveCurrentPeriodEnd();
                if (periodEnd != null && periodEnd.isBefore(now.minusMinutes(5))) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.SUBSCRIPTION_LIFECYCLE,
                            DiscrepancySeverity.MEDIUM,
                            "SUBSCRIPTION",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_NON_RENEWING_EXPIRED_OVERDUE",
                            "Subscription " + sub.getId() + " has auto-renew disabled and period ended on " + periodEnd + " without transition.",
                            "{\"subscriptionId\":" + sub.getId() + ",\"currentPeriodEnd\":\"" + periodEnd + "\"}",
                            "Transition subscription to EXPIRED.",
                            true,
                            sub.getCurrency(),
                            null
                    ));
                }
            }
        }

        return result;
    }

    // =========================================================================
    // 3. Renewal Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectRenewalDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();

        // Rule 9: Abandoned Renewal Leases
        List<SubscriptionRenewalEntity> abandoned = renewalRepository.findAbandonedProcessingLeases(now.minusMinutes(15));
        for (SubscriptionRenewalEntity r : abandoned) {
            result.add(buildDiscrepancy(
                    DiscrepancyCategory.RENEWAL_OCCURRENCE,
                    DiscrepancySeverity.HIGH,
                    "RENEWAL",
                    r.getId(),
                    r.getBillingAccountId(),
                    "RULE_RENEWAL_STUCK_PROCESSING",
                    "Renewal occurrence " + r.getRenewalOccurrenceRef() + " stuck in PROCESSING with expired lease lock.",
                    "{\"renewalRef\":\"" + r.getRenewalOccurrenceRef() + "\",\"lockedUntil\":\"" + r.getLockedUntil() + "\"}",
                    "Release lock and reset status to SCHEDULED.",
                    true,
                    r.getCurrency(),
                    r.getAmount()
            ));
        }

        // Rule 9b: Duplicate Renewal Occurrences for Same Subscription
        List<SubscriptionRenewalEntity> allRenewals = renewalRepository.findAll();
        Map<Long, List<SubscriptionRenewalEntity>> subRenewalMap = new HashMap<>();
        for (SubscriptionRenewalEntity ren : allRenewals) {
            if (ren.getStatus() == RenewalStatus.SCHEDULED || ren.getStatus() == RenewalStatus.PROCESSING) {
                subRenewalMap.computeIfAbsent(ren.getSubscriptionId(), k -> new ArrayList<>()).add(ren);
            }
        }

        for (Map.Entry<Long, List<SubscriptionRenewalEntity>> entry : subRenewalMap.entrySet()) {
            if (entry.getValue().size() > 1) {
                SubscriptionRenewalEntity dupe = entry.getValue().get(1);
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.RENEWAL_OCCURRENCE,
                        DiscrepancySeverity.HIGH,
                        "RENEWAL",
                        dupe.getId(),
                        dupe.getBillingAccountId(),
                        "RULE_DUPLICATE_RENEWAL_OCCURRENCE",
                        "Subscription " + entry.getKey() + " has " + entry.getValue().size() + " concurrent active renewal occurrences scheduled.",
                        "{\"subscriptionId\":" + entry.getKey() + ",\"activeRenewalCount\":" + entry.getValue().size() + "}",
                        "Cancel duplicate renewal occurrence and keep earliest scheduled cycle.",
                        true,
                        dupe.getCurrency(),
                        dupe.getAmount()
                ));
            }
        }

        return result;
    }

    // =========================================================================
    // 4. Entitlement Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectEntitlementDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (entitlementRepository == null) {
            return result;
        }
        List<SubscriptionEntity> subscriptions;

        if (targetId != null) {
            subscriptions = subscriptionRepository.findById(targetId).map(List::of).orElse(Collections.emptyList());
        } else {
            subscriptions = subscriptionRepository.findAll();
        }

        for (SubscriptionEntity sub : subscriptions) {
            List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findBySubscriptionId(sub.getId());

            // Rule 10: Active Subscription Missing Entitlements
            if (sub.getStatus() == SubscriptionStatus.ACTIVE && entitlements.isEmpty()) {
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.ENTITLEMENT_CACHE,
                        DiscrepancySeverity.HIGH,
                        "ENTITLEMENT",
                        sub.getId(),
                        sub.getBillingAccountId(),
                        "RULE_MISSING_ENTITLEMENT_RECORDS",
                        "Subscription " + sub.getId() + " is ACTIVE but has 0 entitlement records.",
                        "{\"subscriptionId\":" + sub.getId() + ",\"planId\":" + sub.getPlanId() + "}",
                        "Provision plan entitlements for active subscription.",
                        true,
                        sub.getCurrency(),
                        null
                ));
            }

            // Rule 11: Revoked / Expired Subscription Retaining Active Entitlements
            if ((sub.getStatus() == SubscriptionStatus.CANCELED || sub.getStatus() == SubscriptionStatus.EXPIRED)) {
                boolean hasActive = entitlements.stream().anyMatch(e -> e.getStatus() == EntitlementStatus.ACTIVE);
                if (hasActive) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.ENTITLEMENT_CACHE,
                            DiscrepancySeverity.HIGH,
                            "ENTITLEMENT",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_REVOKED_ENTITLEMENTS_RETAINED",
                            "Subscription " + sub.getId() + " is in terminal state " + sub.getStatus() + " but retains ACTIVE entitlements.",
                            "{\"subscriptionId\":" + sub.getId() + ",\"status\":\"" + sub.getStatus() + "\"}",
                            "Deprovision and revoke active entitlements.",
                            true,
                            sub.getCurrency(),
                            null
                    ));
                }
            }
        }

        return result;
    }

    // =========================================================================
    // 5. Recovery & Dunning Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectRecoveryDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (recoveryCaseRepository == null) return result;

        List<PaymentRecoveryCaseEntity> openCases = recoveryCaseRepository.findAll();
        for (PaymentRecoveryCaseEntity rc : openCases) {
            // Rule 12: Abandoned Recovery on Cancelled Subscription
            if (rc.getStatus() != null && !rc.getStatus().isTerminal()) {
                Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(rc.getSubscriptionId());
                if (subOpt.isPresent() && subOpt.get().getStatus() == SubscriptionStatus.CANCELED) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.RECOVERY_DUNNING,
                            DiscrepancySeverity.MEDIUM,
                            "RECOVERY_CASE",
                            rc.getId(),
                            rc.getBillingAccountId(),
                            "RULE_ABANDONED_RECOVERY_ON_CANCELLED_SUB",
                            "Recovery case " + rc.getRecoveryCaseRef() + " is active but parent subscription " + rc.getSubscriptionId() + " is CANCELED.",
                            "{\"recoveryCaseRef\":\"" + rc.getRecoveryCaseRef() + "\",\"subscriptionId\":" + rc.getSubscriptionId() + "}",
                            "Cancel active recovery case and release locks.",
                            true,
                            "INR",
                            null
                    ));
                }
            }
        }

        return result;
    }

    // =========================================================================
    // 6. Webhook Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectWebhookDiscrepancies(LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (webhookEventRepository == null) return result;

        List<BillingWebhookEventEntity> recentEvents = webhookEventRepository.findTop50ByOrderByCreatedAtDesc();

        for (BillingWebhookEventEntity w : recentEvents) {
            boolean isPendingOrRetrying = w.getStatus() == WebhookProcessingStatus.ACCEPTED ||
                    w.getStatus() == WebhookProcessingStatus.PROCESSING ||
                    w.getStatus() == WebhookProcessingStatus.RETRY_SCHEDULED;
            if (isPendingOrRetrying && w.getCreatedAt() != null && w.getCreatedAt().isBefore(now.minusHours(1))) {
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.WEBHOOK_EVENT,
                        DiscrepancySeverity.MEDIUM,
                        "WEBHOOK_EVENT",
                        w.getId(),
                        null,
                        "RULE_UNPROCESSED_VERIFIED_WEBHOOK",
                        "Webhook event " + w.getEventId() + " has remained " + w.getStatus() + " for > 1 hour.",
                        "{\"eventId\":\"" + w.getEventId() + "\",\"eventType\":\"" + w.getEventType() + "\"}",
                        "Inspect payload and replay processing pipeline.",
                        true,
                        "INR",
                        null
                ));
            }
        }

        return result;
    }

    // =========================================================================
    // 7. Invoice Snapshot Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectInvoiceDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        List<InvoiceEntity> invoices;

        if (targetId != null) {
            invoices = invoiceRepository.findById(targetId).map(List::of).orElse(Collections.emptyList());
        } else {
            invoices = invoiceRepository.findAll();
        }

        for (InvoiceEntity inv : invoices) {
            BigDecimal total = inv.getTotalAmount() != null ? inv.getTotalAmount() : BigDecimal.ZERO;
            BigDecimal subtotal = inv.getSubtotal() != null ? inv.getSubtotal() : BigDecimal.ZERO;
            BigDecimal tax = inv.getTaxAmount() != null ? inv.getTaxAmount() : BigDecimal.ZERO;
            BigDecimal discount = inv.getDiscountAmount() != null ? inv.getDiscountAmount() : BigDecimal.ZERO;
            BigDecimal credits = inv.getCreditsApplied() != null ? inv.getCreditsApplied() : BigDecimal.ZERO;

            BigDecimal expectedTotal = subtotal.subtract(discount).add(tax).subtract(credits);

            if (paymentAllocationRepository != null) {
                BigDecimal allocated = paymentAllocationRepository.sumAllocatedAmountByInvoiceId(inv.getId());
                if (inv.getStatus() == InvoiceStatus.PAID && allocated.compareTo(total) < 0) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.INVOICE_BILLING,
                            DiscrepancySeverity.HIGH,
                            "INVOICE",
                            inv.getId(),
                            inv.getBillingAccountId(),
                            "RULE_INVOICE_PAYMENT_ALLOCATION_MISMATCH",
                            "Invoice " + inv.getInvoiceNumber() + " is marked PAID but allocated payment total (" + allocated + ") is less than invoice total (" + total + ").",
                            "{\"invoiceNumber\":\"" + inv.getInvoiceNumber() + "\",\"total\":" + total + ",\"allocated\":" + allocated + "}",
                            "Investigate missing payment allocation records.",
                            false,
                            inv.getCurrency() != null ? inv.getCurrency() : "INR",
                            total.subtract(allocated)
                    ));
                }

                if (inv.getAmountDue() != null) {
                    BigDecimal expectedBal = total.subtract(allocated).subtract(credits);
                    if (expectedBal.compareTo(BigDecimal.ZERO) < 0) expectedBal = BigDecimal.ZERO;
                    if (inv.getAmountDue().subtract(expectedBal).abs().compareTo(new BigDecimal("0.05")) > 0) {
                        result.add(buildDiscrepancy(
                                DiscrepancyCategory.INVOICE_BILLING,
                                DiscrepancySeverity.MEDIUM,
                                "INVOICE",
                                inv.getId(),
                                inv.getBillingAccountId(),
                                "RULE_INVOICE_OUTSTANDING_BALANCE_MISMATCH",
                                "Invoice " + inv.getInvoiceNumber() + " recorded outstanding balance (" + inv.getAmountDue() + ") does not match computed balance (" + expectedBal + ").",
                                "{\"recordedBalance\":" + inv.getAmountDue() + ",\"computedBalance\":" + expectedBal + "}",
                                "Recalculate invoice settlement balance.",
                                true,
                                inv.getCurrency() != null ? inv.getCurrency() : "INR",
                                inv.getAmountDue().subtract(expectedBal).abs()
                        ));
                    }
                }
            }

            if (total.subtract(expectedTotal).abs().compareTo(new BigDecimal("0.05")) > 0) {
                result.add(buildDiscrepancy(
                        DiscrepancyCategory.INVOICE_BILLING,
                        DiscrepancySeverity.HIGH,
                        "INVOICE",
                        inv.getId(),
                        inv.getBillingAccountId(),
                        "RULE_INVOICE_SNAPSHOT_MISMATCH",
                        "Invoice " + inv.getInvoiceNumber() + " total amount (" + total + ") does not equal calculated net total (" + expectedTotal + ").",
                        "{\"invoiceNumber\":\"" + inv.getInvoiceNumber() + "\",\"recordedTotal\":" + total + ",\"expectedTotal\":" + expectedTotal + "}",
                        "Recompute line items and verify historical invoice snapshot.",
                        true,
                        "INR",
                        total.subtract(expectedTotal).abs()
                ));
            }
        }

        return result;
    }

    // =========================================================================
    // 8. Seat & Usage Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectSeatAndUsageDiscrepancies(Long targetId, LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (seatAllocationRepository == null) return result;

        List<SubscriptionEntity> activeSubs = subscriptionRepository.findAll();
        for (SubscriptionEntity sub : activeSubs) {
            if (sub.getStatus() == SubscriptionStatus.ACTIVE && sub.getCompanyId() != null) {
                long activeSeats = seatAllocationRepository.countByCompanyIdAndStatus(sub.getCompanyId(), com.hyrrapp.modules.billing.seat.SeatAllocationStatus.ALLOCATED);
                int maxSeats = 20; // Default capacity limit
                if (activeSeats > maxSeats) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.USAGE_OVERAGE,
                            DiscrepancySeverity.HIGH,
                            "SUBSCRIPTION",
                            sub.getId(),
                            sub.getBillingAccountId(),
                            "RULE_SEAT_ALLOCATION_EXCEEDS_CAPACITY",
                            "Company " + sub.getCompanyId() + " active seat count (" + activeSeats + ") exceeds tier capacity (" + maxSeats + ").",
                            "{\"companyId\":" + sub.getCompanyId() + ",\"activeSeats\":" + activeSeats + ",\"capacity\":" + maxSeats + "}",
                            "Issue overage invoice or request seat upgrade.",
                            false,
                            sub.getCurrency(),
                            null
                    ));
                }
            }
        }

        return result;
    }

    // =========================================================================
    // 9. Background Job Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectBackgroundJobDiscrepancies(LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (backgroundJobRepository == null) return result;

        try {
            var stuckJobsPage = backgroundJobRepository.findByStatusOrderByCreatedAtDesc(
                    com.hyrrapp.modules.jobs.enums.JobStatus.RUNNING,
                    org.springframework.data.domain.PageRequest.of(0, 50)
            );
            if (stuckJobsPage != null && stuckJobsPage.hasContent()) {
                for (var job : stuckJobsPage.getContent()) {
                    if (job.getStartedAt() != null && job.getStartedAt().isBefore(now.minusHours(2))) {
                        result.add(buildDiscrepancy(
                                DiscrepancyCategory.WEBHOOK_EVENT,
                                DiscrepancySeverity.MEDIUM,
                                "BACKGROUND_JOB",
                                job.getId(),
                                null,
                                "RULE_BACKGROUND_JOB_STUCK",
                                "Background job #" + job.getId() + " has been RUNNING for > 2 hours.",
                                "{\"jobId\":" + job.getId() + ",\"startedAt\":\"" + job.getStartedAt() + "\"}",
                                "Release execution lock and mark job FAILED for retry.",
                                true,
                                "INR",
                                null
                        ));
                    }
                }
            }
        } catch (Exception ignored) {}

        return result;
    }

    // =========================================================================
    // 10. Analytics Discrepancies
    // =========================================================================
    private List<ReconciliationDiscrepancyEntity> detectAnalyticsDiscrepancies(LocalDateTime now) {
        List<ReconciliationDiscrepancyEntity> result = new ArrayList<>();
        if (revenueSnapshotRepository == null) return result;

        try {
            revenueSnapshotRepository.findAllByOrderBySnapshotDateDesc().stream().findFirst().ifPresent(snapshot -> {
                if (snapshot.getMrr() != null && snapshot.getMrr().compareTo(BigDecimal.ZERO) < 0) {
                    result.add(buildDiscrepancy(
                            DiscrepancyCategory.REVENUE_ANALYTICS,
                            DiscrepancySeverity.HIGH,
                            "ANALYTICS_SNAPSHOT",
                            snapshot.getId(),
                            null,
                            "RULE_ANALYTICS_SNAPSHOT_MRR_MISMATCH",
                            "Revenue analytics snapshot for " + snapshot.getSnapshotDate() + " contains negative MRR (" + snapshot.getMrr() + ").",
                            "{\"snapshotDate\":\"" + snapshot.getSnapshotDate() + "\",\"mrr\":" + snapshot.getMrr() + "}",
                            "Trigger idempotent snapshot recalculation and audit subscription commitments.",
                            true,
                            snapshot.getCurrency(),
                            snapshot.getMrr()
                    ));
                }
            });
        } catch (Exception ignored) {}

        return result;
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
        return buildDiscrepancy(category, severity, entityType, entityId, billingAccountId,
                detectionRule, summary, detailsJson, recommendedAction, autoRepairEligible, "INR", null);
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
            boolean autoRepairEligible,
            String currency,
            BigDecimal amountDiscrepancy) {

        String ref = "DISC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        String rawKey = detectionRule + ":" + entityType + ":" + entityId + ":" + (billingAccountId != null ? billingAccountId : "0");
        String fingerprint = generateFingerprint(rawKey);

        LocalDateTime slaTarget = switch (severity) {
            case CRITICAL -> now.plusHours(4);
            case HIGH -> now.plusHours(12);
            case MEDIUM -> now.plusHours(48);
            case LOW -> now.plusHours(120);
        };

        String priority = switch (severity) {
            case CRITICAL -> "P1_CRITICAL";
            case HIGH -> "P2_HIGH";
            case MEDIUM -> "P3_MEDIUM";
            case LOW -> "P4_LOW";
        };

        boolean requiresDualApproval = severity == DiscrepancySeverity.CRITICAL ||
                category == DiscrepancyCategory.FINANCIAL_LEDGER;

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
                .fingerprint(fingerprint)
                .occurrenceCount(1)
                .firstSeenAt(now)
                .lastSeenAt(now)
                .slaTargetAt(slaTarget)
                .slaBreached(false)
                .priority(priority)
                .remediationApprovalRequired(requiresDualApproval)
                .currency(currency != null ? currency : "INR")
                .amountDiscrepancy(amountDiscrepancy)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private String generateFingerprint(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("FP-");
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02X", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return "FP-" + Math.abs(input.hashCode());
        }
    }
}
