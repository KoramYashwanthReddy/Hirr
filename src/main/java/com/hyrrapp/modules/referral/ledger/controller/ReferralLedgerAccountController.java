package com.hyrrapp.modules.referral.ledger.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.ledger.dto.*;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/companies/{companyId}/ledger")
@RequiredArgsConstructor
public class ReferralLedgerAccountController {

    private final ReferralLedgerAccountService accountService;
    private final UserRepository userRepository;

    // ── Accounts ──

    @GetMapping("/accounts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<LedgerAccountDto>>> listAccounts(@PathVariable Long companyId) {
        List<LedgerAccountDto> accounts = accountService.listAccounts(companyId);
        return ResponseEntity.ok(ApiResponse.success("Ledger accounts retrieved", accounts));
    }

    @GetMapping("/accounts/tree")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<LedgerAccountTreeNodeDto>>> getAccountTree(@PathVariable Long companyId) {
        List<LedgerAccountTreeNodeDto> tree = accountService.getAccountTree(companyId);
        return ResponseEntity.ok(ApiResponse.success("Account hierarchy tree retrieved", tree));
    }

    @PostMapping("/accounts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<LedgerAccountDto>> createAccount(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateLedgerAccountRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        LedgerAccountDto account = accountService.createAccount(companyId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Ledger account created successfully", account));
    }

    @GetMapping("/accounts/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<LedgerAccountDto>> getAccountById(
            @PathVariable Long companyId,
            @PathVariable Long accountId) {

        LedgerAccountDto account = accountService.getAccountById(companyId, accountId);
        return ResponseEntity.ok(ApiResponse.success("Ledger account retrieved", account));
    }

    @PutMapping("/accounts/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<LedgerAccountDto>> updateAccount(
            @PathVariable Long companyId,
            @PathVariable Long accountId,
            @Valid @RequestBody UpdateLedgerAccountRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        LedgerAccountDto account = accountService.updateAccount(companyId, accountId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Ledger account updated successfully", account));
    }

    @DeleteMapping("/accounts/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteAccount(
            @PathVariable Long companyId,
            @PathVariable Long accountId,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        accountService.deleteAccount(companyId, accountId, actorId);
        return ResponseEntity.ok(ApiResponse.success("Ledger account deleted successfully", null));
    }

    // ── Transaction Classifications ──

    @GetMapping("/classifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<TransactionClassificationDto>>> listClassifications(@PathVariable Long companyId) {
        List<TransactionClassificationDto> list = accountService.listClassifications();
        return ResponseEntity.ok(ApiResponse.success("Transaction classifications retrieved", list));
    }

    @PostMapping("/classifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<TransactionClassificationDto>> createClassification(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateTransactionClassificationRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TransactionClassificationDto created = accountService.createClassification(request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Transaction classification created", created));
    }

    @GetMapping("/classifications/{code}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TransactionClassificationDto>> getClassification(
            @PathVariable Long companyId,
            @PathVariable String code) {

        TransactionClassificationDto dto = accountService.getClassification(code);
        return ResponseEntity.ok(ApiResponse.success("Transaction classification retrieved", dto));
    }

    // ── Account Mappings ──

    @GetMapping("/mappings")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<AccountMappingDto>>> listMappings(@PathVariable Long companyId) {
        List<AccountMappingDto> mappings = accountService.listAccountMappings(companyId);
        return ResponseEntity.ok(ApiResponse.success("Account mappings retrieved", mappings));
    }

    @PostMapping("/mappings")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<AccountMappingDto>> createMapping(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateAccountMappingRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        AccountMappingDto mapping = accountService.createAccountMapping(companyId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Account mapping created successfully", mapping));
    }

    @PostMapping("/mappings/{mappingId}/retire")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<AccountMappingDto>> retireMapping(
            @PathVariable Long companyId,
            @PathVariable Long mappingId,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        AccountMappingDto retired = accountService.retireMapping(companyId, mappingId, actorId);
        return ResponseEntity.ok(ApiResponse.success("Account mapping retired successfully", retired));
    }

    @GetMapping("/mappings/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ResolvedAccountMappingDto>> resolveMapping(
            @PathVariable Long companyId,
            @RequestParam String classificationCode,
            @RequestParam(defaultValue = "USD") String currency) {

        ResolvedAccountMappingDto resolved = accountService.resolveMapping(companyId, classificationCode, currency);
        return ResponseEntity.ok(ApiResponse.success("Account mapping resolved successfully", resolved));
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

