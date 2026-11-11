package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.EvaluateIdentityRequest;
import com.hyrrapp.modules.referral.dto.ReferralIdentityEvaluationDto;
import com.hyrrapp.modules.referral.dto.ReferralIdentityFindingDto;
import com.hyrrapp.modules.referral.dto.ReferralIdentitySummaryDto;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import com.hyrrapp.modules.referral.service.ReferralIdentityRelationshipService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for Module 20: Self-Referral Detection & Identity Relationship Validation.
 * Dual-mapped under /api/v1/referrals/... and /api/referrals/... for production and legacy paths.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ReferralIdentityRelationshipController {

    private final ReferralIdentityRelationshipService identityService;

    // =========================================================================
    // 1. EVALUATE IDENTITY RELATIONSHIP
    // =========================================================================

    @PostMapping({
            "/api/v1/referrals/{referralId}/identity-evaluations",
            "/api/referrals/{referralId}/identity-evaluations"
    })
    public ResponseEntity<ApiResponse<ReferralIdentityEvaluationDto>> evaluateIdentityRelationship(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) EvaluateIdentityRequest request) {

        log.info("REST: Triggering identity relationship evaluation for referral #{} (company: {})", referralId, companyId);
        ReferralIdentityEvaluationDto dto = identityService.evaluateIdentityRelationship(authentication, companyId, referralId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral identity relationship evaluation completed successfully.", dto));
    }

    // =========================================================================
    // 2. RETRIEVE LATEST IDENTITY EVALUATION
    // =========================================================================

    @GetMapping({
            "/api/v1/referrals/{referralId}/identity-evaluation",
            "/api/referrals/{referralId}/identity-evaluation"
    })
    public ResponseEntity<ApiResponse<ReferralIdentityEvaluationDto>> getLatestEvaluation(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST: Fetching latest identity evaluation for referral #{} (company: {})", referralId, companyId);
        ReferralIdentityEvaluationDto dto = identityService.getLatestEvaluation(authentication, companyId, referralId);
        return ResponseEntity.ok(ApiResponse.success("Latest identity evaluation retrieved successfully.", dto));
    }

    // =========================================================================
    // 3. RETRIEVE IDENTITY FINDINGS FOR REFERRAL
    // =========================================================================

    @GetMapping({
            "/api/v1/referrals/{referralId}/identity-findings",
            "/api/referrals/{referralId}/identity-findings"
    })
    public ResponseEntity<ApiResponse<Page<ReferralIdentityFindingDto>>> getIdentityFindings(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 10) Pageable pageable) {

        log.info("REST: Fetching identity findings for referral #{} (company: {})", referralId, companyId);
        Page<ReferralIdentityFindingDto> page = identityService.getIdentityFindings(authentication, companyId, referralId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Referral identity findings retrieved successfully.", page));
    }

    // =========================================================================
    // 4. ADMINISTRATIVE FINDINGS INSPECTION
    // =========================================================================

    @GetMapping({
            "/api/v1/admin/referral-identity/findings",
            "/api/admin/referral-identity/findings"
    })
    public ResponseEntity<ApiResponse<Page<ReferralIdentityFindingDto>>> getAdminIdentityFindings(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) IdentityRelationshipType relationshipType,
            @PageableDefault(size = 20) Pageable pageable) {

        log.info("REST: Admin fetching identity findings (company: {}, relationshipType: {})", companyId, relationshipType);
        Page<ReferralIdentityFindingDto> page = identityService.getAdminIdentityFindings(authentication, companyId, relationshipType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Administrative identity findings retrieved successfully.", page));
    }

    // =========================================================================
    // 5. COMPANY IDENTITY SUMMARY
    // =========================================================================

    @GetMapping({
            "/api/v1/referrals/identity/summary",
            "/api/referrals/identity/summary"
    })
    public ResponseEntity<ApiResponse<ReferralIdentitySummaryDto>> getCompanyIdentitySummary(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        log.info("REST: Fetching referral identity summary for company {}", companyId);
        ReferralIdentitySummaryDto summary = identityService.getCompanyIdentitySummary(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Referral identity summary retrieved successfully.", summary));
    }
}

