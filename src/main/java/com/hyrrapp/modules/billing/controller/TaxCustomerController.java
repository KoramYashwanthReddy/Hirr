package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxCalculationResultDto;
import com.hyrrapp.modules.billing.dto.tax.TaxProfileRequestDto;
import com.hyrrapp.modules.billing.dto.tax.TaxProfileResponseDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.tax.service.TaxCalculationService;
import com.hyrrapp.modules.billing.tax.service.TaxProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/customer/tax")
@RequiredArgsConstructor
public class TaxCustomerController {

    private final TaxProfileService taxProfileService;
    private final TaxCalculationService taxCalculationService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;

    /**
     * Retrieve the tax profile for the authenticated customer or company.
     */
    @GetMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TaxProfileResponseDto>> getTaxProfile(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth) {
        Long targetAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        TaxProfileResponseDto dto = taxProfileService.getTaxProfile(targetAccountId, auth);
        return ResponseEntity.ok(ApiResponse.success("Tax profile retrieved successfully", dto));
    }

    /**
     * Update customer/company tax profile with server-side validation.
     */
    @PutMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TaxProfileResponseDto>> updateTaxProfile(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody TaxProfileRequestDto request,
            Authentication auth) {
        Long targetAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        TaxProfileResponseDto dto = taxProfileService.updateTaxProfile(targetAccountId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Tax profile updated successfully", dto));
    }

    /**
     * Trigger tax registration re-verification.
     */
    @PostMapping("/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TaxProfileResponseDto>> verifyTaxProfile(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth) {
        Long targetAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        TaxProfileResponseDto dto = taxProfileService.verifyTaxRegistration(targetAccountId, auth);
        return ResponseEntity.ok(ApiResponse.success("Tax registration verified", dto));
    }

    /**
     * Preview authoritative tax calculation for a proposed transaction.
     */
    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TaxCalculationResultDto>> previewTax(
            @Valid @RequestBody TaxCalculationRequestDto request,
            Authentication auth) {
        if (request.getBillingAccountId() != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, request.getBillingAccountId());
        }
        TaxCalculationResultDto result = taxCalculationService.previewTax(request);
        return ResponseEntity.ok(ApiResponse.success("Tax calculation quote generated", result));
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
