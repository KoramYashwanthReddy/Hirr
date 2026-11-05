package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.modules.billing.domain.exception.DuplicateFinancialPostingException;
import com.hyrrapp.modules.billing.domain.exception.InsufficientCreditBalanceException;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.AccountCreditBalanceRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.FinancialLedgerEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinancialLedgerPostingServiceImpl implements FinancialLedgerPostingService {

    private final FinancialLedgerEntryRepository entryRepository;
    private final AccountCreditBalanceRepository creditBalanceRepository;
    private final BillingAccountRepository billingAccountRepository;

    private static final DateTimeFormatter REF_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FinancialLedgerEntryEntity postEntry(
            Long billingAccountId,
            FinancialLedgerAccountCategory accountCategory,
            FinancialLedgerEntryType entryType,
            FinancialLedgerDirection direction,
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            String sourceTransactionType,
            String sourceTransactionId,
            String businessReason,
            String postingGroupId,
            Long reversalOfEntryId,
            String actor) {

        Objects.requireNonNull(billingAccountId, "billingAccountId must not be null");
        Objects.requireNonNull(accountCategory, "accountCategory must not be null");
        Objects.requireNonNull(entryType, "entryType must not be null");
        Objects.requireNonNull(direction, "direction must not be null");
        Objects.requireNonNull(amount, "amount must not be null");

        BigDecimal sanitizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        if (sanitizedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Financial posting amount must be strictly positive: " + amount);
        }

        String sanitizedCurrency = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "INR";
        String effectiveActor = (actor != null && !actor.isBlank()) ? actor.trim() : "SYSTEM";

        // Idempotency check: prevent duplicate financial movements
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<FinancialLedgerEntryEntity> existing = entryRepository.findByIdempotencyKey(idempotencyKey.trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit: Ledger entry {} already posted for key {}",
                        existing.get().getEntryReference(), idempotencyKey);
                return existing.get();
            }
        }

        BillingAccountEntity account = billingAccountRepository.findById(billingAccountId)
                .orElseThrow(() -> new IllegalArgumentException("Billing account not found: " + billingAccountId));

        if (account.getCurrency() != null && !account.getCurrency().isBlank()
                && !account.getCurrency().equalsIgnoreCase(sanitizedCurrency)) {
            throw new IllegalArgumentException("Currency mismatch: Account currency is " + account.getCurrency() + " but posting currency is " + sanitizedCurrency);
        }

        BigDecimal signedAmount;
        BigDecimal balanceAfter = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String entryReference = generateEntryReference();

        // If mutating customer credit, serialize balance update using pessimistic lock
        if (accountCategory == FinancialLedgerAccountCategory.CUSTOMER_CREDIT) {
            AccountCreditBalanceEntity balance = creditBalanceRepository
                    .findByBillingAccountIdAndCurrencyForUpdate(billingAccountId, sanitizedCurrency)
                    .orElseGet(() -> AccountCreditBalanceEntity.builder()
                            .billingAccountId(billingAccountId)
                            .currency(sanitizedCurrency)
                            .availableBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .pendingBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .lifetimeGranted(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .lifetimeConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .lifetimeRefunded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                            .build());

            BigDecimal currentAvail = balance.getAvailableBalance().setScale(2, RoundingMode.HALF_UP);

            if (direction == FinancialLedgerDirection.CREDIT) {
                // Increases customer credit balance
                signedAmount = sanitizedAmount;
                balanceAfter = currentAvail.add(sanitizedAmount).setScale(2, RoundingMode.HALF_UP);
                balance.setAvailableBalance(balanceAfter);
                balance.setLifetimeGranted(balance.getLifetimeGranted().add(sanitizedAmount).setScale(2, RoundingMode.HALF_UP));
            } else {
                // Decreases customer credit balance (consumption / debit)
                if (currentAvail.compareTo(sanitizedAmount) < 0) {
                    log.warn("Insufficient credit balance on account {}: available={}, requested={}",
                            billingAccountId, currentAvail, sanitizedAmount);
                    throw new InsufficientCreditBalanceException(
                            "Insufficient credit balance on account " + billingAccountId + 
                            ". Available: " + currentAvail + " " + sanitizedCurrency + 
                            ", Requested: " + sanitizedAmount + " " + sanitizedCurrency);
                }
                signedAmount = sanitizedAmount.negate();
                balanceAfter = currentAvail.subtract(sanitizedAmount).setScale(2, RoundingMode.HALF_UP);
                balance.setAvailableBalance(balanceAfter);
                balance.setLifetimeConsumed(balance.getLifetimeConsumed().add(sanitizedAmount).setScale(2, RoundingMode.HALF_UP));
            }

            balance.setLastEntryReference(entryReference);
            creditBalanceRepository.save(balance);
        } else {
            signedAmount = (direction == FinancialLedgerDirection.CREDIT) ? sanitizedAmount : sanitizedAmount.negate();
            balanceAfter = sanitizedAmount;
        }

        FinancialLedgerEntryEntity entry = FinancialLedgerEntryEntity.builder()
                .entryReference(entryReference)
                .postingGroupId(postingGroupId != null ? postingGroupId : "GRP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .billingAccountId(billingAccountId)
                .companyId(account.getCompanyId())
                .userId(account.getUserId())
                .accountCategory(accountCategory)
                .entryType(entryType)
                .direction(direction)
                .amount(sanitizedAmount)
                .signedAmount(signedAmount)
                .balanceAfter(balanceAfter)
                .currency(sanitizedCurrency)
                .idempotencyKey(idempotencyKey != null ? idempotencyKey.trim() : null)
                .sourceTransactionType(sourceTransactionType)
                .sourceTransactionId(sourceTransactionId)
                .businessReason(businessReason)
                .reversalOfEntryId(reversalOfEntryId)
                .createdBy(effectiveActor)
                .build();

        FinancialLedgerEntryEntity saved = entryRepository.save(entry);
        if (saved == null) saved = entry;
        log.info("Posted immutable ledger entry {}: category={}, type={}, direction={}, amount={} {}, account={}",
                saved.getEntryReference(), saved.getAccountCategory(), saved.getEntryType(),
                saved.getDirection(), saved.getAmount(), saved.getCurrency(), billingAccountId);

        return saved;
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity recordPaymentReceived(PaymentTransactionEntity payment, String idempotencyKey, String actor) {
        Objects.requireNonNull(payment, "payment cannot be null");
        String idemp = (idempotencyKey != null) ? idempotencyKey : "PAY-POST-" + payment.getTransactionNo();
        return postEntry(
                payment.getBillingAccountId(),
                FinancialLedgerAccountCategory.CASH_CLEARING,
                FinancialLedgerEntryType.PAYMENT_RECEIVED,
                FinancialLedgerDirection.DEBIT, // Cash/Bank Debited
                payment.getAmount(),
                payment.getCurrency(),
                idemp,
                "PAYMENT",
                payment.getTransactionNo(),
                "Customer payment received via " + payment.getProvider(),
                null,
                null,
                actor
        );
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity recordInvoiceSettled(InvoiceEntity invoice, String idempotencyKey, String actor) {
        Objects.requireNonNull(invoice, "invoice cannot be null");
        String idemp = (idempotencyKey != null) ? idempotencyKey : "INV-POST-" + invoice.getInvoiceNumber();
        return postEntry(
                invoice.getBillingAccountId(),
                FinancialLedgerAccountCategory.REVENUE,
                FinancialLedgerEntryType.INVOICE_SETTLED,
                FinancialLedgerDirection.CREDIT, // Revenue Credited
                invoice.getTotalAmount(),
                invoice.getCurrency(),
                idemp,
                "INVOICE",
                invoice.getInvoiceNumber(),
                "Invoice settled for " + invoice.getBillingEventType(),
                null,
                null,
                actor
        );
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity recordRefundConfirmed(RefundEntity refund, String idempotencyKey, String actor) {
        Objects.requireNonNull(refund, "refund cannot be null");
        String idemp = (idempotencyKey != null) ? idempotencyKey : "REF-POST-" + refund.getRefundNo();
        return postEntry(
                refund.getBillingAccountId(),
                FinancialLedgerAccountCategory.REFUND_LIABILITY,
                FinancialLedgerEntryType.REFUND_CONFIRMED,
                FinancialLedgerDirection.CREDIT, // Refund processed
                refund.getAmount(),
                refund.getCurrency(),
                idemp,
                "REFUND",
                refund.getRefundNo(),
                "Confirmed refund to payment method. Reason: " + refund.getReason(),
                null,
                null,
                actor
        );
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity grantCustomerCredit(
            Long billingAccountId, BigDecimal amount, String currency, String reason, String idempotencyKey, String actor) {
        return postEntry(
                billingAccountId,
                FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                FinancialLedgerEntryType.CREDIT_GRANTED,
                FinancialLedgerDirection.CREDIT,
                amount,
                currency,
                idempotencyKey,
                "ADJUSTMENT",
                null,
                reason != null ? reason : "Customer account credit granted",
                null,
                null,
                actor
        );
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity applyCustomerCredit(
            Long billingAccountId, BigDecimal amount, String currency, String targetRef, String idempotencyKey, String actor) {
        return postEntry(
                billingAccountId,
                FinancialLedgerAccountCategory.CUSTOMER_CREDIT,
                FinancialLedgerEntryType.CREDIT_APPLIED,
                FinancialLedgerDirection.DEBIT,
                amount,
                currency,
                idempotencyKey,
                "CHECKOUT",
                targetRef,
                "Customer credit applied to " + (targetRef != null ? targetRef : "billing charge"),
                null,
                null,
                actor
        );
    }

    @Override
    @Transactional
    public FinancialLedgerEntryEntity reverseEntry(Long originalEntryId, String reason, String actor) {
        FinancialLedgerEntryEntity original = entryRepository.findById(originalEntryId)
                .orElseThrow(() -> new IllegalArgumentException("Original ledger entry not found: " + originalEntryId));

        if (original.getEntryType() == FinancialLedgerEntryType.REVERSAL) {
            throw new IllegalArgumentException("Cannot reverse a reversal entry");
        }

        FinancialLedgerDirection oppositeDir = (original.getDirection() == FinancialLedgerDirection.CREDIT)
                ? FinancialLedgerDirection.DEBIT
                : FinancialLedgerDirection.CREDIT;

        String idemp = "REV-" + original.getEntryReference() + "-" + System.currentTimeMillis();
        return postEntry(
                original.getBillingAccountId(),
                original.getAccountCategory(),
                FinancialLedgerEntryType.REVERSAL,
                oppositeDir,
                original.getAmount(),
                original.getCurrency(),
                idemp,
                "REVERSAL",
                original.getEntryReference(),
                "Compensating reversal of " + original.getEntryReference() + ": " + (reason != null ? reason : "Administrative correction"),
                original.getPostingGroupId(),
                original.getId(),
                actor
        );
    }

    private String generateEntryReference() {
        return "LEDG-" + LocalDateTime.now().format(REF_DATE_FORMAT) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
