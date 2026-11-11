package com.hyrrapp.modules.referral.tax.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.referral.tax.dto.*;
import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import com.hyrrapp.modules.referral.tax.service.ReferralTaxComplianceService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral-tax")
@RequiredArgsConstructor
public class ReferralTaxComplianceController {

    private final ReferralTaxComplianceService taxComplianceService;
    private final UserRepository userRepository;

    // ── Policy Management Endpoints ──

    @PostMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> createPolicy(
            @PathVariable Long companyId,
            @Valid @RequestBody CreateTaxPolicyRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TaxPolicyDto policy = taxComplianceService.createDraftPolicy(companyId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Draft tax policy created successfully", policy));
    }

    @PutMapping("/policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> updatePolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            @Valid @RequestBody UpdateTaxPolicyRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TaxPolicyDto policy = taxComplianceService.updateDraftPolicy(companyId, policyId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy updated successfully", policy));
    }

    @PostMapping("/policies/{policyId}/submit-review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> submitPolicyForReview(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TaxPolicyDto policy = taxComplianceService.submitPolicyForReview(companyId, policyId, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy submitted for review", policy));
    }

    @PostMapping("/policies/{policyId}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> approvePolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TaxPolicyDto policy = taxComplianceService.approvePolicy(companyId, policyId, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy approved", policy));
    }

    @PostMapping("/policies/{policyId}/publish")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> publishPolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        TaxPolicyDto policy = taxComplianceService.publishPolicy(companyId, policyId, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy published and activated", policy));
    }

    @PostMapping("/policies/{policyId}/suspend")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> suspendPolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        String reason = body != null ? body.get("reason") : "Administrative suspension";
        TaxPolicyDto policy = taxComplianceService.suspendPolicy(companyId, policyId, reason, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy suspended", policy));
    }

    @PostMapping("/policies/{policyId}/retire")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> retirePolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        String reason = body != null ? body.get("reason") : "Administrative retirement";
        TaxPolicyDto policy = taxComplianceService.retirePolicy(companyId, policyId, reason, actorId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy retired", policy));
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TaxPolicyDto>> getPolicy(
            @PathVariable Long companyId,
            @PathVariable Long policyId) {

        TaxPolicyDto policy = taxComplianceService.getPolicyById(companyId, policyId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy retrieved", policy));
    }

    @GetMapping("/policies/{policyId}/versions")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<TaxPolicyVersionDto>>> getPolicyVersions(
            @PathVariable Long companyId,
            @PathVariable Long policyId) {

        List<TaxPolicyVersionDto> versions = taxComplianceService.getPolicyVersions(companyId, policyId);
        return ResponseEntity.ok(ApiResponse.success("Tax policy versions retrieved", versions));
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<PageResponse<TaxPolicyDto>>> getPolicies(
            @PathVariable Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<TaxPolicyDto> policyPage = taxComplianceService.getPolicies(companyId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Tax policies retrieved", PageResponse.of(policyPage)));
    }

    // ── Recipient Tax Profile Endpoints ──

    @GetMapping("/recipient-profiles/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<RecipientTaxProfileDto>> getRecipientProfile(
            @PathVariable Long companyId,
            @PathVariable Long userId) {

        RecipientTaxProfileDto profile = taxComplianceService.getRecipientTaxProfile(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Recipient tax profile retrieved", profile));
    }

    @PutMapping("/recipient-profiles/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER', 'CANDIDATE')")
    public ResponseEntity<ApiResponse<RecipientTaxProfileDto>> updateRecipientProfile(
            @PathVariable Long companyId,
            @PathVariable Long userId,
            @Valid @RequestBody UpdateRecipientTaxProfileRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        RecipientTaxProfileDto profile = taxComplianceService.updateRecipientTaxProfile(companyId, userId, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Recipient tax profile updated", profile));
    }

    @PostMapping("/recipient-profiles/{userId}/verify-documentation")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RecipientTaxProfileDto>> verifyRecipientDocumentation(
            @PathVariable Long companyId,
            @PathVariable Long userId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        String notes = body != null ? body.get("notes") : "Documentation verified";
        RecipientTaxProfileDto profile = taxComplianceService.verifyRecipientTaxDocumentation(companyId, userId, actorId, notes);
        return ResponseEntity.ok(ApiResponse.success("Recipient tax documentation verified", profile));
    }

    // ── Classification & Clearance Endpoints ──

    @PostMapping("/classifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RewardTaxClassificationDto>> classifyReward(
            @PathVariable Long companyId,
            @Valid @RequestBody ClassifyRewardTaxRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        request.setCompanyId(companyId);
        RewardTaxClassificationDto classification = taxComplianceService.classifyRewardTax(request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Reward classified for tax compliance", classification));
    }

    @GetMapping("/classifications/{reference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RewardTaxClassificationDto>> getClassificationByReference(
            @PathVariable Long companyId,
            @PathVariable String reference) {

        RewardTaxClassificationDto classification = taxComplianceService.getClassificationByReference(companyId, reference);
        return ResponseEntity.ok(ApiResponse.success("Reward tax classification retrieved", classification));
    }

    @GetMapping("/classifications/by-reward/{rewardObligationReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RewardTaxClassificationDto>> getClassificationByReward(
            @PathVariable Long companyId,
            @PathVariable String rewardObligationReference) {

        RewardTaxClassificationDto classification = taxComplianceService.getClassificationByRewardObligation(companyId, rewardObligationReference);
        return ResponseEntity.ok(ApiResponse.success("Reward tax classification retrieved", classification));
    }

    @PostMapping("/classifications/{reference}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<RewardTaxClassificationDto>> reviewClassification(
            @PathVariable Long companyId,
            @PathVariable String reference,
            @Valid @RequestBody ReviewTaxClassificationRequest request,
            Authentication authentication) {

        Long actorId = resolveUserId(authentication);
        RewardTaxClassificationDto classification = taxComplianceService.reviewTaxClassification(companyId, reference, request, actorId);
        return ResponseEntity.ok(ApiResponse.success("Reward tax classification reviewed", classification));
    }

    @GetMapping("/classifications/clearance/{rewardObligationReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<ComplianceClearanceDto>> verifyClearance(
            @PathVariable Long companyId,
            @PathVariable String rewardObligationReference) {

        ComplianceClearanceDto clearance = taxComplianceService.verifyComplianceClearance(companyId, rewardObligationReference);
        return ResponseEntity.ok(ApiResponse.success("Reward compliance clearance status evaluated", clearance));
    }

    @GetMapping("/classifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<RewardTaxClassificationDto>>> getClassifications(
            @PathVariable Long companyId,
            @RequestParam(required = false) TaxClassificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        Page<RewardTaxClassificationDto> classificationPage = taxComplianceService.getClassifications(companyId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Reward tax classifications retrieved", PageResponse.of(classificationPage)));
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

