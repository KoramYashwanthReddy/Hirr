package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import com.hyrrapp.modules.referral.credits.service.HirrCreditsDomainRuleService;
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
 * REST Controller exposing Module 56 Hirr Credits Domain Model, Reward Policies,
 * Redemption Pricing Policies, and Domain Rule Evaluators.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral-credits-domain")
@RequiredArgsConstructor
public class HirrCreditsDomainController {

    private final HirrCreditsDomainRuleService creditsDomainRuleService;

    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<HirrCreditsDomainOverviewDto>> getOverview() {
        HirrCreditsDomainOverviewDto overview = creditsDomainRuleService.getCreditsDomainOverview();
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits domain overview retrieved successfully", overview));
    }

    @GetMapping("/redemption-contracts")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<FeatureRedemptionContractSpec>>> getRedemptionContracts() {
        List<FeatureRedemptionContractSpec> contracts = creditsDomainRuleService.getFeatureRedemptionContracts();
        return ResponseEntity.ok(ApiResponse.success("Feature redemption contracts retrieved successfully", contracts));
    }

    @PostMapping("/reward-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRewardPolicyDto>> createRewardPolicy(
            @Valid @RequestBody CreateCreditRewardPolicyRequest request,
            Authentication authentication) {
        CreditRewardPolicyDto created = creditsDomainRuleService.createOrVersionRewardPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hirr Credits reward policy created successfully", created));
    }

    @PostMapping("/reward-policies/{policyId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRewardPolicyDto>> activateRewardPolicy(
            @PathVariable Long policyId,
            Authentication authentication) {
        CreditRewardPolicyDto activated = creditsDomainRuleService.activateRewardPolicy(policyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits reward policy activated successfully", activated));
    }

    @GetMapping("/reward-policies/company/{companyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<List<CreditRewardPolicyDto>>> listCompanyRewardPolicies(
            @PathVariable Long companyId,
            Authentication authentication) {
        List<CreditRewardPolicyDto> policies = creditsDomainRuleService.listCompanyRewardPolicies(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Company credit reward policies retrieved successfully", policies));
    }

    @PostMapping("/pricing-policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> createPricingPolicy(
            @Valid @RequestBody CreateCreditPricingPolicyRequest request,
            Authentication authentication) {
        CreditRedemptionPricingPolicyDto created = creditsDomainRuleService.createOrVersionPricingPolicy(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hirr Credits redemption pricing policy created successfully", created));
    }

    @PostMapping("/pricing-policies/{pricingPolicyId}/activate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> activatePricingPolicy(
            @PathVariable Long pricingPolicyId,
            Authentication authentication) {
        CreditRedemptionPricingPolicyDto activated = creditsDomainRuleService.activatePricingPolicy(pricingPolicyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Hirr Credits redemption pricing policy activated successfully", activated));
    }

    @GetMapping("/pricing-policies/active")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CreditRedemptionPricingPolicyDto>>> listActivePricingPolicies() {
        List<CreditRedemptionPricingPolicyDto> policies = creditsDomainRuleService.listActivePricingPolicies();
        return ResponseEntity.ok(ApiResponse.success("Active credit redemption pricing policies retrieved successfully", policies));
    }

    @PostMapping("/evaluate-eligibility")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<CreditRewardEligibilityDecisionDto>> evaluateRewardEligibility(
            @Valid @RequestBody EvaluateCreditRewardEligibilityRequest request,
            Authentication authentication) {
        CreditRewardEligibilityDecisionDto decision = creditsDomainRuleService.evaluateRewardEligibility(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Referral credit reward eligibility evaluated successfully", decision));
    }

    @PostMapping("/validate-transaction")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditTransactionValidationResultDto>> validateCreditTransaction(
            @Valid @RequestBody ValidateCreditTransactionRequest request,
            Authentication authentication) {
        CreditTransactionValidationResultDto result = creditsDomainRuleService.validateCreditTransaction(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit transaction invariants evaluated successfully", result));
    }

    @PostMapping("/evaluate-redemption")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditRedemptionEvaluationDto>> evaluateRedemption(
            @Valid @RequestBody EvaluateCreditRedemptionRequest request,
            Authentication authentication) {
        CreditRedemptionEvaluationDto evaluation = creditsDomainRuleService.evaluateRedemptionRules(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit redemption rules evaluated successfully", evaluation));
    }

    @PostMapping("/evaluate-reversal")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CreditReversalDecisionDto>> evaluateReversal(
            @Valid @RequestBody EvaluateCreditReversalRequest request,
            Authentication authentication) {
        CreditReversalDecisionDto decision = creditsDomainRuleService.evaluateReversalAndCompensation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit reward reversal policy evaluated successfully", decision));
    }
}

