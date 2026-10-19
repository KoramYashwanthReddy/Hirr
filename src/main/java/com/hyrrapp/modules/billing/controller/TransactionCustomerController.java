package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.BillingOverviewResponseDto;
import com.hyrrapp.modules.billing.dto.CustomerTransactionResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResponseDto;
import com.hyrrapp.modules.billing.dto.ledger.CreditBalanceResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService;
import com.hyrrapp.modules.billing.ledger.service.CreditBalanceService;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Module 48: Customer Transaction & Billing Center Controller.
 * Provides authorized, customer-facing endpoints for payment transaction history,
 * transaction detail inspection, and server-authoritative billing overview.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/customer")
@RequiredArgsConstructor
public class TransactionCustomerController {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @Autowired(required = false)
    private InvoiceOrchestrationService invoiceOrchestrationService;

    @Autowired(required = false)
    private CreditBalanceService creditBalanceService;

    @Autowired(required = false)
    private RefundOrchestrationService refundOrchestrationService;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository recoveryCaseRepository;

    /**
     * Retrieves paginated/filtered payment transactions for the authorized customer or company.
     */
    @GetMapping("/transactions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CustomerTransactionResponseDto>>> getCustomerTransactions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            Authentication auth) {

        Long effectiveAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        billingOwnershipGuard.assertCanAccessBillingAccount(auth, effectiveAccountId);

        List<PaymentTransactionEntity> allTx = paymentTransactionRepository
                .findByBillingAccountIdOrderByCreatedAtDesc(effectiveAccountId);

        // Apply in-memory filtering for safety and precision
        List<PaymentTransactionEntity> filtered = allTx.stream()
                .filter(tx -> status == null || tx.getStatus() == status)
                .filter(tx -> {
                    if (search == null || search.isBlank()) return true;
                    String s = search.trim().toLowerCase();
                    boolean matchNo = tx.getTransactionNo() != null && tx.getTransactionNo().toLowerCase().contains(s);
                    boolean matchOrder = tx.getProviderOrderId() != null && tx.getProviderOrderId().toLowerCase().contains(s);
                    boolean matchPay = tx.getProviderPaymentId() != null && tx.getProviderPaymentId().toLowerCase().contains(s);
                    return matchNo || matchOrder || matchPay;
                })
                .collect(Collectors.toList());

        // Bounded pagination
        int start = Math.min(page * size, filtered.size());
        int end = Math.min(start + size, filtered.size());
        List<PaymentTransactionEntity> paged = (start <= end) ? filtered.subList(start, end) : Collections.emptyList();

        List<CustomerTransactionResponseDto> dtos = paged.stream()
                .map(this::toSafeDto)
                .collect(Collectors.toList());

        return ResponseEntity.ok(ApiResponse.success("Payment transactions retrieved successfully", dtos));
    }

