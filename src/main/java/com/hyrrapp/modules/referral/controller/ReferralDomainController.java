package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralRuleCategory;
import com.hyrrapp.modules.referral.model.RuleEnforcementLayer;
import com.hyrrapp.modules.referral.service.ReferralDomainValidationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller exposing Referral Domain Model metadata, 24-rule business catalogue,
 * policy boundaries, and domain invariant validation for HirrApp Module 02.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/domain", "/api/v1/admin/referral/domain"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'RECRUITER')")
public class ReferralDomainController {

    private final ReferralDomainValidationService domainValidationService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReferralDomainOverviewDto>> getDomainOverview() {
        log.debug("Fetching Referral domain model overview and boundaries");
        ReferralDomainOverviewDto overview = domainValidationService.getDomainOverview();
        return ResponseEntity.ok(ApiResponse.success("Referral domain overview retrieved successfully", overview));
    }

    @GetMapping("/concepts")
    public ResponseEntity<ApiResponse<List<ReferralDomainConceptDto>>> getDomainConcepts() {
        log.debug("Fetching Referral 8 core domain concepts");
        List<ReferralDomainConceptDto> concepts = domainValidationService.getDomainConcepts();
        return ResponseEntity.ok(ApiResponse.success("Referral domain concepts retrieved successfully", concepts));
    }

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<ReferralBusinessRuleDto>>> getBusinessRules(
            @RequestParam(required = false) ReferralRuleCategory category,
            @RequestParam(required = false) RuleEnforcementLayer layer) {
        log.debug("Fetching Referral business rules with category={}, layer={}", category, layer);
        List<ReferralBusinessRuleDto> rules = domainValidationService.getBusinessRules(category, layer);
        return ResponseEntity.ok(ApiResponse.success("Referral business rules retrieved successfully", rules));
    }

    @GetMapping("/rules/{ruleId}")
    public ResponseEntity<ApiResponse<ReferralBusinessRuleDto>> getBusinessRuleById(@PathVariable String ruleId) {
        log.debug("Fetching Referral business rule by id: {}", ruleId);
        ReferralBusinessRuleDto rule = domainValidationService.getBusinessRuleById(ruleId);
        if (rule == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("Business rule not found with id: " + ruleId));
        }
        return ResponseEntity.ok(ApiResponse.success("Business rule retrieved successfully", rule));
    }

    @GetMapping("/policies")
    public ResponseEntity<ApiResponse<List<ReferralPolicyBoundaryDto>>> getPolicyBoundaries() {
        log.debug("Fetching Referral policy and financial boundaries");
        List<ReferralPolicyBoundaryDto> boundaries = domainValidationService.getPolicyBoundaries();
        return ResponseEntity.ok(ApiResponse.success("Policy boundaries retrieved successfully", boundaries));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<ReferralDomainValidationResultDto>> validateDomainPayload(
            @Valid @RequestBody ReferralDomainValidationRequest request) {
        log.info("Validating referral domain payload for referrer={} candidate={} job={}",
                request.getReferrerUserId(), request.getCandidateUserId(), request.getJobId());
        ReferralDomainValidationResultDto result = domainValidationService.validateReferralDomainPayload(request);
        return ResponseEntity.ok(ApiResponse.success("Domain validation evaluated successfully", result));
    }
}

