package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.RiskRuleCategory;
import com.hyrrapp.modules.referral.service.ReferralRiskAssessmentService;
import jakarta.validation.Valid;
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

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralRiskAssessmentController {

    private final ReferralRiskAssessmentService riskService;

    // =========================================================================
    // 1. RISK ASSESSMENTS
    // =========================================================================

    @PostMapping({
            "/api/v1/referrals/{referralId}/risk-assessments",
            "/api/referrals/{referralId}/risk-assessments"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<ReferralRiskAssessmentDto>> assessReferralRisk(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) AssessReferralRiskRequest request) {

        log.info("REST: Triggering risk assessment for referral #{} (company: {})", referralId, companyId);
        ReferralRiskAssessmentDto dto = riskService.assessReferralRisk(authentication, companyId, referralId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Referral risk assessment completed successfully.", dto));
    }

    @GetMapping({
            "/api/v1/referrals/{referralId}/risk-assessments/latest",
            "/api/referrals/{referralId}/risk-assessments/latest"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<ReferralRiskAssessmentDto>> getLatestAssessment(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST: Fetching latest risk assessment for referral #{} (company: {})", referralId, companyId);
        ReferralRiskAssessmentDto dto = riskService.getLatestAssessment(authentication, companyId, referralId);
        return ResponseEntity.ok(ApiResponse.success("Latest risk assessment retrieved successfully.", dto));
    }

    @GetMapping({
            "/api/v1/referrals/{referralId}/risk-assessments",
            "/api/referrals/{referralId}/risk-assessments"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<Page<ReferralRiskAssessmentDto>>> getAssessmentHistory(
            Authentication authentication,
            @PathVariable Long referralId,
            @RequestParam(required = false) Long companyId,
            @PageableDefault(size = 10) Pageable pageable) {

        log.info("REST: Fetching risk assessment history for referral #{} (company: {})", referralId, companyId);
        Page<ReferralRiskAssessmentDto> page = riskService.getAssessmentHistory(authentication, companyId, referralId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Risk assessment history retrieved successfully.", page));
    }

    @GetMapping({
            "/api/v1/referral-risk-assessments/{assessmentId}",
            "/api/referral-risk-assessments/{assessmentId}"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<ReferralRiskAssessmentDto>> getAssessmentDetails(
            Authentication authentication,
            @PathVariable Long assessmentId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST: Fetching risk assessment details for #{} (company: {})", assessmentId, companyId);
        ReferralRiskAssessmentDto dto = riskService.getAssessmentDetails(authentication, companyId, assessmentId);
        return ResponseEntity.ok(ApiResponse.success("Risk assessment details retrieved successfully.", dto));
    }

    // =========================================================================
    // 2. COMPANY RISK SUMMARY
    // =========================================================================

    @GetMapping({
            "/api/v1/companies/{companyId}/referral-risk/summary",
            "/api/companies/{companyId}/referral-risk/summary"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<ApiResponse<ReferralRiskSummaryDto>> getCompanyRiskSummary(
            Authentication authentication,
            @PathVariable Long companyId) {

        log.info("REST: Fetching company #{} referral risk summary", companyId);
        ReferralRiskSummaryDto dto = riskService.getCompanyRiskSummary(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company referral risk summary retrieved successfully.", dto));
    }

    // =========================================================================
    // 3. RISK RULES (ADMIN)
    // =========================================================================

    @GetMapping({
            "/api/v1/admin/referral-risk/rules",
            "/api/admin/referral-risk/rules"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<ReferralRiskRuleDto>>> getRiskRules(
            Authentication authentication,
            @RequestParam(required = false) RiskRuleCategory category,
            @RequestParam(required = false) Boolean enabledOnly) {

        log.info("REST: Fetching risk rules (category: {}, enabledOnly: {})", category, enabledOnly);
        List<ReferralRiskRuleDto> rules = riskService.getRiskRules(authentication, category, enabledOnly);
        return ResponseEntity.ok(ApiResponse.success("Risk rules retrieved successfully.", rules));
    }

    @PutMapping({
            "/api/v1/admin/referral-risk/rules/{ruleId}",
            "/api/admin/referral-risk/rules/{ruleId}"
    })
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<ReferralRiskRuleDto>> updateRiskRule(
            Authentication authentication,
            @PathVariable Long ruleId,
            @Valid @RequestBody UpdateRiskRuleRequest request) {

        log.info("REST: Updating risk rule #{}", ruleId);
        ReferralRiskRuleDto dto = riskService.updateRiskRule(authentication, ruleId, request);
        return ResponseEntity.ok(ApiResponse.success("Risk rule updated successfully.", dto));
    }
}
