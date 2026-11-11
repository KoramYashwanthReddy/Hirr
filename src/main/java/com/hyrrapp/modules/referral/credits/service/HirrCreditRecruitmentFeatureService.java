package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Authoritative service for Job Campaigns, Featured Listings & Recruitment Feature
 * Credit Consumption (Module 69).
 *
 * Coordinates:
 * - Company and job ownership authorization (Module 60 & CompanyMember boundaries)
 * - Job & referral campaign lifecycle eligibility checks
 * - Included subscription promotion slots & add-on entitlements (Modules 17, 18, 66, 67)
 * - Authoritative credit pricing and eligibility evaluation (Module 65)
 * - Credit reservation, consumption, release, and reversal recovery (Module 64 & 61)
 * - Featured job activation, duration extension, and campaign visibility boosts
 */
public interface HirrCreditRecruitmentFeatureService {

    /**
     * Lists eligible recruitment credit features for a company (and optional target job / campaign),
     * showing included entitlement availability, wallet balance, and Module 65 credit pricing.
     */
    List<EligibleRecruitmentCreditFeatureDto> listEligibleRecruitmentFeatures(
            Long companyId,
            Long targetJobId,
            Long targetCampaignId,
            Authentication authentication
    );

    /**
     * Previews a recruitment feature activation or credit consumption before reservation/deduction.
     */
    RecruitmentFeatureCreditPreviewDto previewRecruitmentFeatureRedemption(
            PreviewRecruitmentFeatureCreditRequest request,
            Authentication authentication
    );

    /**
     * Atomically coordinates included entitlement consumption or Hirr Credits reservation,
     * recruitment feature activation/extension, credit consumption, and failure rollback.
     */
    RecruitmentFeatureCreditResultDto redeemRecruitmentFeature(
            SubmitRecruitmentFeatureCreditRequest request,
            Authentication authentication
    );

    /**
     * Retrieves a recruitment feature credit redemption record by its reference.
     */
    RecruitmentFeatureCreditResultDto getRedemptionByReference(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Lists recruitment feature credit redemptions for a company (with optional job or campaign filter).
     */
    Page<RecruitmentFeatureCreditResultDto> listRedemptions(
            Long companyId,
            Long targetJobId,
            Long targetCampaignId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Deterministically retries or reconciles an in-flight or failed recruitment feature credit redemption.
     */
    RecruitmentFeatureCreditResultDto retryOrReconcileRedemption(
            String redemptionReference,
            Authentication authentication
    );

    /**
     * Cancels an in-flight or scheduled recruitment feature redemption and releases any held credit reservation.
     */
    RecruitmentFeatureCreditResultDto cancelRedemption(
            String redemptionReference,
            String reason,
            Authentication authentication
    );
}

