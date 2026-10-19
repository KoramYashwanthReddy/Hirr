package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.ledger.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.AccountCreditBalanceRepository;
import com.hyrrapp.modules.billing.repository.FinancialLedgerEntryRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CreditBalanceServiceImpl implements CreditBalanceService {

    private final AccountCreditBalanceRepository creditBalanceRepository;
    private final FinancialLedgerEntryRepository ledgerEntryRepository;
    private final FinancialLedgerPostingService postingService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @Override
    @Transactional(readOnly = true)
    public CreditBalanceResponseDto getBalance(Long billingAccountId, String currency, Authentication auth) {
        billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);

        String curr = (currency != null && !currency.isBlank()) ? currency.trim().toUpperCase() : "INR";
        AccountCreditBalanceEntity balance = creditBalanceRepository
                .findByBillingAccountIdAndCurrency(billingAccountId, curr)
                .orElseGet(() -> AccountCreditBalanceEntity.builder()
                        .billingAccountId(billingAccountId)
                        .currency(curr)
                        .availableBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .pendingBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .lifetimeGranted(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .lifetimeConsumed(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .lifetimeRefunded(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .updatedAt(LocalDateTime.now())
                        .build());

        return toBalanceDto(balance);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FinancialLedgerEntryResponseDto> getLedgerHistory(Long billingAccountId, int page, int size, Authentication auth) {
        billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);

        int sanitizedPage = Math.max(0, page);
        int sanitizedSize = (size > 0 && size <= 100) ? size : 20;

        Page<FinancialLedgerEntryEntity> pageResult = ledgerEntryRepository
                .findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId, PageRequest.of(sanitizedPage, sanitizedSize));

        return PageResponse.<FinancialLedgerEntryResponseDto>builder()
                .content(pageResult.getContent().stream().map(this::toEntryDto).collect(Collectors.toList()))
                .page(pageResult.getNumber())
                .size(pageResult.getSize())
                .totalElements(pageResult.getTotalElements())
                .totalPages(pageResult.getTotalPages())
                .first(pageResult.isFirst())
                .last(pageResult.isLast())
                .build();
    }

    @Override
    @Transactional
    public ApplyCreditResultDto applyCredit(ApplyCreditRequestDto request, Authentication auth) {
        billingOwnershipGuard.assertCanManageBillingAccount(auth, request.getBillingAccountId());

        String targetRef = request.getTargetInvoiceNumber() != null
                ? request.getTargetInvoiceNumber()
                : request.getTargetCheckoutReference();

        String idemp = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : "APPLY-CREDIT-" + request.getBillingAccountId() + "-" + (targetRef != null ? targetRef : System.currentTimeMillis());

        FinancialLedgerEntryEntity entry = postingService.applyCustomerCredit(
                request.getBillingAccountId(),
                request.getAmountToApply(),
                request.getCurrency(),
                targetRef,
                idemp,
                auth.getName()
        );

        return ApplyCreditResultDto.builder()
                .success(true)
                .billingAccountId(request.getBillingAccountId())
                .currency(entry.getCurrency())
                .amountApplied(entry.getAmount())
                .remainingPayable(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .balanceAfter(entry.getBalanceAfter())
                .ledgerEntryReference(entry.getEntryReference())
                .message("Successfully applied " + entry.getAmount() + " " + entry.getCurrency() + " credit")
                .build();
    }

    private CreditBalanceResponseDto toBalanceDto(AccountCreditBalanceEntity entity) {
        return CreditBalanceResponseDto.builder()
                .billingAccountId(entity.getBillingAccountId())
                .currency(entity.getCurrency())
                .availableBalance(entity.getAvailableBalance())
                .pendingBalance(entity.getPendingBalance())
                .lifetimeGranted(entity.getLifetimeGranted())
                .lifetimeConsumed(entity.getLifetimeConsumed())
                .lifetimeRefunded(entity.getLifetimeRefunded())
                .lastEntryReference(entity.getLastEntryReference())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private FinancialLedgerEntryResponseDto toEntryDto(FinancialLedgerEntryEntity entity) {
        return FinancialLedgerEntryResponseDto.builder()
                .id(entity.getId())
                .entryReference(entity.getEntryReference())
                .postingGroupId(entity.getPostingGroupId())
                .billingAccountId(entity.getBillingAccountId())
                .companyId(entity.getCompanyId())
                .userId(entity.getUserId())
                .accountCategory(entity.getAccountCategory())
                .entryType(entity.getEntryType())
                .direction(entity.getDirection())
                .amount(entity.getAmount())
                .signedAmount(entity.getSignedAmount())
                .balanceAfter(entity.getBalanceAfter())
                .currency(entity.getCurrency())
                .idempotencyKey(entity.getIdempotencyKey())
                .sourceTransactionType(entity.getSourceTransactionType())
                .sourceTransactionId(entity.getSourceTransactionId())
                .businessReason(entity.getBusinessReason())
                .reversalOfEntryId(entity.getReversalOfEntryId())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
