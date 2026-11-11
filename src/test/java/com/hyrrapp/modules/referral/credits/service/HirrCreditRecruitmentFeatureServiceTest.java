package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.dto.JobPromotionEligibilityDto;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.jobs.service.JobPromotionService;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRecruitmentFeatureRedemptionEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRecruitmentFeatureRedemptionRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRecruitmentFeatureServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignJobRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditRecruitmentFeatureServiceTest {

    @Mock
    private HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;
    @Mock
    private HirrCreditPricingPolicyService pricingPolicyService;
    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobPromotionRepository jobPromotionRepository;
    @Mock
    private JobPromotionService jobPromotionService;
    @Mock
    private ReferralCampaignRepository referralCampaignRepository;
    @Mock
    private ReferralCampaignJobRepository referralCampaignJobRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private BillingAccountRepository billingAccountRepository;

    @InjectMocks
    private HirrCreditRecruitmentFeatureServiceImpl service;

    private UserPrincipal companyOwnerPrincipal;
    private Authentication auth;
    private Long companyId = 500L;
    private Long jobId = 1001L;
    private Long campaignId = 2001L;
    private JobPosting activeCompanyJob;
    private ReferralCampaignEntity activeCampaign;
    private HirrCreditAccountPositionEntity companyWallet;

    @BeforeEach
    void setUp() {
        companyOwnerPrincipal = new UserPrincipal(
                77L, "owner@acme.com", "owner@acme.com", "pwd", "Acme Owner", Role.COMPANY_ADMIN, true, Collections.emptyList()
        );
        auth = new UsernamePasswordAuthenticationToken(companyOwnerPrincipal, null, Collections.emptyList());

        CompanyMember activeMember = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(companyOwnerPrincipal.getId())
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, companyOwnerPrincipal.getId()))
                .thenReturn(Optional.of(activeMember));

        activeCompanyJob = JobPosting.builder()
                .id(jobId)
                .companyId(companyId)
                .title("Principal Distributed Systems Engineer")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .isFeatured(false)
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();

        activeCampaign = ReferralCampaignEntity.builder()
                .id(campaignId)
                .companyId(companyId)
                .campaignCode("CAMP-ACME-2026")
                .name("Q4 Engineering Hiring Blitz")
                .status(ReferralCampaignStatus.ACTIVE)
                .promotedBoostActive(false)
                .promotionPriorityScore(0)
                .startDate(LocalDateTime.now().minusDays(2))
                .endDate(LocalDateTime.now().plusDays(45))
                .build();

        companyWallet = HirrCreditAccountPositionEntity.builder()
                .id(900L)
                .accountReference("HCW-COMP-500")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .frozenForFraud(false)
                .availableCredits(new BigDecimal("450.00"))
                .reservedCredits(BigDecimal.ZERO)
                .build();

        lenient().when(recruitmentRedemptionRepository.save(any(HirrCreditRecruitmentFeatureRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditRecruitmentFeatureRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(300L);
                    return e;
                });
        lenient().when(recruitmentRedemptionRepository.saveAndFlush(any(HirrCreditRecruitmentFeatureRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditRecruitmentFeatureRedemptionEntity e = inv.getArgument(0);
                    if (e.getId() == null) e.setId(300L);
                    return e;
                });
        lenient().when(jobPromotionRepository.save(any(JobPromotion.class)))
                .thenAnswer(inv -> {
                    JobPromotion p = inv.getArgument(0);
                    if (p.getId() == null) p.setId(880L);
                    return p;
                });
    }

    @Test
    @DisplayName("1. Preview & execute Featured Job Listing using included subscription promotion slot (0 credits deducted)")
    void testIncludedSubscriptionSlotFeaturedJobActivation() {
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());

        JobPromotionEligibilityDto subElig = JobPromotionEligibilityDto.builder()
                .jobId(jobId)
                .eligible(true)
                .maxPromotionsAllowed(3)
                .remainingPromotionSlots(2)
                .maxDurationDays(30)
                .build();
        when(jobPromotionService.checkEligibility(eq(jobId), isNull(), eq(companyId), anyString())).thenReturn(subElig);
        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        PreviewRecruitmentFeatureCreditRequest previewReq = PreviewRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .build();

        RecruitmentFeatureCreditPreviewDto preview = service.previewRecruitmentFeatureRedemption(previewReq, auth);
        assertTrue(preview.isEligible());
        assertEquals(RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT, preview.getBillingMode());
        assertTrue(preview.isIncludedInSubscriptionEntitlement());
        assertFalse(preview.isRequiresCreditPayment());
        assertEquals(new BigDecimal("0.00"), preview.getCreditsRequired());

        SubmitRecruitmentFeatureCreditRequest submitReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-sub-slot-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(submitReq, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureBillingMode.INCLUDED_SUBSCRIPTION_ENTITLEMENT, result.getBillingMode());
        assertEquals(RecruitmentFeatureActivationStatus.ACTIVE, result.getActivationStatus());
        assertEquals(new BigDecimal("0.00"), result.getCreditsConsumed());
        assertTrue(activeCompanyJob.getIsFeatured());
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("2. Execute Featured Job Listing using active Add-On Entitlement when subscription slots are exhausted")
    void testAddonCoveredFeaturedJobActivation() {
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());

        JobPromotionEligibilityDto exhaustedSub = JobPromotionEligibilityDto.builder()
                .jobId(jobId)
                .eligible(false)
                .maxPromotionsAllowed(1)
                .remainingPromotionSlots(0)
                .build();
        when(jobPromotionService.checkEligibility(eq(jobId), isNull(), eq(companyId), anyString())).thenReturn(exhaustedSub);

        AddonPurchaseEntity addonPurchase = AddonPurchaseEntity.builder()
                .id(410L)
                .accountId(companyId)
                .audience(com.hyrrapp.modules.billing.entity.PlanAudience.COMPANY)
                .billingAccountId(65L)
                .addonCode("COMPANY_FEATURED_JOB_PACK_5")
                .purchaseStatus("ACTIVE")
                .remainingCredits(3)
                .expiresAt(LocalDateTime.now().plusDays(20))
                .build();
        when(addonPurchaseRepository.findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(
                companyId, com.hyrrapp.modules.billing.entity.PlanAudience.COMPANY, 0))
                .thenReturn(List.of(addonPurchase));
        when(addonPurchaseRepository.save(any(AddonPurchaseEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitRecruitmentFeatureCreditRequest submitReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-addon-feat-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(submitReq, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureBillingMode.INCLUDED_ADDON_ENTITLEMENT, result.getBillingMode());
        assertEquals(2, addonPurchase.getRemainingCredits());
        assertTrue(activeCompanyJob.getIsFeatured());
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("3. Credit-paid Featured Job Listing reserves credits, activates promotion, and consumes reservation")
    void testCreditPaidFeaturedJobRedemptionSuccess() {
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));
        when(accountPositionRepository.findById(companyWallet.getId())).thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-FEAT-101")
                .policyCode("POL-FEATURED-JOB-14D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("120.00"))
                .discountCreditAmount(new BigDecimal("20.00"))
                .totalCreditRequirement(new BigDecimal("100.00"))
                .entitlementDurationDays(14)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(CalculateCreditPriceRequest.class), eq(auth)))
                .thenReturn(decision);

        CreditReservationDto reservation = CreditReservationDto.builder()
                .id(701L)
                .reservationReference("CRES-FEAT-701")
                .reservedCreditAmount(new BigDecimal("100.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(ReserveCreditsFromPricingDecisionRequest.class), eq(auth)))
                .thenReturn(reservation);

        CreditConsumptionResultDto consumption = CreditConsumptionResultDto.builder()
                .reservationReference("CRES-FEAT-701")
                .consumedCreditAmount(new BigDecimal("100.00"))
                .consumptionLedgerTxReference("CTX-FEAT-9001")
                .build();
        when(reservationService.consumeReservation(any(ConsumeCreditReservationRequest.class), eq(auth)))
                .thenReturn(consumption);

        SubmitRecruitmentFeatureCreditRequest submitReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .payWithCredits(true)
                .clientAssertedCredits(new BigDecimal("100.00"))
                .idempotencyKey("idem-credit-feat-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(submitReq, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureBillingMode.CREDIT_PAID, result.getBillingMode());
        assertEquals(RecruitmentFeatureActivationStatus.ACTIVE, result.getActivationStatus());
        assertEquals(new BigDecimal("100.00"), result.getCreditsConsumed());
        assertEquals("CRES-FEAT-701", result.getReservationReference());
        assertEquals("CTX-FEAT-9001", result.getConsumptionLedgerTxRef());
        assertTrue(activeCompanyJob.getIsFeatured());
        assertEquals("FEATURED", activeCompanyJob.getPromotionTier());
    }

    @Test
    @DisplayName("4. Extend Featured Job Duration extends active promotion expiration date using Hirr Credits")
    void testExtendFeaturedJobDurationWithCredits() {
        LocalDateTime initialExpiry = LocalDateTime.now().plusDays(5);
        activeCompanyJob.setIsFeatured(true);
        activeCompanyJob.setPromotionTier("FEATURED");
        activeCompanyJob.setPromotionExpiresAt(initialExpiry);

        JobPromotion existingPromo = JobPromotion.builder()
                .id(555L)
                .jobId(jobId)
                .companyId(companyId)
                .promotionTier(JobPromotionTier.FEATURED)
                .status(JobPromotionStatus.ACTIVE)
                .expiresAt(initialExpiry)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE))
                .thenReturn(Optional.of(existingPromo));
        when(jobPromotionRepository.findById(555L)).thenReturn(Optional.of(existingPromo));
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-EXT-102")
                .policyCode("POL-FEATURED-EXT-7D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_EXTENSION_7D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("60.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("60.00"))
                .entitlementDurationDays(7)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(auth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(702L)
                        .reservationReference("CRES-EXT-702")
                        .reservedCreditAmount(new BigDecimal("60.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());
        when(reservationService.consumeReservation(any(), eq(auth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("CRES-EXT-702")
                        .consumedCreditAmount(new BigDecimal("60.00"))
                        .consumptionLedgerTxReference("CTX-EXT-9002")
                        .build());

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("EXTEND_FEATURED_JOB_DURATION")
                .idempotencyKey("idem-ext-feat-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(req, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureActivationStatus.EXTENDED, result.getActivationStatus());
        assertTrue(result.isExtensionApplied());
        assertEquals(initialExpiry, result.getPreviousExpiresAt());
        assertEquals(initialExpiry.plusDays(7), existingPromo.getExpiresAt());
        assertEquals(initialExpiry.plusDays(7), activeCompanyJob.getPromotionExpiresAt());
    }

    @Test
    @DisplayName("5. Duplicate Featured Job activation without extension flag is rejected before reserving credits")
    void testDuplicateActiveFeaturedJobRejectedWhenExtensionNotAllowed() {
        JobPromotion existingPromo = JobPromotion.builder()
                .id(555L)
                .jobId(jobId)
                .companyId(companyId)
                .promotionTier(JobPromotionTier.FEATURED)
                .status(JobPromotionStatus.ACTIVE)
                .expiresAt(LocalDateTime.now().plusDays(10))
                .build();

        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE))
                .thenReturn(Optional.of(existingPromo));

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .allowExtensionIfAlreadyFeatured(false)
                .idempotencyKey("idem-dup-feat-1")
                .build();

        ReferralDomainException ex = assertThrows(ReferralDomainException.class,
                () -> service.redeemRecruitmentFeature(req, auth));
        assertTrue(ex.getMessage().contains("ERR_JOB_ALREADY_FEATURED"));
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("6. Credit-paid Recruitment Campaign Visibility Boost activates campaign boost and priority score")
    void testRecruitmentCampaignVisibilityBoostWithCredits() {
        when(referralCampaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-CAMP-103")
                .policyCode("POL-CAMPAIGN-BOOST-30D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.RECRUITMENT_CAMPAIGN_PROMOTION)
                .featureCode("RECRUITMENT_CAMPAIGN_BOOST_30D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("200.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("200.00"))
                .entitlementDurationDays(30)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(auth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(703L)
                        .reservationReference("CRES-CAMP-703")
                        .reservedCreditAmount(new BigDecimal("200.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());
        when(reservationService.consumeReservation(any(), eq(auth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("CRES-CAMP-703")
                        .consumedCreditAmount(new BigDecimal("200.00"))
                        .consumptionLedgerTxReference("CTX-CAMP-9003")
                        .build());

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetCampaignId(campaignId)
                .operationType("RECRUITMENT_CAMPAIGN_VISIBILITY_BOOST")
                .idempotencyKey("idem-camp-boost-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(req, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureActivationStatus.ACTIVE, result.getActivationStatus());
        assertTrue(activeCampaign.getPromotedBoostActive());
        assertEquals(100, activeCampaign.getPromotionPriorityScore());
        assertNotNull(activeCampaign.getPromotionExpiresAt());
    }

    @Test
    @DisplayName("7. Credit-paid Campaign Job Priority Boost increments ReferralCampaignJob displayPriority")
    void testCampaignJobPriorityBoostWithCredits() {
        ReferralCampaignJobEntity assoc = ReferralCampaignJobEntity.builder()
                .id(610L)
                .campaignId(campaignId)
                .jobId(jobId)
                .companyId(companyId)
                .status(ReferralCampaignJobStatus.ACTIVE)
                .displayPriority(10)
                .build();

        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(referralCampaignRepository.findById(campaignId)).thenReturn(Optional.of(activeCampaign));
        when(referralCampaignJobRepository.findByCompanyIdAndCampaignIdAndJobId(companyId, campaignId, jobId))
                .thenReturn(Optional.of(assoc));
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-CJ-104")
                .policyCode("POL-CAMP-JOB-BOOST-14D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.JOB_CAMPAIGN_FEATURE)
                .featureCode("CAMPAIGN_JOB_PRIORITY_BOOST_14D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("75.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("75.00"))
                .entitlementDurationDays(14)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(auth)))
                .thenReturn(CreditReservationDto.builder()
                        .id(704L)
                        .reservationReference("CRES-CJ-704")
                        .reservedCreditAmount(new BigDecimal("75.00"))
                        .reservationState(CreditReservationState.RESERVED)
                        .build());
        when(reservationService.consumeReservation(any(), eq(auth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("CRES-CJ-704")
                        .consumedCreditAmount(new BigDecimal("75.00"))
                        .consumptionLedgerTxReference("CTX-CJ-9004")
                        .build());

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetCampaignId(campaignId)
                .targetJobId(jobId)
                .operationType("CAMPAIGN_JOB_PRIORITY_BOOST")
                .idempotencyKey("idem-cj-boost-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(req, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.COMPLETED, result.getRedemptionStatus());
        assertEquals(60, assoc.getDisplayPriority());
        assertNotNull(assoc.getBoostExpiresAt());
    }

    @Test
    @DisplayName("8. Feature activation failure immediately releases credit reservation and leaves zero consumed credits")
    void testActivationFailureReleasesCreditReservation() {
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-FAIL-105")
                .policyCode("POL-FEATURED-JOB-14D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("100.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("100.00"))
                .entitlementDurationDays(14)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        CreditReservationDto reservation = CreditReservationDto.builder()
                .id(705L)
                .reservationReference("CRES-FAIL-705")
                .reservedCreditAmount(new BigDecimal("100.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(auth))).thenReturn(reservation);
        when(reservationService.getReservationByReference("CRES-FAIL-705", auth)).thenReturn(reservation);

        // Simulate failure when saving JobPromotion
        when(jobPromotionRepository.save(any(JobPromotion.class)))
                .thenThrow(new RuntimeException("Simulated DB failure on job_promotions insert"));

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .payWithCredits(true)
                .idempotencyKey("idem-act-fail-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(req, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.FAILED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureActivationStatus.FAILED, result.getActivationStatus());
        assertEquals(new BigDecimal("0.00"), result.getCreditsConsumed());
        assertFalse(activeCompanyJob.getIsFeatured());
        verify(reservationService, times(1)).releaseReservation(any(ReleaseCreditReservationRequest.class), eq(auth));
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("9. Credit consumption failure after feature activation rolls back JobPromotion and releases reservation")
    void testConsumptionFailureRollsBackActivatedFeature() {
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        JobPromotion savedPromo = JobPromotion.builder()
                .id(889L)
                .jobId(jobId)
                .companyId(companyId)
                .promotionTier(JobPromotionTier.FEATURED)
                .status(JobPromotionStatus.ACTIVE)
                .build();
        when(jobPromotionRepository.save(any(JobPromotion.class))).thenReturn(savedPromo);
        when(jobPromotionRepository.findById(889L)).thenReturn(Optional.of(savedPromo));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-CFAIL-106")
                .policyCode("POL-FEATURED-JOB-14D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("100.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("100.00"))
                .entitlementDurationDays(14)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        CreditReservationDto reservation = CreditReservationDto.builder()
                .id(706L)
                .reservationReference("CRES-CFAIL-706")
                .reservedCreditAmount(new BigDecimal("100.00"))
                .reservationState(CreditReservationState.RESERVED)
                .build();
        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(auth))).thenReturn(reservation);
        when(reservationService.getReservationByReference("CRES-CFAIL-706", auth)).thenReturn(reservation);

        when(reservationService.consumeReservation(any(ConsumeCreditReservationRequest.class), eq(auth)))
                .thenThrow(new ReferralDomainException("ERR_LEDGER_CONFLICT", "Simulated consumption failure"));

        SubmitRecruitmentFeatureCreditRequest req = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .payWithCredits(true)
                .idempotencyKey("idem-cons-fail-1")
                .build();

        RecruitmentFeatureCreditResultDto result = service.redeemRecruitmentFeature(req, auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.FAILED, result.getRedemptionStatus());
        assertEquals(RecruitmentFeatureActivationStatus.ROLLED_BACK, result.getActivationStatus());
        assertEquals(JobPromotionStatus.CANCELLED, savedPromo.getStatus());
        assertFalse(activeCompanyJob.getIsFeatured());
        verify(reservationService, times(1)).releaseReservation(any(ReleaseCreditReservationRequest.class), eq(auth));
    }

    @Test
    @DisplayName("10. Reconciliation issues compensating transaction reversal when reservation was consumed but job became closed")
    void testReconciliationIssuesCompensatingReversalWhenActivationCannotComplete() {
        activeCompanyJob.setStatus("CLOSED"); // Job closed before recovery activation

        HirrCreditRecruitmentFeatureRedemptionEntity inFlight = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .id(399L)
                .redemptionReference("RFCRED-RECON-399")
                .operationType(RecruitmentCreditFeatureOperationType.FEATURED_JOB_LISTING)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .billingMode(RecruitmentFeatureBillingMode.CREDIT_PAID)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.ACTIVATION_PENDING)
                .activationStatus(RecruitmentFeatureActivationStatus.PENDING)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .targetJobId(jobId)
                .grantedDurationDays(14)
                .creditsRequired(new BigDecimal("100.00"))
                .creditsReserved(new BigDecimal("100.00"))
                .creditsConsumed(new BigDecimal("100.00"))
                .reservationReference("CRES-RECON-399")
                .consumptionLedgerTxRef("CTX-RECON-399")
                .idempotencyKey("idem-recon-399")
                .requestFingerprint("fp-399")
                .initiatedByUserId(companyOwnerPrincipal.getId())
                .build();

        when(recruitmentRedemptionRepository.findWithLockByRedemptionReference("RFCRED-RECON-399"))
                .thenReturn(Optional.of(inFlight));
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(reservationService.getReservationByReference("CRES-RECON-399", auth))
                .thenReturn(CreditReservationDto.builder()
                        .reservationReference("CRES-RECON-399")
                        .reservationState(CreditReservationState.CONSUMED)
                        .build());

        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(auth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .compensatingTransactionReference("CREV-399")
                        .build());

        RecruitmentFeatureCreditResultDto result = service.retryOrReconcileRedemption("RFCRED-RECON-399", auth);
        assertEquals(RecruitmentFeatureRedemptionStatus.FAILED, result.getRedemptionStatus());
        assertEquals("RECOVERED_VIA_COMPENSATING_REVERSAL", result.getFailureCode());
        assertEquals("CREV-399", result.getReversalLedgerTxRef());
        verify(reservationService, times(1)).reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(auth));
    }

    @Test
    @DisplayName("11. Idempotent replay returns completed redemption without re-reserving; parameter mismatch is rejected")
    void testIdempotencyReplayAndParameterMismatch() {
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());

        JobPromotionEligibilityDto subElig = JobPromotionEligibilityDto.builder()
                .jobId(jobId)
                .eligible(true)
                .maxPromotionsAllowed(3)
                .remainingPromotionSlots(1)
                .maxDurationDays(30)
                .build();
        when(jobPromotionService.checkEligibility(eq(jobId), isNull(), eq(companyId), anyString())).thenReturn(subElig);

        SubmitRecruitmentFeatureCreditRequest firstReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-replay-77")
                .build();

        final HirrCreditRecruitmentFeatureRedemptionEntity[] captured = new HirrCreditRecruitmentFeatureRedemptionEntity[1];
        when(recruitmentRedemptionRepository.save(any(HirrCreditRecruitmentFeatureRedemptionEntity.class)))
                .thenAnswer(inv -> {
                    captured[0] = inv.getArgument(0);
                    captured[0].setId(377L);
                    return captured[0];
                });

        RecruitmentFeatureCreditResultDto firstResult = service.redeemRecruitmentFeature(firstReq, auth);
        assertFalse(firstResult.isIdempotentReplay());

        when(recruitmentRedemptionRepository.findWithLockByIdempotencyKey("idem-replay-77"))
                .thenReturn(Optional.of(captured[0]));

        RecruitmentFeatureCreditResultDto replayResult = service.redeemRecruitmentFeature(firstReq, auth);
        assertTrue(replayResult.isIdempotentReplay());
        assertEquals(firstResult.getRedemptionReference(), replayResult.getRedemptionReference());

        // Same idempotency key with different targetJobId must fail
        SubmitRecruitmentFeatureCreditRequest mismatchedReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(9999L)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-replay-77")
                .build();

        ReferralDomainException mismatchEx = assertThrows(ReferralDomainException.class,
                () -> service.redeemRecruitmentFeature(mismatchedReq, auth));
        assertEquals("ERR_IDEMPOTENCY_PARAMETER_MISMATCH", mismatchEx.getErrorCode());
    }

    @Test
    @DisplayName("12. Security & boundary validation: cross-company job, closed job, and tampered client price are rejected")
    void testSecurityAndLifecycleRejectionGuards() {
        // 1. Cross-company job promotion attempt
        JobPosting otherCompanyJob = JobPosting.builder()
                .id(4444L)
                .companyId(999L) // belongs to another company
                .title("Foreign Company Role")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .build();
        when(jobPostingRepository.findByIdForUpdate(4444L)).thenReturn(Optional.of(otherCompanyJob));

        SubmitRecruitmentFeatureCreditRequest crossTenantReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(4444L)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-sec-cross-1")
                .build();

        assertThrows(UnauthorizedException.class, () -> service.redeemRecruitmentFeature(crossTenantReq, auth));

        // 2. Closed job promotion attempt
        activeCompanyJob.setStatus("CLOSED");
        when(jobPostingRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(activeCompanyJob));

        SubmitRecruitmentFeatureCreditRequest closedJobReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .idempotencyKey("idem-sec-closed-1")
                .build();

        ReferralDomainException closedEx = assertThrows(ReferralDomainException.class,
                () -> service.redeemRecruitmentFeature(closedJobReq, auth));
        assertEquals("ERR_RECRUITMENT_FEATURE_INELIGIBLE", closedEx.getErrorCode());

        // 3. Client credit price tampering attempt
        activeCompanyJob.setStatus("ACTIVE");
        when(jobPromotionRepository.findFirstByJobIdAndStatus(jobId, JobPromotionStatus.ACTIVE)).thenReturn(Optional.empty());
        when(accountPositionRepository.findWithLockByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("CPD-SEC-108")
                .policyCode("POL-FEATURED-JOB-14D")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .companyId(companyId)
                .quantity(1)
                .unitCreditPrice(new BigDecimal("100.00"))
                .discountCreditAmount(BigDecimal.ZERO)
                .totalCreditRequirement(new BigDecimal("100.00"))
                .entitlementDurationDays(14)
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(auth))).thenReturn(decision);

        SubmitRecruitmentFeatureCreditRequest tamperedReq = SubmitRecruitmentFeatureCreditRequest.builder()
                .companyId(companyId)
                .targetJobId(jobId)
                .operationType("FEATURED_JOB_LISTING")
                .payWithCredits(true)
                .clientAssertedCredits(new BigDecimal("5.00")) // tampered price!
                .idempotencyKey("idem-sec-tamper-1")
                .build();

        ReferralDomainException tamperEx = assertThrows(ReferralDomainException.class,
                () -> service.redeemRecruitmentFeature(tamperedReq, auth));
        assertEquals("ERR_CLIENT_PRICE_TAMPERING_DETECTED", tamperEx.getErrorCode());
    }
}

