package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRedemptionRecoveryAndReconciliationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HirrCreditRedemptionRecoveryAndReconciliationServiceTest {

    @Mock
    private HirrCreditRedemptionRecoveryCaseRepository recoveryCaseRepository;
    @Mock
    private HirrCreditReconciliationRunRepository reconciliationRunRepository;
    @Mock
    private HirrCreditReconciliationFindingRepository reconciliationFindingRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditReservationRepository reservationRepository;
    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private HirrCreditSubscriptionRedemptionRepository subscriptionRedemptionRepository;
    @Mock
    private HirrCreditAddonRedemptionRepository addonRedemptionRepository;
    @Mock
    private HirrCreditResumeOperationRepository resumeOperationRepository;
    @Mock
    private HirrCreditRecruitmentFeatureRedemptionRepository recruitmentRedemptionRepository;

    @Mock
    private HirrCreditLedgerService ledgerService;
    @Mock
    private HirrCreditReservationService reservationService;
    @Mock
    private HirrCreditSubscriptionRedemptionService subscriptionRedemptionService;
    @Mock
    private HirrCreditAddonRedemptionService addonRedemptionService;
    @Mock
    private HirrCreditResumeOperationService resumeOperationService;
    @Mock
    private HirrCreditRecruitmentFeatureService recruitmentFeatureService;

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private ResumeProcessingJobRepository resumeProcessingJobRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private JobPromotionRepository jobPromotionRepository;
    @Mock
    private ReferralCampaignRepository referralCampaignRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    @Mock
    private com.hyrrapp.modules.automation.repository.OutboxEventRepository outboxEventRepository;
    @Mock
    private com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository approvalRequestRepository;

    @InjectMocks
    private HirrCreditRedemptionRecoveryAndReconciliationServiceImpl service;

    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal superAdminPrincipal;
    private UserPrincipal outsiderPrincipal;
    private Authentication companyAuth;
    private Authentication adminAuth;
    private Authentication outsiderAuth;

    private Long companyId = 500L;
    private HirrCreditAccountPositionEntity companyWallet;

    @BeforeEach
    void setUp() {
        companyOwnerPrincipal = new UserPrincipal(
                77L, "owner@acme.com", "owner@acme.com", "pwd", "Acme Owner", Role.COMPANY_ADMIN, true, Collections.emptyList()
        );
        superAdminPrincipal = new UserPrincipal(
                1L, "admin@hirr.com", "admin@hirr.com", "pwd", "Platform Admin", Role.SUPER_ADMIN, true, Collections.emptyList()
        );
        outsiderPrincipal = new UserPrincipal(
                999L, "outsider@other.com", "outsider@other.com", "pwd", "Outsider User", Role.USER, true, Collections.emptyList()
        );

        companyAuth = new UsernamePasswordAuthenticationToken(companyOwnerPrincipal, null, Collections.emptyList());
        adminAuth = new UsernamePasswordAuthenticationToken(superAdminPrincipal, null, Collections.emptyList());
        outsiderAuth = new UsernamePasswordAuthenticationToken(outsiderPrincipal, null, Collections.emptyList());

        CompanyMember activeMember = CompanyMember.builder()
                .id(1L)
                .companyId(companyId)
                .userId(companyOwnerPrincipal.getId())
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, companyOwnerPrincipal.getId()))
                .thenReturn(Optional.of(activeMember));

        companyWallet = HirrCreditAccountPositionEntity.builder()
                .id(900L)
                .accountReference("HCW-COMP-500")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("400.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        lenient().when(recoveryCaseRepository.save(any(HirrCreditRedemptionRecoveryCaseEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditRedemptionRecoveryCaseEntity c = inv.getArgument(0);
                    if (c.getId() == null) c.setId(101L);
                    return c;
                });
        lenient().when(reconciliationRunRepository.saveAndFlush(any(HirrCreditReconciliationRunEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditReconciliationRunEntity r = inv.getArgument(0);
                    if (r.getId() == null) r.setId(201L);
                    return r;
                });
        lenient().when(reconciliationRunRepository.save(any(HirrCreditReconciliationRunEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(reconciliationFindingRepository.save(any(HirrCreditReconciliationFindingEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditReconciliationFindingEntity f = inv.getArgument(0);
                    if (f.getId() == null) f.setId(301L);
                    return f;
                });
    }

    @Test
    @DisplayName("1. Scenario B & G: Recover interrupted Subscription Redemption and verify idempotent replay on completed state")
    void testRecoverSubscriptionRedemptionAndIdempotentReplay() {
        String opRef = "CSRED-SUB1001";
        HirrCreditSubscriptionRedemptionEntity subRed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(10L)
                .redemptionReference(opRef)
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .planId(5L)
                .planCode("ENTERPRISE_ANNUAL")
                .planName("Enterprise Annual")
                .activatedSubscriptionId(88L)
                .creditsRequired(new BigDecimal("500.00"))
                .reservationReference("CRES-SUB1001")
                .redemptionStatus(SubscriptionRedemptionStatus.ACTIVATION_PENDING)
                .idempotencyKey("idem-sub-1001")
                .requestFingerprint("fp-sub-1001")
                .build();

        when(subscriptionRedemptionRepository.findByRedemptionReference(opRef)).thenReturn(Optional.of(subRed));
        when(recoveryCaseRepository.findByWorkflowTypeAndOperationReference(
                CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION, opRef))
                .thenReturn(Optional.empty());

        when(subscriptionRedemptionService.retryOrRecoverRedemption(opRef, companyAuth))
                .thenReturn(SubscriptionCreditRedemptionResultDto.builder()
                        .redemptionReference(opRef)
                        .redemptionStatus(SubscriptionRedemptionStatus.COMPLETED)
                        .consumptionTxReference("CTX-SUB-CONS-1001")
                        .build());

        CreditRedemptionRecoveryCaseDto recovered = service.recoverRedemptionOperation(opRef, companyAuth);
        assertEquals(CreditRedemptionRecoveryState.CREDITS_CONSUMED, recovered.getRecoveryState());
        assertEquals("CTX-SUB-CONS-1001", recovered.getConsumptionTxReference());
        assertFalse(recovered.isIdempotentReplay());

        // Scenario G: Client retries after timeout once already CREDITS_CONSUMED
        HirrCreditRedemptionRecoveryCaseEntity settledCase = HirrCreditRedemptionRecoveryCaseEntity.builder()
                .id(101L)
                .caseReference(recovered.getCaseReference())
                .workflowType(CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION)
                .operationReference(opRef)
                .companyId(companyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .recoveryState(CreditRedemptionRecoveryState.CREDITS_CONSUMED)
                .consumptionTxReference("CTX-SUB-CONS-1001")
                .idempotencyKey("idem-sub-1001")
                .build();
        subRed.setRedemptionStatus(SubscriptionRedemptionStatus.COMPLETED);
        subRed.setConsumptionTxReference("CTX-SUB-CONS-1001");

        when(recoveryCaseRepository.findByWorkflowTypeAndOperationReference(
                CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION, opRef))
                .thenReturn(Optional.of(settledCase));
        when(recoveryCaseRepository.findWithLockByWorkflowTypeAndOperationReference(
                CreditRedemptionWorkflowType.SUBSCRIPTION_REDEMPTION, opRef))
                .thenReturn(Optional.of(settledCase));

        CreditRedemptionRecoveryCaseDto replay = service.recoverRedemptionOperation(opRef, companyAuth);
        assertTrue(replay.isIdempotentReplay());
        assertEquals(CreditRedemptionRecoveryState.CREDITS_CONSUMED, replay.getRecoveryState());
        // Verify underlying recovery was invoked only once across both calls
        verify(subscriptionRedemptionService, times(1)).retryOrRecoverRedemption(opRef, companyAuth);
    }

    @Test
    @DisplayName("2. Scenario C & D: Recover interrupted Add-On Redemption and Resume Intelligence Operation")
    void testRecoverAddonAndResumeOperations() {
        // Add-On Recovery (Scenario C)
        String addonRef = "CARED-ADD2002";
        HirrCreditAddonRedemptionEntity addonRed = HirrCreditAddonRedemptionEntity.builder()
                .id(20L)
                .redemptionReference(addonRef)
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .addonId(12L)
                .addonCode("RESUME_PACK_50")
                .addonName("Resume Pack 50")
                .creditsRequired(new BigDecimal("150.00"))
                .reservationReference("CRES-ADD2002")
                .redemptionStatus(AddonRedemptionStatus.CREDITS_RESERVED)
                .idempotencyKey("idem-add-2002")
                .requestFingerprint("fp-add-2002")
                .build();

        when(addonRedemptionRepository.findByRedemptionReference(addonRef)).thenReturn(Optional.of(addonRed));
        when(addonRedemptionService.retryOrRecoverRedemption(addonRef, companyAuth))
                .thenReturn(AddonCreditRedemptionResultDto.builder()
                        .redemptionReference(addonRef)
                        .redemptionStatus(AddonRedemptionStatus.COMPLETED)
                        .consumptionTxReference("CTX-ADD-CONS-2002")
                        .build());

        CreditRedemptionRecoveryCaseDto addonRecovered = service.recoverRedemptionOperation(addonRef, companyAuth);
        assertEquals(CreditRedemptionRecoveryState.CREDITS_CONSUMED, addonRecovered.getRecoveryState());
        assertEquals("CTX-ADD-CONS-2002", addonRecovered.getConsumptionTxReference());

        // Resume Intelligence Recovery while still PROCESSING (Scenario D)
        String resumeRef = "RCROP-RES3003";
        HirrCreditResumeOperationEntity resumeOp = HirrCreditResumeOperationEntity.builder()
                .id(30L)
                .operationReference(resumeRef)
                .operationType(ResumeCreditOperationType.RESUME_STANDARD_PARSE)
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_STANDARD_PARSE")
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.PROCESSING)
                .billingStatus(ResumeCreditBillingStatus.CREDITS_RESERVED)
                .ownerUserId(companyOwnerPrincipal.getId())
                .documentId(401L)
                .creditsRequired(new BigDecimal("15.00"))
                .reservationReference("CRES-RES3003")
                .idempotencyKey("idem-res-3003")
                .requestFingerprint("fp-res-3003")
                .initiatedByUserId(companyOwnerPrincipal.getId())
                .build();

        when(resumeOperationRepository.findByOperationReference(resumeRef)).thenReturn(Optional.of(resumeOp));
        when(resumeOperationService.retryOrReconcileOperation(resumeRef, companyAuth))
                .thenReturn(ResumeCreditOperationResultDto.builder()
                        .operationReference(resumeRef)
                        .operationStatus(ResumeCreditOperationStatus.PROCESSING)
                        .billingStatus(ResumeCreditBillingStatus.CREDITS_RESERVED)
                        .build());

        CreditRedemptionRecoveryCaseDto resumeInProgress = service.recoverRedemptionOperation(resumeRef, companyAuth);
        assertEquals(CreditRedemptionRecoveryState.BUSINESS_ACTION_PENDING, resumeInProgress.getRecoveryState());
    }

    @Test
    @DisplayName("3. Retry Exhaustion & Manual Review Routing: Exhausted retries transition to MANUAL_REVIEW_REQUIRED")
    void testRetryExhaustionRoutesToManualReview() {
        String recRef = "RFCRED-FAIL4004";
        HirrCreditRecruitmentFeatureRedemptionEntity recRed = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .id(40L)
                .redemptionReference(recRef)
                .operationType(RecruitmentCreditFeatureOperationType.FEATURED_JOB_LISTING)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .billingMode(RecruitmentFeatureBillingMode.CREDIT_PAID)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.CREDITS_RESERVED)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .targetJobId(1001L)
                .creditsRequired(new BigDecimal("100.00"))
                .reservationReference("CRES-REC4004")
                .idempotencyKey("idem-rec-4004")
                .requestFingerprint("fp-rec-4004")
                .initiatedByUserId(companyOwnerPrincipal.getId())
                .build();

        HirrCreditRedemptionRecoveryCaseEntity existingCase = HirrCreditRedemptionRecoveryCaseEntity.builder()
                .id(104L)
                .caseReference("CREC-FAIL4004")
                .workflowType(CreditRedemptionWorkflowType.RECRUITMENT_FEATURE)
                .operationReference(recRef)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .recoveryState(CreditRedemptionRecoveryState.RETRY_PENDING)
                .retryCount(2) // Next retry will be #3 (maxRetries = 3)
                .maxRetries(3)
                .idempotencyKey("idem-rec-4004")
                .build();

        when(recruitmentRedemptionRepository.findByRedemptionReference(recRef)).thenReturn(Optional.of(recRed));
        when(recoveryCaseRepository.findByWorkflowTypeAndOperationReference(
                CreditRedemptionWorkflowType.RECRUITMENT_FEATURE, recRef))
                .thenReturn(Optional.of(existingCase));
        when(recoveryCaseRepository.findWithLockByWorkflowTypeAndOperationReference(
                CreditRedemptionWorkflowType.RECRUITMENT_FEATURE, recRef))
                .thenReturn(Optional.of(existingCase));

        when(recruitmentFeatureService.retryOrReconcileRedemption(recRef, companyAuth))
                .thenThrow(new RuntimeException("Transient database lock timeout"));

        CreditRedemptionRecoveryCaseDto afterThirdFailure = service.recoverRedemptionOperation(recRef, companyAuth);
        assertEquals(3, afterThirdFailure.getRetryCount());
        assertEquals(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED, afterThirdFailure.getRecoveryState());
        assertEquals(RedemptionFailureClassification.AMBIGUOUS_STATE, afterThirdFailure.getFailureClassification());

        // Subsequent non-admin retry attempt must be rejected while in MANUAL_REVIEW_REQUIRED
        ReferralDomainException ex = assertThrows(ReferralDomainException.class,
                () -> service.recoverRedemptionOperation(recRef, companyAuth));
        assertEquals("ERR_MANUAL_REVIEW_REQUIRED", ex.getErrorCode());
    }

    @Test
    @DisplayName("4. Cross-System Reconciliation detects and auto-repairs Orphan Reservation and Stale Subscription Reservation")
    void testReconciliationDetectsAndAutoRepairsOrphanAndStaleReservations() {
        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, companyId))
                .thenReturn(Optional.of(companyWallet));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(companyWallet.getId()))
                .thenReturn(Collections.emptyList());

        // 1. Orphan Reservation referencing non-existent CSRED-MISSING999
        HirrCreditReservationEntity orphanRes = HirrCreditReservationEntity.builder()
                .id(501L)
                .reservationReference("CRES-ORPHAN-501")
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .reservedCreditAmount(new BigDecimal("80.00"))
                .consumedCreditAmount(BigDecimal.ZERO)
                .releasedCreditAmount(BigDecimal.ZERO)
                .reservationState(CreditReservationState.RESERVED)
                .businessOperationType("SUBSCRIPTION_NEW")
                .businessOperationReference("CSRED-MISSING999")
                .idempotencyKey("idem-orphan-501")
                .build();

        // 2. Stale RESERVED reservation on a COMPLETED Subscription Redemption
        HirrCreditReservationEntity staleSubRes = HirrCreditReservationEntity.builder()
                .id(502L)
                .reservationReference("CRES-STALE-502")
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .reservedCreditAmount(new BigDecimal("300.00"))
                .consumedCreditAmount(BigDecimal.ZERO)
                .releasedCreditAmount(BigDecimal.ZERO)
                .reservationState(CreditReservationState.RESERVED)
                .businessOperationType("SUBSCRIPTION_NEW")
                .businessOperationReference("CSRED-COMP502")
                .idempotencyKey("idem-stale-502")
                .build();

        companyWallet.setReservedCredits(new BigDecimal("380.00"));

        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(companyWallet.getId()), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(orphanRes, staleSubRes)));
        when(reservationRepository.findByCompanyIdOrderByCreatedAtDesc(eq(companyId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(orphanRes, staleSubRes)));
        when(reservationRepository.findByReservationReference("CRES-STALE-502"))
                .thenReturn(Optional.of(staleSubRes));
        when(subscriptionRedemptionRepository.findByRedemptionReference("CSRED-MISSING999"))
                .thenReturn(Optional.empty());

        HirrCreditSubscriptionRedemptionEntity completedSubRed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(61L)
                .redemptionReference("CSRED-COMP502")
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .planId(5L)
                .planCode("GROWTH_MONTHLY")
                .planName("Growth Monthly")
                .activatedSubscriptionId(777L)
                .creditsRequired(new BigDecimal("300.00"))
                .reservationReference("CRES-STALE-502")
                .redemptionStatus(SubscriptionRedemptionStatus.COMPLETED)
                .idempotencyKey("idem-sub-502")
                .requestFingerprint("fp-sub-502")
                .build();
        when(subscriptionRedemptionRepository.findByRedemptionReference("CSRED-COMP502"))
                .thenReturn(Optional.of(completedSubRed));
        when(subscriptionRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId))
                .thenReturn(List.of(completedSubRed));
        when(subscriptionRepository.findById(777L))
                .thenReturn(Optional.of(SubscriptionEntity.builder().id(777L).status(SubscriptionStatus.ACTIVE).build()));

        when(addonRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)).thenReturn(Collections.emptyList());
        when(addonPurchaseRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(resumeOperationRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(recruitmentRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)).thenReturn(Collections.emptyList());
        when(jobPromotionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));

        when(reservationService.releaseReservation(any(ReleaseCreditReservationRequest.class), eq(companyAuth)))
                .thenReturn(CreditReservationReleaseResultDto.builder()
                        .reservationReference("CRES-ORPHAN-501")
                        .releaseLedgerTxReference("CTX-REL-ORPHAN-501")
                        .build());
        when(reservationService.consumeReservation(any(ConsumeCreditReservationRequest.class), eq(companyAuth)))
                .thenReturn(CreditConsumptionResultDto.builder()
                        .reservationReference("CRES-STALE-502")
                        .consumedCreditAmount(new BigDecimal("300.00"))
                        .consumptionLedgerTxReference("CTX-CONS-STALE-502")
                        .build());

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(companyId)
                .autoRepairEnabled(true)
                .idempotencyKey("idem-recon-run-1")
                .build();

        CreditReconciliationRunResultDto result = service.executeReconciliationRun(req, companyAuth);
        assertEquals("COMPLETED", result.getRunStatus());
        assertEquals(2, result.getInconsistenciesDetected());
        assertEquals(2, result.getAutoRepairedCount());
        verify(reservationService, times(1)).releaseReservation(any(ReleaseCreditReservationRequest.class), eq(companyAuth));
        verify(reservationService, times(1)).consumeReservation(any(ConsumeCreditReservationRequest.class), eq(companyAuth));
    }

    @Test
    @DisplayName("5. Cross-System Reconciliation detects Resume & Recruitment consumption without activation and issues compensating reversals")
    void testReconciliationAutoReversesConsumedCreditsWhenActivationFailed() {
        when(accountPositionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(companyWallet)));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(companyWallet.getId()), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(companyWallet.getId()))
                .thenReturn(Collections.emptyList());
        when(subscriptionRedemptionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(addonRedemptionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(addonPurchaseRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));
        when(jobPromotionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(Collections.emptyList()));

        // Failed Resume operation that consumed 25.00 credits without reversal
        HirrCreditResumeOperationEntity failedResumeWithCharge = HirrCreditResumeOperationEntity.builder()
                .id(71L)
                .operationReference("RCROP-FAIL-71")
                .operationType(ResumeCreditOperationType.PROFILE_ENRICHMENT)
                .featureType(RedeemableFeatureType.PROFILE_ENRICHMENT)
                .featureCode("PROFILE_ENRICHMENT")
                .billingMode(ResumeOperationBillingMode.CREDIT_PAID)
                .operationStatus(ResumeCreditOperationStatus.FAILED)
                .billingStatus(ResumeCreditBillingStatus.CREDITS_CONSUMED)
                .ownerUserId(77L)
                .documentId(401L)
                .creditsRequired(new BigDecimal("25.00"))
                .creditsConsumed(new BigDecimal("25.00"))
                .consumptionLedgerTxRef("CTX-RES-71")
                .idempotencyKey("idem-res-71")
                .requestFingerprint("fp-71")
                .initiatedByUserId(77L)
                .build();

        // Failed Recruitment feature redemption that consumed 100.00 credits without reversal
        HirrCreditRecruitmentFeatureRedemptionEntity failedRecWithCharge = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .id(72L)
                .redemptionReference("RFCRED-FAIL-72")
                .operationType(RecruitmentCreditFeatureOperationType.FEATURED_JOB_LISTING)
                .featureType(RedeemableFeatureType.FEATURED_JOB_LISTING)
                .featureCode("FEATURED_JOB_LISTING_14D")
                .billingMode(RecruitmentFeatureBillingMode.CREDIT_PAID)
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.FAILED)
                .activationStatus(RecruitmentFeatureActivationStatus.FAILED)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .creditsRequired(new BigDecimal("100.00"))
                .creditsConsumed(new BigDecimal("100.00"))
                .consumptionLedgerTxRef("CTX-REC-72")
                .idempotencyKey("idem-rec-72")
                .requestFingerprint("fp-72")
                .initiatedByUserId(77L)
                .build();

        when(resumeOperationRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(failedResumeWithCharge)));
        when(recruitmentRedemptionRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(failedRecWithCharge)));

        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(adminAuth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .compensatingTransactionReference("CTX-COMP-REV-999")
                        .build());

        CreditReconciliationRunResultDto result = service.executeReconciliationRun(
                ExecuteCreditReconciliationRequest.builder()
                        .autoRepairEnabled(true)
                        .idempotencyKey("idem-recon-run-2")
                        .build(),
                adminAuth
        );

        assertEquals(2, result.getInconsistenciesDetected());
        assertEquals(2, result.getAutoRepairedCount());
        assertEquals("CTX-COMP-REV-999", failedResumeWithCharge.getReversalLedgerTxRef());
        assertEquals("CTX-COMP-REV-999", failedRecWithCharge.getReversalLedgerTxRef());
        verify(reservationService, times(2)).reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(adminAuth));
    }

    @Test
    @DisplayName("6. Repeated Reconciliation Run & Finding Resolution Idempotency: No duplicate corrective actions")
    void testRepeatedReconciliationAndFindingResolutionIdempotency() {
        HirrCreditReconciliationRunEntity existingRun = HirrCreditReconciliationRunEntity.builder()
                .id(209L)
                .runReference("CRUN-EXISTING-209")
                .runStatus("COMPLETED")
                .inconsistenciesDetected(1)
                .autoRepairedCount(1)
                .idempotencyKey("idem-recon-dup")
                .build();
        when(reconciliationRunRepository.findByIdempotencyKey("idem-recon-dup")).thenReturn(Optional.of(existingRun));
        when(reconciliationFindingRepository.findByRunReferenceOrderByCreatedAtAsc("CRUN-EXISTING-209"))
                .thenReturn(Collections.emptyList());

        CreditReconciliationRunResultDto replayRun = service.executeReconciliationRun(
                ExecuteCreditReconciliationRequest.builder().idempotencyKey("idem-recon-dup").build(),
                adminAuth
        );
        assertTrue(replayRun.isIdempotentReplay());
        assertEquals("CRUN-EXISTING-209", replayRun.getRunReference());
        verify(accountPositionRepository, never()).findAll(any(Pageable.class));

        // Admin manual resolution of a MANUAL_REVIEW_REQUIRED finding
        HirrCreditReconciliationFindingEntity openFinding = HirrCreditReconciliationFindingEntity.builder()
                .id(310L)
                .findingReference("CFIND-310")
                .runId(209L)
                .runReference("CRUN-EXISTING-209")
                .discrepancyKey("DISC-310")
                .category(CreditReconciliationCategory.RESUME_PROCESSING_INCONSISTENCY)
                .discrepancyType("CHARGED_WHEN_COVERED_BY_INCLUDED_QUOTA")
                .ledgerTxReference("CTX-OVERCHARGE-310")
                .resolutionStatus(CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED)
                .description("Charged when covered by quota")
                .build();
        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-310"))
                .thenReturn(Optional.of(openFinding));
        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(adminAuth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .compensatingTransactionReference("CTX-REV-310")
                        .build());

        CreditReconciliationFindingDto resolved = service.resolveReconciliationFinding(
                "CFIND-310",
                ResolveCreditReconciliationFindingRequest.builder()
                        .resolutionAction("COMPENSATE_CREDITS")
                        .resolutionNotes("Approved compensating credit reversal for quota-covered resume parse")
                        .idempotencyKey("idem-resolve-310")
                        .build(),
                adminAuth
        );
        assertEquals(CreditReconciliationFindingStatus.MANUALLY_RESOLVED, resolved.getResolutionStatus());
        assertEquals("CTX-REV-310", resolved.getCorrectiveTxReference());

        // Second call to resolve the same finding is idempotent and does not issue a second reversal
        CreditReconciliationFindingDto secondCall = service.resolveReconciliationFinding(
                "CFIND-310",
                ResolveCreditReconciliationFindingRequest.builder()
                        .resolutionAction("COMPENSATE_CREDITS")
                        .idempotencyKey("idem-resolve-310")
                        .build(),
                adminAuth
        );
        assertEquals(CreditReconciliationFindingStatus.MANUALLY_RESOLVED, secondCall.getResolutionStatus());
        verify(reservationService, times(1)).reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(adminAuth));
    }

    @Test
    @DisplayName("7. Security & Tenant Boundary Enforcement: Cross-tenant recovery and unauthorized reconciliation are rejected")
    void testSecurityAndTenantBoundaryEnforcement() {
        String opRef = "CSRED-SEC5005";
        HirrCreditSubscriptionRedemptionEntity subRed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(50L)
                .redemptionReference(opRef)
                .accountPositionId(companyWallet.getId())
                .walletReference(companyWallet.getAccountReference())
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(companyId)
                .planId(5L)
                .planCode("ENTERPRISE_ANNUAL")
                .planName("Enterprise Annual")
                .creditsRequired(new BigDecimal("500.00"))
                .redemptionStatus(SubscriptionRedemptionStatus.CREDITS_RESERVED)
                .idempotencyKey("idem-sec-5005")
                .requestFingerprint("fp-sec-5005")
                .build();
        when(subscriptionRedemptionRepository.findByRedemptionReference(opRef)).thenReturn(Optional.of(subRed));

        // Outsider user not in companyId=500 cannot inspect or recover company operation
        assertThrows(UnauthorizedException.class,
                () -> service.getOrSynchronizeRecoveryCase(opRef, outsiderAuth));
        assertThrows(UnauthorizedException.class,
                () -> service.recoverRedemptionOperation(opRef, outsiderAuth));

        // Non-admin user cannot trigger platform-wide reconciliation or resolve findings
        assertThrows(UnauthorizedException.class,
                () -> service.executeReconciliationRun(new ExecuteCreditReconciliationRequest(), outsiderAuth));
        assertThrows(UnauthorizedException.class,
                () -> service.resolveReconciliationFinding("CFIND-310",
                        ResolveCreditReconciliationFindingRequest.builder().resolutionAction("DISMISS_AS_VALID").build(),
                        companyAuth));
    }

    @Test
    @DisplayName("8. Recovery State Machine Validation: Illegal state regression is rejected")
    void testRecoveryStateMachineTransitionValidation() {
        assertTrue(CreditRedemptionRecoveryState.REQUESTED.canTransitionTo(CreditRedemptionRecoveryState.CREDITS_RESERVED));
        assertTrue(CreditRedemptionRecoveryState.CREDITS_RESERVED.canTransitionTo(CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED));
        assertTrue(CreditRedemptionRecoveryState.BUSINESS_ACTION_COMPLETED.canTransitionTo(CreditRedemptionRecoveryState.CREDITS_CONSUMED));
        assertTrue(CreditRedemptionRecoveryState.RETRY_PENDING.canTransitionTo(CreditRedemptionRecoveryState.MANUAL_REVIEW_REQUIRED));

        // Terminal state CREDITS_CONSUMED cannot regress back to REQUESTED or CREDITS_RESERVED
        assertFalse(CreditRedemptionRecoveryState.CREDITS_CONSUMED.canTransitionTo(CreditRedemptionRecoveryState.REQUESTED));
        assertFalse(CreditRedemptionRecoveryState.CREDITS_CONSUMED.canTransitionTo(CreditRedemptionRecoveryState.CREDITS_RESERVED));
    }
}

