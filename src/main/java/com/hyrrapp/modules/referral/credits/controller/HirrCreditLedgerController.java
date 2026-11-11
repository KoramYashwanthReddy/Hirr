package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for the Immutable Hirr Credits Transaction Ledger & Balance Integrity (Module 61).
 *
 * Exposes immutable transaction lookup, paginated wallet ledger history queries,
 * wallet balance integrity summaries, and authorized administrative adjustment/correction endpoints.
 */
@RestController
@RequestMapping("/api/v1/hirr-credit-ledger")
@RequiredArgsConstructor
public class HirrCreditLedgerController {

    private final HirrCreditLedgerService ledgerService;

    @GetMapping("/transactions/{transactionReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> getTransactionByReference(
            @PathVariable String transactionReference,
            Authentication authentication
    ) {
        HirrCreditLedgerTransactionDto transaction = ledgerService.getTransactionByReference(transactionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits ledger transaction retrieved", transaction));
    }

    @GetMapping("/wallets/{walletReference}/transactions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<HirrCreditLedgerTransactionDto>>> getWalletTransactions(
            @PathVariable String walletReference,
            @ModelAttribute LedgerTransactionFilterRequest filter,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        Page<HirrCreditLedgerTransactionDto> transactions = ledgerService.getWalletTransactions(walletReference, filter, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits wallet ledger transactions retrieved", transactions));
    }

    @GetMapping("/wallets/{walletReference}/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditLedgerSummaryDto>> getWalletSummary(
            @PathVariable String walletReference,
            Authentication authentication
    ) {
        HirrCreditLedgerSummaryDto summary = ledgerService.getWalletSummary(walletReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits wallet ledger summary retrieved", summary));
    }

    @PostMapping("/admin/adjust")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> recordAdminAdjustment(
            @Valid @RequestBody AdminCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        HirrCreditLedgerTransactionDto transaction = ledgerService.recordAdminAdjustment(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Administrative credit adjustment committed", transaction));
    }

    @PostMapping("/admin/correct")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<HirrCreditLedgerTransactionDto>> recordReconciliationCorrection(
            @Valid @RequestBody ReconciliationCorrectionRequest request,
            Authentication authentication
    ) {
        HirrCreditLedgerTransactionDto transaction = ledgerService.recordReconciliationCorrection(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation correction transaction committed", transaction));
    }
}

