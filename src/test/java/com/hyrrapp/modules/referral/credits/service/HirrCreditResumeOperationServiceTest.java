package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonProductEntity;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditResumeOperationEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditResumeOperationRepository;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditResumeOperationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.ProfileEnrichmentOperationDto;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentOperationStatus;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.event.ResumeProcessingJobEvent;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.quota.dto.ResumeParsingEntitlementDto;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditResumeOperationServiceTest {

    @Mock
    private HirrCreditResumeOperationRepository resumeOperationRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private HirrCreditPricingPolicyService pricingPolicyService;

    @Mock
    private HirrCreditReservationService reservationService;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ResumeParsingQuotaService resumeParsingQuotaService;

    @Mock
    private ResumeProcessingJobService resumeProcessingJobService;

    @Mock
    private ResumeProcessingJobRepository resumeProcessingJobRepository;

    @Mock
    private CandidateProfileEnrichmentService candidateProfileEnrichmentService;

    @Mock
    private ResumeExtractionStagingRepository stagingRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;

    @InjectMocks
    private HirrCreditResumeOperationServiceImpl resumeOperationService;

    private Authentication candidateAuth;
    private Authentication otherUserAuth;
    private User candidateUser;
    private UserDocument candidateResumeDoc;
    private HirrCreditAccountPositionEntity candidateWallet;

    @BeforeEach
    void setUp() {
        UserPrincipal candidatePrincipal = UserPrincipal.builder()
                .id(70L)
                .email("candidate70@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        candidateAuth = new UsernamePasswordAuthenticationToken(
                candidatePrincipal, null, candidatePrincipal.getAuthorities()
        );

        UserPrincipal otherPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("other99@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        otherUserAuth = new UsernamePasswordAuthenticationToken(
                otherPrincipal, null, otherPrincipal.getAuthorities()
        );

        candidateUser = User.builder()
                .id(70L)
                .email("candidate70@hirrapp.com")
                .role(Role.USER)
                .build();

        candidateResumeDoc = UserDocument.builder()
                .id(1001L)
                .user(candidateUser)
                .originalFilename("senior_java_engineer_cv.pdf")
                .category("RESUME")
                .mimeType("application/pdf")
                .active(true)
                .scanStatus("CLEAN")
                .build();

        candidateWallet = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCW-USER-70")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(70L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .frozenForFraud(false)
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO)
                .pendingCredits(BigDecimal.ZERO)
                .build();
    }

    // =========================================================================
    // 1. Preview & Quota vs. Credit Resolution Tests
    // =========================================================================

    @Test
    @DisplayName("Should preview included subscription quota without requiring or reserving credits")
    void shouldPreviewIncludedSubscriptionQuotaWithoutChargingCredits() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("IND_STARTER")
                        .parsingAllowed(true)
                        .allocatedQuota(10)
                        .remainingQuota(6)
                        .build()
        );
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        PreviewResumeCreditOperationRequest req = PreviewResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .build();

        ResumeCreditOperationPreviewDto preview = resumeOperationService.previewOperation(req, candidateAuth);

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getBillingMode()).isEqualTo(ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA);
        assertThat(preview.isIncludedInSubscriptionQuota()).isTrue();
        assertThat(preview.isRequiresCreditPayment()).isFalse();
        assertThat(preview.getCreditsRequired()).isEqualByComparingTo("0.00");
        assertThat(preview.getRemainingMonthlyQuota()).isEqualTo(6);
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    @Test
    @DisplayName("Should preview credit-paid operation via Module 65 when monthly quota and add-ons are exhausted")
    void shouldPreviewCreditPaidOperationWhenQuotaIsExhausted() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("FREE")
                        .parsingAllowed(false)
                        .allocatedQuota(1)
                        .remainingQuota(0)
                        .build()
        );
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-PARSE-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("RESUME_PARSE_POLICY")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_STANDARD_PARSE")
                .totalCreditRequirement(new BigDecimal("25.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateAuth))).thenReturn(decision);

        PreviewResumeCreditOperationRequest req = PreviewResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .build();

        ResumeCreditOperationPreviewDto preview = resumeOperationService.previewOperation(req, candidateAuth);

        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getBillingMode()).isEqualTo(ResumeOperationBillingMode.CREDIT_PAID);
        assertThat(preview.isRequiresCreditPayment()).isTrue();
        assertThat(preview.getCreditsRequired()).isEqualByComparingTo("25.00");
        assertThat(preview.getProjectedAvailableCreditsAfter()).isEqualByComparingTo("475.00");
    }

    // =========================================================================
    // 2. Included Quota & Add-On Execution Tests
    // =========================================================================

    @Test
    @DisplayName("Should execute included subscription quota parse without deducting Hirr Credits")
    void shouldExecuteIncludedQuotaOperationWithoutConsumingCredits() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-QUOTA-1")).thenReturn(Optional.empty());
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("IND_STARTER")
                        .parsingAllowed(true)
                        .allocatedQuota(10)
                        .remainingQuota(5)
                        .build()
        );
        when(resumeProcessingJobService.createOrGetJob(any(), eq(1001L), eq("STANDARD_PIPELINE"))).thenReturn(
                ResumeProcessingJobDto.builder()
                        .id(501L)
                        .jobKey("job_1001_quota")
                        .resumeVersionId(201L)
                        .status(ProcessingJobStatus.QUEUED)
                        .build()
        );
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            e.setId(901L);
            return e;
        });

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .idempotencyKey("IDEMP-QUOTA-1")
                .build();

        ResumeCreditOperationResultDto res = resumeOperationService.executeOperation(req, candidateAuth);

        assertThat(res.getBillingMode()).isEqualTo(ResumeOperationBillingMode.INCLUDED_SUBSCRIPTION_QUOTA);
        assertThat(res.getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.PROCESSING);
        assertThat(res.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.QUOTA_RESERVED);
        assertThat(res.getCreditsRequired()).isEqualByComparingTo("0.00");
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should execute add-on covered parse when monthly subscription quota is exhausted")
    void shouldExecuteAddonCoveredOperationWhenSubscriptionQuotaExhausted() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-ADDON-PARSE-1")).thenReturn(Optional.empty());
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("FREE")
                        .parsingAllowed(false)
                        .allocatedQuota(1)
                        .remainingQuota(0)
                        .build()
        );

        AddonPurchaseEntity activePurchase = AddonPurchaseEntity.builder()
                .id(301L)
                .accountId(70L)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .addonId(15L)
                .addonCode("ADDON_RESUME_PARSE_PACK_5")
                .remainingCredits(3)
                .purchaseStatus("ACTIVE")
                .expiresAt(LocalDateTime.now().plusDays(15))
                .build();
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of(activePurchase));
        when(addonPurchaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(resumeProcessingJobService.createCreditBackedJob(any(), eq(1001L), eq("STANDARD_PIPELINE"), any(), any(), eq("INCLUDED_ADDON_ENTITLEMENT"), any()))
                .thenReturn(ResumeProcessingJobDto.builder()
                        .id(502L)
                        .jobKey("job_1001_addon")
                        .resumeVersionId(202L)
                        .status(ProcessingJobStatus.QUEUED)
                        .build());
        when(resumeOperationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            e.setId(902L);
            return e;
        });
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .idempotencyKey("IDEMP-ADDON-PARSE-1")
                .build();

        ResumeCreditOperationResultDto res = resumeOperationService.executeOperation(req, candidateAuth);

        assertThat(res.getBillingMode()).isEqualTo(ResumeOperationBillingMode.INCLUDED_ADDON_ENTITLEMENT);
        assertThat(res.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.ADDON_ENTITLEMENT_CONSUMED);
        assertThat(activePurchase.getRemainingCredits()).isEqualTo(2);
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
    }

    // =========================================================================
    // 3. Credit-Paid Async Pipeline & Lifecycle Outcome Tests
    // =========================================================================

    @Test
    @DisplayName("Should reserve credits before async parse and consume reservation when processing job completes")
    void shouldReserveCreditsBeforeAsyncParseAndConsumeOnJobCompletion() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-CRED-PARSE-1")).thenReturn(Optional.empty());
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("FREE")
                        .parsingAllowed(false)
                        .remainingQuota(0)
                        .build()
        );
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-PARSE-CRED-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("RESUME_PARSE_POLICY")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_STANDARD_PARSE")
                .totalCreditRequirement(new BigDecimal("25.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateAuth))).thenReturn(
                CreditReservationDto.builder()
                        .id(801L)
                        .reservationReference("HCR-PARSE-801")
                        .reservedCreditAmount(new BigDecimal("25.00"))
                        .build()
        );

        when(resumeProcessingJobService.createCreditBackedJob(any(), eq(1001L), eq("STANDARD_PIPELINE"), any(), any(), eq("CREDIT_PAID"), eq("HCR-PARSE-801")))
                .thenAnswer(inv -> ResumeProcessingJobDto.builder()
                        .id(503L)
                        .jobKey(inv.getArgument(3))
                        .resumeVersionId(203L)
                        .status(ProcessingJobStatus.QUEUED)
                        .build());

        final HirrCreditResumeOperationEntity[] savedHolder = new HirrCreditResumeOperationEntity[1];
        when(resumeOperationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            e.setId(903L);
            savedHolder[0] = e;
            return e;
        });
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            savedHolder[0] = e;
            return e;
        });

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .idempotencyKey("IDEMP-CRED-PARSE-1")
                .build();

        ResumeCreditOperationResultDto initialRes = resumeOperationService.executeOperation(req, candidateAuth);

        assertThat(initialRes.getBillingMode()).isEqualTo(ResumeOperationBillingMode.CREDIT_PAID);
        assertThat(initialRes.getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.PROCESSING);
        assertThat(initialRes.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.CREDITS_RESERVED);
        assertThat(initialRes.getReservationReference()).isEqualTo("HCR-PARSE-801");
        verify(reservationService, never()).consumeReservation(any(), any());

        // Now simulate async orchestrator completing the 12-stage job
        String jobKey = initialRes.getProcessingJobKey();
        when(resumeOperationRepository.findWithLockByProcessingJobKey(jobKey))
                .thenReturn(Optional.of(savedHolder[0]));
        when(reservationService.consumeReservation(any(), any())).thenReturn(
                CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-PARSE-801")
                        .consumedCreditAmount(new BigDecimal("25.00"))
                        .consumptionLedgerTxReference("HCTX-PARSE-9901")
                        .build()
        );

        ResumeProcessingJobDto completedJobDto = ResumeProcessingJobDto.builder()
                .id(503L)
                .jobKey(jobKey)
                .status(ProcessingJobStatus.COMPLETED)
                .build();
        resumeOperationService.onResumeProcessingJobEvent(
                new ResumeProcessingJobEvent(this, completedJobDto, ProcessingJobStatus.RUNNING, ProcessingJobStatus.COMPLETED)
        );

        assertThat(savedHolder[0].getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.COMPLETED);
        assertThat(savedHolder[0].getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.CREDITS_CONSUMED);
        assertThat(savedHolder[0].getCreditsConsumed()).isEqualByComparingTo("25.00");
        assertThat(savedHolder[0].getConsumptionLedgerTxRef()).isEqualTo("HCTX-PARSE-9901");
        verify(reservationService, times(1)).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should release reserved credits when async parse job fails permanently")
    void shouldReleaseReservedCreditsWhenAsyncParseJobFailsPermanently() {
        HirrCreditResumeOperationEntity pendingOp = HirrCreditResumeOperationEntity.builder()
                .id(904L)
                .operationReference("RCROP-FAIL01")
                .operationType(ResumeCreditOperationType.RESUME_STANDARD_PARSE)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_STANDARD_PARSE")
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.PROCESSING)
                .billingStatus(ResumeCreditBillingStatus.CREDITS_RESERVED)
                .ownerUserId(70L)
                .documentId(1001L)
                .processingJobId(504L)
                .processingJobKey("job_1001_fail01")
                .creditsRequired(new BigDecimal("25.00"))
                .creditsReserved(new BigDecimal("25.00"))
                .reservationReference("HCR-PARSE-804")
                .idempotencyKey("IDEMP-CRED-FAIL-1")
                .build();

        when(resumeOperationRepository.findWithLockByProcessingJobKey("job_1001_fail01"))
                .thenReturn(Optional.of(pendingOp));
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResumeProcessingJobDto failedJobDto = ResumeProcessingJobDto.builder()
                .id(504L)
                .jobKey("job_1001_fail01")
                .status(ProcessingJobStatus.FAILED)
                .lastErrorMessage("Corrupted PDF stream in TEXT_EXTRACTION")
                .build();

        resumeOperationService.onResumeProcessingJobEvent(
                new ResumeProcessingJobEvent(this, failedJobDto, ProcessingJobStatus.RUNNING, ProcessingJobStatus.FAILED)
        );

        assertThat(pendingOp.getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.FAILED);
        assertThat(pendingOp.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.RESERVATION_RELEASED);
        assertThat(pendingOp.getCreditsConsumed()).isEqualByComparingTo("0.00");
        verify(reservationService, times(1)).releaseReservation(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should not double charge or release reservation during internal stage RETRY_WAIT")
    void shouldNotDoubleChargeOrReleaseDuringInternalStageRetryWait() {
        ResumeProcessingJobDto retryWaitJobDto = ResumeProcessingJobDto.builder()
                .id(505L)
                .jobKey("job_1001_retry_wait")
                .status(ProcessingJobStatus.RETRY_WAIT)
                .build();

        resumeOperationService.onResumeProcessingJobEvent(
                new ResumeProcessingJobEvent(this, retryWaitJobDto, ProcessingJobStatus.RUNNING, ProcessingJobStatus.RETRY_WAIT)
        );

        verify(resumeOperationRepository, never()).findWithLockByProcessingJobKey(any());
        verify(reservationService, never()).consumeReservation(any(), any());
        verify(reservationService, never()).releaseReservation(any(), any());
    }

    // =========================================================================
    // 4. Profile Enrichment Credit Consumption & Failure Rollback Tests
    // =========================================================================

    @Test
    @DisplayName("Should execute credit-paid PROFILE_ENRICHMENT and consume credits upon completion")
    void shouldExecuteCreditPaidProfileEnrichmentAndConsumeCreditsImmediately() {
        ResumeExtractionStagingEntity approvedStaging = ResumeExtractionStagingEntity.builder()
                .id(3001L)
                .candidate(candidateUser)
                .document(candidateResumeDoc)
                .status(ReviewWorkflowStatus.APPROVED)
                .revisionNumber(1)
                .build();

        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(stagingRepository.findById(3001L)).thenReturn(Optional.of(approvedStaging));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-ENRICH-1")).thenReturn(Optional.empty());
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-ENRICH-1")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("PROFILE_ENRICH_POLICY")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                .featureCode("PROFILE_ENRICHMENT")
                .totalCreditRequirement(new BigDecimal("40.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateAuth))).thenReturn(
                CreditReservationDto.builder()
                        .id(805L)
                        .reservationReference("HCR-ENRICH-805")
                        .reservedCreditAmount(new BigDecimal("40.00"))
                        .build()
        );

        when(candidateProfileEnrichmentService.triggerEnrichment(any(), any())).thenReturn(
                ProfileEnrichmentOperationDto.builder()
                        .id(4001L)
                        .enrichmentKey("ENR-4001ABCDEF")
                        .status(EnrichmentOperationStatus.COMPLETED)
                        .fieldsAddedCount(5)
                        .build()
        );

        when(reservationService.consumeReservation(any(), eq(candidateAuth))).thenReturn(
                CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-ENRICH-805")
                        .consumedCreditAmount(new BigDecimal("40.00"))
                        .consumptionLedgerTxReference("HCTX-ENRICH-9905")
                        .build()
        );

        when(resumeOperationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            e.setId(905L);
            return e;
        });
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("PROFILE_ENRICHMENT")
                .documentId(1001L)
                .stagingId(3001L)
                .idempotencyKey("IDEMP-ENRICH-1")
                .build();

        ResumeCreditOperationResultDto res = resumeOperationService.executeOperation(req, candidateAuth);

        assertThat(res.getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.COMPLETED);
        assertThat(res.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.CREDITS_CONSUMED);
        assertThat(res.getCreditsConsumed()).isEqualByComparingTo("40.00");
        assertThat(res.getEnrichmentKey()).isEqualTo("ENR-4001ABCDEF");
        assertThat(res.getConsumptionLedgerTxRef()).isEqualTo("HCTX-ENRICH-9905");
    }

    @Test
    @DisplayName("Should release reserved credits when PROFILE_ENRICHMENT fails during execution")
    void shouldReleaseReservedCreditsWhenProfileEnrichmentThrowsException() {
        ResumeExtractionStagingEntity approvedStaging = ResumeExtractionStagingEntity.builder()
                .id(3002L)
                .candidate(candidateUser)
                .document(candidateResumeDoc)
                .status(ReviewWorkflowStatus.APPROVED)
                .revisionNumber(1)
                .build();

        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(stagingRepository.findById(3002L)).thenReturn(Optional.of(approvedStaging));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-ENRICH-FAIL")).thenReturn(Optional.empty());
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-ENRICH-FAIL")
                .eligible(true)
                .eligibilityDecisionCode("ELIGIBLE")
                .policyCode("PROFILE_ENRICH_POLICY")
                .policyVersion(1)
                .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                .featureCode("PROFILE_ENRICHMENT")
                .totalCreditRequirement(new BigDecimal("40.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateAuth))).thenReturn(decision);

        when(pricingPolicyService.reserveCreditsForPricingDecision(any(), eq(candidateAuth))).thenReturn(
                CreditReservationDto.builder()
                        .id(806L)
                        .reservationReference("HCR-ENRICH-806")
                        .reservedCreditAmount(new BigDecimal("40.00"))
                        .build()
        );

        when(candidateProfileEnrichmentService.triggerEnrichment(any(), any()))
                .thenThrow(new RuntimeException("Simulated enrichment persistence failure"));

        when(resumeOperationRepository.saveAndFlush(any())).thenAnswer(inv -> {
            HirrCreditResumeOperationEntity e = inv.getArgument(0);
            e.setId(906L);
            return e;
        });
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("PROFILE_ENRICHMENT")
                .documentId(1001L)
                .stagingId(3002L)
                .idempotencyKey("IDEMP-ENRICH-FAIL")
                .build();

        assertThatThrownBy(() -> resumeOperationService.executeOperation(req, candidateAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("released");

        verify(reservationService, times(1)).releaseReservation(any(), eq(candidateAuth));
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    // =========================================================================
    // 5. Idempotency, Reconciliation & Security Tests
    // =========================================================================

    @Test
    @DisplayName("Should return existing operation on idempotent replay without double charging")
    void shouldReturnExistingResultOnIdempotentReplayWithoutDoubleCharging() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        // Capture fingerprint by running once or matching expected fingerprint
        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .idempotencyKey("IDEMP-REPLAY-M68")
                .build();

        // Compute fingerprint via preview/helper or match
        HirrCreditResumeOperationEntity completedOp = HirrCreditResumeOperationEntity.builder()
                .id(907L)
                .operationReference("RCROP-DONE907")
                .operationType(ResumeCreditOperationType.RESUME_STANDARD_PARSE)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_STANDARD_PARSE")
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.COMPLETED)
                .billingStatus(ResumeCreditBillingStatus.CREDITS_CONSUMED)
                .ownerUserId(70L)
                .documentId(1001L)
                .creditsRequired(new BigDecimal("25.00"))
                .creditsReserved(new BigDecimal("25.00"))
                .creditsConsumed(new BigDecimal("25.00"))
                .reservationReference("HCR-907")
                .consumptionLedgerTxRef("HCTX-907")
                .idempotencyKey("IDEMP-REPLAY-M68")
                .requestFingerprint(computeExpectedFingerprint(70L, ResumeCreditOperationType.RESUME_STANDARD_PARSE, 1001L, null, null))
                .build();

        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-REPLAY-M68"))
                .thenReturn(Optional.of(completedOp));

        ResumeCreditOperationResultDto replay = resumeOperationService.executeOperation(req, candidateAuth);

        assertThat(replay.isIdempotentReplay()).isTrue();
        assertThat(replay.getOperationReference()).isEqualTo("RCROP-DONE907");
        verify(pricingPolicyService, never()).reserveCreditsForPricingDecision(any(), any());
        verify(reservationService, never()).consumeReservation(any(), any());
    }

    @Test
    @DisplayName("Should reject idempotency key reuse when operation parameters differ")
    void shouldRejectIdempotencyKeyParameterMismatch() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));

        HirrCreditResumeOperationEntity existingOp = HirrCreditResumeOperationEntity.builder()
                .id(908L)
                .operationReference("RCROP-908")
                .operationType(ResumeCreditOperationType.RESUME_STANDARD_PARSE)
                .ownerUserId(70L)
                .documentId(1001L)
                .idempotencyKey("IDEMP-MISMATCH-M68")
                .requestFingerprint("DIFFERENT_FINGERPRINT")
                .build();

        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-MISMATCH-M68"))
                .thenReturn(Optional.of(existingOp));

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_REPARSE_VERSION")
                .documentId(1001L)
                .idempotencyKey("IDEMP-MISMATCH-M68")
                .build();

        assertThatThrownBy(() -> resumeOperationService.executeOperation(req, candidateAuth))
                .isInstanceOf(ReferralDomainException.class)
                .extracting("errorCode")
                .isEqualTo("ERR_IDEMPOTENCY_PARAMETER_MISMATCH");
    }

    @Test
    @DisplayName("Should reject unsupported resume operation type")
    void shouldRejectUnsupportedOperationType() {
        PreviewResumeCreditOperationRequest req = PreviewResumeCreditOperationRequest.builder()
                .operationType("UNKNOWN_AI_MAGIC_OP")
                .documentId(1001L)
                .build();

        assertThatThrownBy(() -> resumeOperationService.previewOperation(req, candidateAuth))
                .isInstanceOf(ReferralDomainException.class)
                .extracting("errorCode")
                .isEqualTo("ERR_UNSUPPORTED_RESUME_CREDIT_OPERATION");
    }

    @Test
    @DisplayName("Should reject manipulated client-asserted credit price")
    void shouldRejectClientPriceTampering() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));
        when(resumeOperationRepository.findWithLockByIdempotencyKey("IDEMP-TAMPER-M68")).thenReturn(Optional.empty());
        when(resumeParsingQuotaService.getEntitlement(any())).thenReturn(
                ResumeParsingEntitlementDto.builder()
                        .userId(70L)
                        .planCode("FREE")
                        .parsingAllowed(false)
                        .remainingQuota(0)
                        .build()
        );
        when(addonPurchaseRepository.findByAccountIdAndAudience(70L, PlanAudience.INDIVIDUAL_USER))
                .thenReturn(List.of());
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        CreditPricingDecisionDto decision = CreditPricingDecisionDto.builder()
                .decisionReference("HCPD-AUTH-25")
                .eligible(true)
                .totalCreditRequirement(new BigDecimal("25.00"))
                .build();
        when(pricingPolicyService.calculateRedemptionPrice(any(), eq(candidateAuth))).thenReturn(decision);

        SubmitResumeCreditOperationRequest req = SubmitResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .clientAssertedCredits(new BigDecimal("1.00"))
                .idempotencyKey("IDEMP-TAMPER-M68")
                .build();

        assertThatThrownBy(() -> resumeOperationService.executeOperation(req, candidateAuth))
                .isInstanceOf(ReferralDomainException.class)
                .extracting("errorCode")
                .isEqualTo("ERR_CLIENT_PRICE_TAMPERING_DETECTED");
    }

    @Test
    @DisplayName("Should block unauthorized user from processing another user's resume document")
    void shouldBlockUnauthorizedUserFromProcessingAnotherUsersResume() {
        when(userDocumentRepository.findById(1001L)).thenReturn(Optional.of(candidateResumeDoc));

        PreviewResumeCreditOperationRequest req = PreviewResumeCreditOperationRequest.builder()
                .operationType("RESUME_STANDARD_PARSE")
                .documentId(1001L)
                .build();

        assertThatThrownBy(() -> resumeOperationService.previewOperation(req, otherUserAuth))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Should reconcile interrupted credit consumption after processing succeeded without re-running parser")
    void shouldReconcileInterruptedCreditConsumptionAfterSuccessfulProcessing() {
        HirrCreditResumeOperationEntity needsReconcile = HirrCreditResumeOperationEntity.builder()
                .id(910L)
                .operationReference("RCROP-RECON-910")
                .operationType(ResumeCreditOperationType.PROFILE_ENRICHMENT)
                .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                .featureCode("PROFILE_ENRICHMENT")
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.RECONCILIATION_REQUIRED)
                .billingStatus(ResumeCreditBillingStatus.RECONCILIATION_REQUIRED)
                .ownerUserId(70L)
                .documentId(1001L)
                .stagingId(3001L)
                .enrichmentOperationId(4001L)
                .enrichmentKey("ENR-4001ABCDEF")
                .creditsRequired(new BigDecimal("40.00"))
                .creditsReserved(new BigDecimal("40.00"))
                .creditsConsumed(BigDecimal.ZERO)
                .reservationReference("HCR-RECON-910")
                .reconciliationRequired(true)
                .retryCount(0)
                .idempotencyKey("IDEMP-RECON-910")
                .build();

        when(resumeOperationRepository.findWithLockByOperationReference("RCROP-RECON-910"))
                .thenReturn(Optional.of(needsReconcile));
        when(reservationService.consumeReservation(any(), eq(candidateAuth))).thenReturn(
                CreditConsumptionResultDto.builder()
                        .reservationReference("HCR-RECON-910")
                        .consumedCreditAmount(new BigDecimal("40.00"))
                        .consumptionLedgerTxReference("HCTX-RECON-9910")
                        .build()
        );
        when(resumeOperationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 70L))
                .thenReturn(Optional.of(candidateWallet));

        ResumeCreditOperationResultDto recovered = resumeOperationService.retryOrReconcileOperation("RCROP-RECON-910", candidateAuth);

        assertThat(recovered.getOperationStatus()).isEqualTo(ResumeCreditOperationStatus.COMPLETED);
        assertThat(recovered.getBillingStatus()).isEqualTo(ResumeCreditBillingStatus.CREDITS_CONSUMED);
        assertThat(recovered.isReconciliationRequired()).isFalse();
        assertThat(recovered.getConsumptionLedgerTxRef()).isEqualTo("HCTX-RECON-9910");
        verify(candidateProfileEnrichmentService, never()).triggerEnrichment(any(), any());
    }

    private String computeExpectedFingerprint(
            Long userId,
            ResumeCreditOperationType opType,
            Long documentId,
            Long stagingId,
            Long targetJobId
    ) {
        String raw = String.format("%s|%s|%s|%s|%s",
                userId,
                opType.name(),
                documentId,
                stagingId != null ? stagingId : "NONE",
                targetJobId != null ? targetJobId : "NONE");
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return raw;
        }
    }
}

