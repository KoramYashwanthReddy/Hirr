package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.service.ReferralBountyRuleService;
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
 * REST controller for Module 12: Referral Bounty Rules & Reward Eligibility Configuration.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals")
@RequiredArgsConstructor
public class ReferralBountyRuleController {

    private final ReferralBountyRuleService bountyRuleService;

    // --- Campaign-Scoped Bounty Rules Endpoints ---

    @GetMapping("/campaigns/{campaignId}/bounty-rules")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralBountyRuleDto>>> getRulesForCampaign(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) BountyRuleStatus status,
            Authentication authentication) {

        log.info("REST: Fetching bounty rules for campaign id={}, companyId={}, status={}", campaignId, companyId, status);
        List<ReferralBountyRuleDto> rules = bountyRuleService.getRulesForCampaign(
                authentication, companyId, campaignId, status);

        return ResponseEntity.ok(ApiResponse.success("Bounty rules retrieved successfully", rules));
    }

    @PostMapping("/campaigns/{campaignId}/bounty-rules")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> createRule(
            @PathVariable Long campaignId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CreateBountyRuleRequest request,
            Authentication authentication) {

        log.info("REST: Creating bounty rule '{}' for campaign id={}, companyId={}", request.getRuleName(), campaignId, companyId);
        ReferralBountyRuleDto created = bountyRuleService.createRule(
                authentication, companyId, campaignId, request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bounty rule created successfully", created));
    }

    // --- Specific Bounty Rule Lifecycle Endpoints ---

    @GetMapping("/bounty-rules/{ruleId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> getRuleById(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching bounty rule id={}, companyId={}", ruleId, companyId);
        ReferralBountyRuleDto rule = bountyRuleService.getRuleById(authentication, companyId, ruleId);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule retrieved successfully", rule));
    }

    @PutMapping("/bounty-rules/{ruleId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> updateRule(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody UpdateBountyRuleRequest request,
            Authentication authentication) {

        log.info("REST: Updating bounty rule id={}, companyId={}", ruleId, companyId);
        ReferralBountyRuleDto updated = bountyRuleService.updateRule(
                authentication, companyId, ruleId, request);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule updated successfully", updated));
    }

    @PostMapping("/bounty-rules/{ruleId}/activate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> activateRule(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Activating bounty rule id={}, companyId={}", ruleId, companyId);
        ReferralBountyRuleDto activated = bountyRuleService.activateRule(authentication, companyId, ruleId);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule activated successfully", activated));
    }

    @PostMapping("/bounty-rules/{ruleId}/deactivate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> deactivateRule(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Deactivating bounty rule id={}, companyId={}", ruleId, companyId);
        ReferralBountyRuleDto deactivated = bountyRuleService.deactivateRule(authentication, companyId, ruleId);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule deactivated successfully", deactivated));
    }

    @PostMapping("/bounty-rules/{ruleId}/archive")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralBountyRuleDto>> archiveRule(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Archiving bounty rule id={}, companyId={}", ruleId, companyId);
        ReferralBountyRuleDto archived = bountyRuleService.archiveRule(authentication, companyId, ruleId);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule archived successfully", archived));
    }

    @GetMapping("/bounty-rules/{ruleId}/versions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralBountyRuleVersionDto>>> getRuleVersions(
            @PathVariable Long ruleId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching versions for bounty rule id={}, companyId={}", ruleId, companyId);
        List<ReferralBountyRuleVersionDto> versions = bountyRuleService.getRuleVersions(
                authentication, companyId, ruleId);

        return ResponseEntity.ok(ApiResponse.success("Bounty rule version history retrieved successfully", versions));
    }

    // --- Reward Evaluation Endpoints ---

    @PostMapping("/bounty-evaluations/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralRewardEvaluationResultDto>> evaluateReferralReward(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ReferralRewardEvaluationRequest request,
            Authentication authentication) {

        log.info("REST: Evaluating reward eligibility for referral id={}, milestone={}, companyId={}",
                request.getReferralId(), request.getMilestone(), companyId);
        ReferralRewardEvaluationResultDto result = bountyRuleService.evaluateReferralReward(
                authentication, companyId, request);

        return ResponseEntity.ok(ApiResponse.success("Referral reward eligibility evaluated successfully", result));
    }

    @GetMapping("/bounty-evaluations/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralRewardEvaluationResultDto>>> getEvaluationHistory(
            @RequestParam Long referralId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {

        log.info("REST: Fetching evaluation history for referral id={}, companyId={}", referralId, companyId);
        List<ReferralRewardEvaluationResultDto> history = bountyRuleService.getEvaluationHistory(
                authentication, companyId, referralId);

        return ResponseEntity.ok(ApiResponse.success("Reward evaluation history retrieved successfully", history));
    }
}