    /**
     * Retrieves a single transaction's safe details after asserting tenant and ownership access.
     */
    @GetMapping("/transactions/{transactionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerTransactionResponseDto>> getTransactionDetail(
            @PathVariable Long transactionId,
            Authentication auth) {

        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));

        billingOwnershipGuard.assertCanAccessTransaction(auth, tx);

        return ResponseEntity.ok(ApiResponse.success("Transaction details retrieved successfully", toSafeDto(tx)));
    }

    /**
     * Retrieves a comprehensive, server-authoritative billing overview summary.
     */
    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<BillingOverviewResponseDto>> getBillingOverview(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long billingAccountId,
            Authentication auth) {

        Long effectiveAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        BillingAccountEntity account = billingOwnershipGuard.assertCanAccessBillingAccount(auth, effectiveAccountId);

        // 1. Current Subscription
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(effectiveAccountId);
        if (subOpt.isEmpty()) {
            List<SubscriptionEntity> subs = (account.getAccountType() == BillingAccountType.COMPANY && account.getCompanyId() != null) ?
                    subscriptionRepository.findByCompanyId(account.getCompanyId()) :
                    (account.getUserId() != null ? subscriptionRepository.findByUserId(account.getUserId()) : Collections.emptyList());
            if (!subs.isEmpty()) {
                subOpt = Optional.of(subs.getFirst());
            }
        }

        String planName = "Free / No Plan";
        String planCode = "NONE";
        String subStatus = "INACTIVE";
        String interval = "MONTHLY";
        BigDecimal price = BigDecimal.ZERO;
        java.time.LocalDateTime renewalDate = null;
        java.time.LocalDateTime periodEnd = null;
        Long subId = null;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            subId = sub.getId();
            subStatus = sub.getStatus() != null ? sub.getStatus().name() : "INACTIVE";
            interval = sub.getBillingInterval() != null ? sub.getBillingInterval().name() : "MONTHLY";
            price = sub.getCurrentPrice() != null ? sub.getCurrentPrice() : BigDecimal.ZERO;
            renewalDate = sub.getRenewalDate();
            periodEnd = sub.getCurrentPeriodEnd();

            if (sub.getPlanId() != null) {
                Optional<SubscriptionPlanEntity> pOpt = planRepository.findById(sub.getPlanId());
                if (pOpt.isPresent()) {
                    planName = pOpt.get().getName();
                    planCode = pOpt.get().getCode();
                }
            }
        }

        // 2. Latest Invoices and Outstanding Amount
        List<InvoiceEntity> invoices = invoiceRepository.findByBillingAccountIdOrderByCreatedAtDesc(effectiveAccountId);
        InvoiceResponseDto latestInvoiceDto = null;
        BigDecimal outstanding = BigDecimal.ZERO;

        for (InvoiceEntity inv : invoices) {
            if (latestInvoiceDto == null && invoiceOrchestrationService != null) {
                latestInvoiceDto = invoiceOrchestrationService.toResponseDto(inv, false);
            }
            if (inv.getStatus() != InvoiceStatus.VOID && inv.getPaymentStatus() != null) {
                String ps = inv.getPaymentStatus().toUpperCase();
                if (ps.equals("PENDING") || ps.equals("UNPAID") || ps.equals("OVERDUE")) {
                    BigDecimal due = inv.getAmountDue() != null ? inv.getAmountDue() : inv.getTotalAmount();
                    if (due != null) {
                        outstanding = outstanding.add(due);
                    }
                }
            }
        }

        // 3. Transactions & Pending Payments
        List<PaymentTransactionEntity> txs = paymentTransactionRepository.findByBillingAccountIdOrderByCreatedAtDesc(effectiveAccountId);
        CustomerTransactionResponseDto latestTxDto = null;
        long pendingTxCount = 0;

        for (PaymentTransactionEntity tx : txs) {
            if (latestTxDto == null && tx.getStatus() == TransactionStatus.SUCCEEDED) {
                latestTxDto = toSafeDto(tx);
            }
            if (tx.getStatus() == TransactionStatus.PENDING) {
                pendingTxCount++;
            }
        }

        // 4. Credits & Refunds
        BigDecimal creditBalance = BigDecimal.ZERO;
        if (creditBalanceService != null) {
            try {
                CreditBalanceResponseDto cb = creditBalanceService.getBalance(effectiveAccountId, account.getCurrency(), auth);
                if (cb != null && cb.getAvailableBalance() != null) {
                    creditBalance = cb.getAvailableBalance();
                }
            } catch (Exception ignored) {}
        }

        long recentRefunds = 0;
        if (refundOrchestrationService != null) {
            try {
                List<RefundResponseDto> refunds = refundOrchestrationService.getRefundsByBillingAccount(effectiveAccountId);
                if (refunds != null) {
                    recentRefunds = refunds.size();
                }
            } catch (Exception ignored) {}
        }

        boolean hasRecoveryCase = false;
        if (recoveryCaseRepository != null && subId != null) {
            try {
                List<com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseEntity> cases =
                        recoveryCaseRepository.findBySubscriptionIdOrderByCreatedAtDesc(subId);
                if (!cases.isEmpty() && cases.getFirst().getStatus() != null) {
                    hasRecoveryCase = cases.getFirst().getStatus().name().startsWith("OPEN") ||
                            cases.getFirst().getStatus().name().startsWith("RETRY");
                }
            } catch (Exception ignored) {}
        }

        BillingOverviewResponseDto overview = BillingOverviewResponseDto.builder()
                .billingAccountId(effectiveAccountId)
                .companyId(account.getCompanyId())
                .userId(account.getUserId())
                .accountType(account.getAccountType())
                .currency(account.getCurrency() != null ? account.getCurrency() : "INR")
                .subscriptionId(subId)
                .currentPlanName(planName)
                .currentPlanCode(planCode)
                .subscriptionStatus(subStatus)
                .billingInterval(interval)
                .currentPrice(price)
                .nextRenewalDate(renewalDate)
                .periodEnd(periodEnd)
                .latestPayment(latestTxDto)
                .latestInvoice(latestInvoiceDto)
                .outstandingAmount(outstanding)
                .totalInvoicesCount(invoices.size())
                .pendingPaymentsCount(pendingTxCount)
                .recentRefundsCount(recentRefunds)
                .creditBalance(creditBalance)
                .hasActiveRecoveryCase(hasRecoveryCase)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Billing overview retrieved successfully", overview));
    }

    private CustomerTransactionResponseDto toSafeDto(PaymentTransactionEntity tx) {
        String planName = "Custom / Addon";
        if (tx.getPlanId() != null) {
            planName = planRepository.findById(tx.getPlanId())
                    .map(SubscriptionPlanEntity::getName)
                    .orElse("Plan #" + tx.getPlanId());
        }

        Long invoiceId = null;
        String invoiceNumber = null;
        Optional<InvoiceEntity> invOpt = invoiceRepository.findByTransactionId(tx.getId());
        if (invOpt.isPresent()) {
            invoiceId = invOpt.get().getId();
            invoiceNumber = invOpt.get().getInvoiceNumber();
        }

        boolean isRefunded = tx.getStatus() == TransactionStatus.REFUNDED;
        BigDecimal refundedAmount = isRefunded ? tx.getAmount() : BigDecimal.ZERO;

        return CustomerTransactionResponseDto.builder()
                .id(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(tx.getBillingAccountId())
                .subscriptionId(tx.getSubscriptionId())
                .customerId(tx.getCustomerId())
                .customerType(tx.getCustomerType())
                .customerName(tx.getCustomerName())
                .customerEmail(tx.getCustomerEmail())
                .transactionType(tx.getTransactionType())
                .planId(tx.getPlanId())
                .planName(planName)
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .provider(tx.getProvider())
                .providerOrderId(tx.getProviderOrderId())
                .providerPaymentId(tx.getProviderPaymentId())
                .status(tx.getStatus())
                .failureReason(tx.getFailureReason())
                .invoiceId(invoiceId)
                .invoiceNumber(invoiceNumber)
                .refunded(isRefunded)
                .refundedAmount(refundedAmount)
                .createdAt(tx.getCreatedAt())
                .updatedAt(tx.getUpdatedAt())
                .build();
    }

    private Long resolveBillingAccountId(Long billingAccountId, Long companyId, Authentication auth) {
        if (billingAccountId != null) {
            return billingAccountId;
        }
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        if (companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            return billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElseThrow(() -> new IllegalArgumentException("No billing account exists for company " + companyId));
        }
        return billingAccountRepository.findByUserId(actor.getId())
                .map(BillingAccountEntity::getId)
                .orElseThrow(() -> new IllegalArgumentException("No billing account exists for current user"));
    }
}
