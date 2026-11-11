package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import com.hyrrapp.modules.referral.credits.service.HirrCreditPricingPolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Module 65 — Configurable Credit Valuation, Pricing Rules & Redemption Policies.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/credit-pricing-policies")
@RequiredArgsConstructor
public class HirrCreditPricingPolicyController {

    private final HirrCreditPricingPolicyService pricingPolicyService;

    // -------------------------------------------------------------------------
    // 1. Credit Valuation Policies
    // -------------------------------------------------------------------------

    @PostMapping("/valuation-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CreditValuationPolicyDto>> createOrVersionValuationPolicy(
            @Valid @RequestBody CreateCreditValuationPolicyRequest request,
            Authentication authentication
    ) {
        CreditValuationPolicyDto created = pricingPolicyService.createOrVersionValuationPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Credit valuation policy created successfully", created));
    }

    @PostMapping("/valuation-policies/{valuationPolicyId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CreditValuationPolicyDto>> activateValuationPolicy(
            @PathVariable Long valuationPolicyId,
            Authentication authentication
    ) {
        CreditValuationPolicyDto activated = pricingPolicyService.activateValuationPolicy(valuationPolicyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit valuation policy activated successfully", activated));
    }

    @GetMapping("/valuation-policies/active")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditValuationPolicyDto>> getActiveValuationPolicy(
            @RequestParam(required = false) String valuationCode
    ) {
        CreditValuationPolicyDto active = pricingPolicyService.getActiveValuationPolicy(valuationCode);
        return ResponseEntity.ok(ApiResponse.success("Active credit valuation policy retrieved successfully", active));
    }

    @GetMapping("/valuation-policies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditValuationPolicyDto>>> listValuationPolicies(
            @RequestParam(required = false) String valuationCode,
            Authentication authentication
    ) {
        List<CreditValuationPolicyDto> list = pricingPolicyService.listValuationPolicies(valuationCode, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit valuation policies retrieved successfully", list));
    }

    // -------------------------------------------------------------------------
    // 2. Pricing Rule Lifecycle & Versioning
    // -------------------------------------------------------------------------

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> createDraftPricingPolicy(
            @Valid @RequestBody CreateCreditPricingPolicyRequest request,
            Authentication authentication
    ) {
        CreditRedemptionPricingPolicyDto created = pricingPolicyService.createDraftPricingPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Credit pricing policy created successfully", created));
    }

    @PutMapping("/{policyId}/draft")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> updateDraftPricingPolicy(
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateCreditPricingPolicyDraftRequest request,
            Authentication authentication
    ) {
        CreditRedemptionPricingPolicyDto updated = pricingPolicyService.updateDraftPricingPolicy(policyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Draft credit pricing policy updated successfully", updated));
    }

    @PostMapping("/{policyId}/validate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditPolicyValidationResultDto>> validatePricingPolicy(
            @PathVariable Long policyId,
            Authentication authentication
    ) {
        CreditPolicyValidationResultDto result = pricingPolicyService.validatePricingPolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policy validation completed", result));
    }

    @PostMapping("/{policyId}/publish")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> publishPricingPolicy(
            @PathVariable Long policyId,
            Authentication authentication
    ) {
        CreditRedemptionPricingPolicyDto published = pricingPolicyService.publishPricingPolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policy published successfully", published));
    }

    @PostMapping("/{policyId}/disable")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> disablePricingPolicy(
            @PathVariable Long policyId,
            @RequestParam(required = false) String reason,
            Authentication authentication
    ) {
        CreditRedemptionPricingPolicyDto disabled = pricingPolicyService.disablePricingPolicy(policyId, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policy disabled successfully", disabled));
    }

    @PostMapping("/rollback")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> rollbackPricingPolicy(
            @RequestParam String policyCode,
            @RequestParam Integer targetVersion,
            @RequestParam(required = false) String reason,
            Authentication authentication
    ) {
        CreditRedemptionPricingPolicyDto rolledBack = pricingPolicyService.rollbackPricingPolicy(
                policyCode, targetVersion, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policy rolled back successfully", rolledBack));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditRedemptionPricingPolicyDto>>> listPricingPolicies(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) RedeemableFeatureType featureType,
            @RequestParam(required = false) CreditPolicyStatus status,
            Authentication authentication
    ) {
        List<CreditRedemptionPricingPolicyDto> policies = pricingPolicyService.listPricingPolicies(
                companyId, featureType, status, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policies retrieved successfully", policies));
    }

    @GetMapping("/history/{policyCode}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditRedemptionPricingPolicyDto>>> getPolicyVersionHistory(
            @PathVariable String policyCode,
            Authentication authentication
    ) {
        List<CreditRedemptionPricingPolicyDto> history = pricingPolicyService.getPolicyVersionHistory(policyCode, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing policy version history retrieved successfully", history));
    }

    // -------------------------------------------------------------------------
    // 3. Authoritative Pricing Calculation & Module 64 Reservation Binding
    // -------------------------------------------------------------------------

    @PostMapping("/calculate-price")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditPricingDecisionDto>> calculateRedemptionPrice(
            @Valid @RequestBody CalculateCreditPriceRequest request,
            Authentication authentication
    ) {
        CreditPricingDecisionDto decision = pricingPolicyService.calculateRedemptionPrice(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit redemption pricing decision evaluated successfully", decision));
    }

    @GetMapping("/decisions/{decisionReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditPricingDecisionDto>> getPricingDecisionByReference(
            @PathVariable String decisionReference,
            Authentication authentication
    ) {
        CreditPricingDecisionDto decision = pricingPolicyService.getPricingDecisionByReference(decisionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit pricing decision retrieved successfully", decision));
    }

    @PostMapping("/decisions/reserve")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReservationDto>> reserveCreditsForPricingDecision(
            @Valid @RequestBody ReserveCreditsFromPricingDecisionRequest request,
            Authentication authentication
    ) {
        CreditReservationDto reservation = pricingPolicyService.reserveCreditsForPricingDecision(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Credits reserved from authoritative pricing decision successfully", reservation));
    }
}

