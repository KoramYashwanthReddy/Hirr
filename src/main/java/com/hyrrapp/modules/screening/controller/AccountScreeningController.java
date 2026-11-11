package com.hyrrapp.modules.screening.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.screening.dto.*;
import com.hyrrapp.modules.screening.service.AccountScreeningService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class AccountScreeningController {

    private final AccountScreeningService accountScreeningService;

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        return null;
    }

    // =========================================================================
    // 1. LIGHTWEIGHT EMAIL DOMAIN CHECK
    // =========================================================================

    @PostMapping({"/api/v1/security/email-domain-checks", "/api/security/email-domain-checks"})
    public ResponseEntity<ApiResponse<EmailDomainClassificationDto>> checkEmailDomain(
            @Valid @RequestBody EmailDomainCheckRequest request
    ) {
        log.info("Evaluating email domain check for input: {}", request.getDomain() != null ? request.getDomain() : request.getEmail());
        EmailDomainClassificationDto result = accountScreeningService.checkEmailDomain(request);
        return ResponseEntity.ok(ApiResponse.success("Domain check completed successfully", result));
    }

    // =========================================================================
    // 2. ACCOUNT SCREENING ENDPOINTS
    // =========================================================================

    @PostMapping({"/api/v1/accounts/{accountId}/screenings", "/api/accounts/{accountId}/screenings"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountScreeningCaseDto>> screenAccount(
            Authentication authentication,
            @PathVariable Long accountId,
            @RequestBody(required = false) AccountScreeningRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        log.info("Screening account #{} (principal: {})", accountId, principal != null ? principal.getId() : null);
        AccountScreeningCaseDto result = accountScreeningService.screenAccount(principal, accountId, request);
        return ResponseEntity.ok(ApiResponse.success("Account screening completed successfully", result));
    }

    @GetMapping({"/api/v1/accounts/{accountId}/screenings", "/api/accounts/{accountId}/screenings"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<AccountScreeningCaseDto>>> getAccountScreenings(
            Authentication authentication,
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "screenedAt"));
        Page<AccountScreeningCaseDto> pageResult = accountScreeningService.getAccountScreenings(principal, accountId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Account screenings retrieved successfully", PageResponse.of(pageResult)));
    }

    // =========================================================================
    // 3. CANDIDATE SCREENING ENDPOINTS
    // =========================================================================

    @PostMapping({"/api/v1/candidates/{candidateId}/screenings", "/api/candidates/{candidateId}/screenings"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AccountScreeningCaseDto>> screenCandidate(
            Authentication authentication,
            @PathVariable Long candidateId,
            @RequestBody(required = false) AccountScreeningRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        Long companyId = request != null ? request.getCompanyId() : null;
        String correlationId = request != null ? request.getCorrelationId() : null;

        log.info("Screening candidate #{} for company #{}", candidateId, companyId);
        AccountScreeningCaseDto result = accountScreeningService.screenCandidate(principal, candidateId, companyId, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Candidate screening completed successfully", result));
    }

    @GetMapping({"/api/v1/candidates/{candidateId}/screenings", "/api/candidates/{candidateId}/screenings"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<AccountScreeningCaseDto>>> getCandidateScreenings(
            Authentication authentication,
            @PathVariable Long candidateId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "screenedAt"));
        Page<AccountScreeningCaseDto> pageResult = accountScreeningService.getCandidateScreenings(principal, candidateId, companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Candidate screenings retrieved successfully", PageResponse.of(pageResult)));
    }

    // =========================================================================
    // 4. FINDING DETAILS & COMPANY OVERVIEW
    // =========================================================================

    @GetMapping({"/api/v1/screening-findings/{findingId}", "/api/screening-findings/{findingId}"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ScreeningFindingDto>> getFindingDetails(
            Authentication authentication,
            @PathVariable Long findingId
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        ScreeningFindingDto finding = accountScreeningService.getFindingById(principal, findingId);
        return ResponseEntity.ok(ApiResponse.success("Screening finding retrieved successfully", finding));
    }

    @GetMapping({"/api/v1/screening/company/{companyId}/overview", "/api/screening/company/{companyId}/overview"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyScreeningOverviewDto>> getCompanyOverview(
            Authentication authentication,
            @PathVariable Long companyId
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        CompanyScreeningOverviewDto overview = accountScreeningService.getCompanyOverview(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company screening overview retrieved successfully", overview));
    }

    // =========================================================================
    // 5. ADMINISTRATIVE DOMAIN INTELLIGENCE MANAGEMENT
    // =========================================================================

    @GetMapping({"/api/v1/admin/email-domains", "/api/admin/email-domains"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<EmailDomainClassificationDto>>> getDomainClassifications(
            Authentication authentication,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "domain"));
        Page<EmailDomainClassificationDto> pageResult = accountScreeningService.getDomainClassifications(principal, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Domain classifications retrieved successfully", PageResponse.of(pageResult)));
    }

    @PostMapping({"/api/v1/admin/email-domains", "/api/admin/email-domains"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<EmailDomainClassificationDto>> createDomainClassification(
            Authentication authentication,
            @Valid @RequestBody CreateDomainClassificationRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        EmailDomainClassificationDto created = accountScreeningService.createDomainClassification(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Domain classification created successfully", created));
    }

    @PutMapping({"/api/v1/admin/email-domains/{id}", "/api/admin/email-domains/{id}"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<EmailDomainClassificationDto>> updateDomainClassification(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody UpdateDomainClassificationRequest request
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        EmailDomainClassificationDto updated = accountScreeningService.updateDomainClassification(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Domain classification updated successfully", updated));
    }

    @DeleteMapping({"/api/v1/admin/email-domains/{id}", "/api/admin/email-domains/{id}"})
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteDomainClassification(
            Authentication authentication,
            @PathVariable Long id
    ) {
        UserPrincipal principal = extractPrincipal(authentication);
        accountScreeningService.deleteDomainClassification(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Domain classification deleted successfully", null));
    }
}

