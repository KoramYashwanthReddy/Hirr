package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRecruitmentFeatureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller for Job Campaigns, Featured Listings & Recruitment Feature
 * Credit Consumption (Module 69).
 */
@RestController
@RequestMapping("/api/v1/credit-recruitment-features")
@RequiredArgsConstructor
public class HirrCreditRecruitmentFeatureController {

    private final HirrCreditRecruitmentFeatureService recruitmentFeatureService;

    /**
     * Lists eligible recruitment credit features for a company (and optional target job / campaign).
     */
    @GetMapping("/eligible")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<EligibleRecruitmentCreditFeatureDto>>> listEligibleFeatures(
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "targetJobId", required = false) Long targetJobId,
            @RequestParam(name = "targetCampaignId", required = false) Long targetCampaignId,
            Authentication authentication
    ) {
        List<EligibleRecruitmentCreditFeatureDto> features = recruitmentFeatureService
                .listEligibleRecruitmentFeatures(companyId, targetJobId, targetCampaignId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Eligible recruitment credit features retrieved", features));
    }

    /**
     * Previews a recruitment feature credit redemption or included entitlement activation.
     */
    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentFeatureCreditPreviewDto>> previewRedemption(
            @RequestBody PreviewRecruitmentFeatureCreditRequest request,
            Authentication authentication
    ) {
        RecruitmentFeatureCreditPreviewDto preview = recruitmentFeatureService
                .previewRecruitmentFeatureRedemption(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature credit preview calculated", preview));
    }

    /**
     * Executes a recruitment feature activation or extension using included entitlements or Hirr Credits.
     */
    @PostMapping("/redeem")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentFeatureCreditResultDto>> redeemFeature(
            @Valid @RequestBody SubmitRecruitmentFeatureCreditRequest request,
            Authentication authentication
    ) {
        RecruitmentFeatureCreditResultDto result = recruitmentFeatureService
                .redeemRecruitmentFeature(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature operation processed", result));
    }

    /**
     * Retrieves a specific recruitment feature credit redemption by its reference.
     */
    @GetMapping("/redemptions/{redemptionReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentFeatureCreditResultDto>> getRedemption(
            @PathVariable("redemptionReference") String redemptionReference,
            Authentication authentication
    ) {
        RecruitmentFeatureCreditResultDto result = recruitmentFeatureService
                .getRedemptionByReference(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature redemption retrieved", result));
    }

    /**
     * Lists recruitment feature credit redemptions for a company or individual poster.
     */
    @GetMapping("/redemptions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<RecruitmentFeatureCreditResultDto>>> listRedemptions(
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "targetJobId", required = false) Long targetJobId,
            @RequestParam(name = "targetCampaignId", required = false) Long targetCampaignId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            Authentication authentication
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<RecruitmentFeatureCreditResultDto> results = recruitmentFeatureService
                .listRedemptions(companyId, targetJobId, targetCampaignId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature redemptions retrieved", results));
    }

    /**
     * Retries or reconciles an in-flight or failed recruitment feature credit redemption.
     */
    @PostMapping("/redemptions/{redemptionReference}/reconcile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentFeatureCreditResultDto>> reconcileRedemption(
            @PathVariable("redemptionReference") String redemptionReference,
            Authentication authentication
    ) {
        RecruitmentFeatureCreditResultDto result = recruitmentFeatureService
                .retryOrReconcileRedemption(redemptionReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature redemption reconciled", result));
    }

    /**
     * Cancels an in-flight or scheduled recruitment feature redemption and releases any held credit reservation.
     */
    @PostMapping("/redemptions/{redemptionReference}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruitmentFeatureCreditResultDto>> cancelRedemption(
            @PathVariable("redemptionReference") String redemptionReference,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication
    ) {
        String reason = body != null ? body.get("reason") : "Cancelled by user";
        RecruitmentFeatureCreditResultDto result = recruitmentFeatureService
                .cancelRedemption(redemptionReference, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recruitment feature redemption cancelled", result));
    }
}

