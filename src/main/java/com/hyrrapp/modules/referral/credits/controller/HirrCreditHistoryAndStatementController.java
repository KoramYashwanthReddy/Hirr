package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditHistoryAndStatementService;
import com.hyrrapp.modules.referral.security.ReferralSecurityInputValidator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * REST API Controller for user-facing Hirr Credits transaction history,
 * wallet statements, and CSV exports (Module 72 & Module 91).
 */
@RestController
@RequestMapping("/api/v1/credit-history")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class HirrCreditHistoryAndStatementController {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of(
            "id", "createdAt", "transactionAmount", "runningBalance", "transactionType", "sourceType"
    );

    private final HirrCreditHistoryAndStatementService historyService;
    private final ReferralSecurityInputValidator inputValidator;

    @GetMapping("/transactions")
    public ResponseEntity<Page<CreditTransactionItemDto>> getTransactionHistory(
            @RequestParam(required = false) String walletReference,
            @RequestParam(required = false) Long companyId,
            @ModelAttribute CreditTransactionHistoryQueryRequest query,
            @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication
    ) {
        if (query != null) {
            inputValidator.validateDateRange(query.getFromDate(), query.getToDate());
        }
        Pageable safePageable = inputValidator.validateAndSanitizePageable(pageable, ALLOWED_SORT_PROPERTIES);

        Page<CreditTransactionItemDto> history = historyService.getTransactionHistory(
                walletReference, companyId, query, safePageable, authentication
        );
        return ResponseEntity.ok(history);
    }

    @GetMapping("/transactions/{transactionReference}")
    public ResponseEntity<CreditTransactionDetailDto> getTransactionDetail(
            @PathVariable String transactionReference,
            Authentication authentication
    ) {
        CreditTransactionDetailDto detail = historyService.getTransactionDetail(transactionReference, authentication);
        return ResponseEntity.ok(detail);
    }

    @PostMapping("/statements")
    public ResponseEntity<CreditWalletStatementDto> generateStatement(
            @Valid @RequestBody GenerateCreditStatementRequest request,
            Authentication authentication
    ) {
        if (request != null && request.getCustomStartDate() != null && request.getCustomEndDate() != null) {
            inputValidator.validateDateRange(request.getCustomStartDate(), request.getCustomEndDate());
        }
        CreditWalletStatementDto statement = historyService.generateWalletStatement(request, authentication);
        return ResponseEntity.ok(statement);
    }

    @PostMapping(value = "/statements/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportStatementCsv(
            @Valid @RequestBody GenerateCreditStatementRequest request,
            Authentication authentication
    ) {
        if (request != null && request.getCustomStartDate() != null && request.getCustomEndDate() != null) {
            inputValidator.validateDateRange(request.getCustomStartDate(), request.getCustomEndDate());
        }
        byte[] csvBytes = historyService.exportStatementCsv(request, authentication);
        String filename = "hirr_credits_statement_" + System.currentTimeMillis() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csvBytes);
    }
}
