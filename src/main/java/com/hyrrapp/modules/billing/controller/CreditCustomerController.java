package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.ledger.ApplyCreditRequestDto;
import com.hyrrapp.modules.billing.dto.ledger.ApplyCreditResultDto;
import com.hyrrapp.modules.billing.dto.ledger.CreditBalanceResponseDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialLedgerEntryResponseDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.ledger.service.CreditBalanceService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/customer/credits")
@RequiredArgsConstructor
public class CreditCustomerController {

    private final CreditBalanceService creditBalanceService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;

    /**
     * Retrieve current available credit balance and lifetime summary for the authenticated account.
     */
    @GetMapping("/balance")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditBalanceResponseDto>> getBalance(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false, defaultValue = "USD") String currency,
            Authentication auth) {
        Long targetAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        CreditBalanceResponseDto response = creditBalanceService.getBalance(targetAccountId, currency, auth);
        return ResponseEntity.ok(ApiResponse.success("Credit balance retrieved successfully", response));
    }

    /**
     * Retrieve paginated immutable ledger entries for the authenticated account.
     */
    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<FinancialLedgerEntryResponseDto>>> getHistory(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {
        Long targetAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        PageResponse<FinancialLedgerEntryResponseDto> history = creditBalanceService.getLedgerHistory(targetAccountId, page, size, auth);
        return ResponseEntity.ok(ApiResponse.success("Ledger history retrieved successfully", history));
    }

    /**
     * Apply available account credit towards an invoice or checkout session with pessimistic concurrency protection.
     */
    @PostMapping("/apply")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ApplyCreditResultDto>> applyCredit(
            @Valid @RequestBody ApplyCreditRequestDto request,
            Authentication auth) {
        if (request.getBillingAccountId() == null) {
            Long targetAccountId = resolveBillingAccountId(null, null, auth);
            request.setBillingAccountId(targetAccountId);
        } else {
            billingOwnershipGuard.assertCanManageBillingAccount(auth, request.getBillingAccountId());
        }
        ApplyCreditResultDto result = creditBalanceService.applyCredit(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Credit applied successfully", result));
    }

    private Long resolveBillingAccountId(Long billingAccountId, Long companyId, Authentication auth) {
        if (billingAccountId != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);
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
