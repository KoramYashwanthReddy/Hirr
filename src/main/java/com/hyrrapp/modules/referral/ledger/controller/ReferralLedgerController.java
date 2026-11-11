package com.hyrrapp.modules.referral.ledger.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/companies/{companyId}/ledger")
@RequiredArgsConstructor
public class ReferralLedgerController {

    private final ReferralLedgerService ledgerService;
    private final UserRepository userRepository;

    @PostMapping("/journals/validate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ValidateJournalResultDto>> validateProposedJournal(
            @PathVariable Long companyId,
            @Valid @RequestBody PostJournalRequest request) {

        request.setCompanyId(companyId);
        ValidateJournalResultDto result = ledgerService.validateProposedJournal(request);
        return ResponseEntity.ok(ApiResponse.success("Journal validation completed", result));
    }

    @PostMapping("/journals/classified")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JournalDto>> postClassifiedTransaction(
            @PathVariable Long companyId,
            @Valid @RequestBody PostClassifiedTransactionRequest request,
            Authentication authentication) {

        request.setCompanyId(companyId);
        Long actorId = resolveUserId(authentication);
        JournalDto journal = ledgerService.postClassifiedTransaction(request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Classified transaction journal posted successfully", journal));
    }

    @PostMapping("/journals")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JournalDto>> postJournal(
            @PathVariable Long companyId,
            @Valid @RequestBody PostJournalRequest request,
            Authentication authentication) {

        request.setCompanyId(companyId);
        Long actorId = resolveUserId(authentication);
        JournalDto journal = ledgerService.postJournal(request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Journal posted successfully", journal));
    }

    @GetMapping("/journals")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<JournalDto>>> searchJournals(
            @PathVariable Long companyId,
            @RequestParam(required = false) PostingStatus status,
            @RequestParam(required = false) String sourceModule,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "postedAt"));
        Page<JournalDto> journalPage = ledgerService.searchJournals(companyId, status, sourceModule, fromDate, toDate, pageable);
        return ResponseEntity.ok(ApiResponse.success("Journals retrieved", PageResponse.of(journalPage)));
    }

    @GetMapping("/journals/{journalId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JournalDto>> getJournalById(
            @PathVariable Long companyId,
            @PathVariable Long journalId) {

        JournalDto journal = ledgerService.getJournalById(companyId, journalId);
        return ResponseEntity.ok(ApiResponse.success("Journal retrieved", journal));
    }

    @GetMapping("/journals/by-reference/{journalNumber}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JournalDto>> getJournalByNumber(
            @PathVariable Long companyId,
            @PathVariable String journalNumber) {

        JournalDto journal = ledgerService.getJournalByNumber(companyId, journalNumber);
        return ResponseEntity.ok(ApiResponse.success("Journal retrieved", journal));
    }

    @PostMapping("/journals/{journalId}/compensate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<JournalDto>> compensateJournal(
            @PathVariable Long companyId,
            @PathVariable Long journalId,
            @Valid @RequestBody CompensateJournalRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        JournalDto compensatedJournal = ledgerService.compensateJournal(companyId, journalId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Compensating journal posted successfully", compensatedJournal));
    }

    @GetMapping("/balances")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<AccountBalanceSummaryDto>>> getAccountBalances(
            @PathVariable Long companyId) {

        List<AccountBalanceSummaryDto> balances = ledgerService.getCompanyAccountBalances(companyId);
        return ResponseEntity.ok(ApiResponse.success("Account balances retrieved", balances));
    }

    @GetMapping("/balances/{accountCode}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<AccountBalanceSummaryDto>> getSingleAccountBalance(
            @PathVariable Long companyId,
            @PathVariable String accountCode,
            @RequestParam(defaultValue = "USD") String currency) {

        AccountBalanceSummaryDto balance = ledgerService.getAccountBalance(companyId, accountCode, currency);
        return ResponseEntity.ok(ApiResponse.success("Account balance retrieved", balance));
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return 1L;
        }
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(1L);
    }
}
