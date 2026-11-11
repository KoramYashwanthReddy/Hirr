package com.hyrrapp.modules.referral.testing.module98;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRedemptionRecoveryAndReconciliationServiceImpl;
import com.hyrrapp.modules.referral.model.RewardMilestone;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 98: End-to-End Financial Reconciliation Scenarios A through F.
 * Verifies end-to-end lifecycle integrity, non-destructive resolution workflows,
 * audit preservation, and concurrent idempotency.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 98: End-to-End Financial Reconciliation Scenarios A through F")
public class ReferralFinancialReconciliationEndToEndScenariosTest {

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

    @InjectMocks
    private HirrCreditRedemptionRecoveryAndReconciliationServiceImpl reconciliationService;

    private Authentication superAdminAuth;
    private final Long testCompanyId = 500L;
    private final Long testUserId = 77L;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirr.com")
                .role(Role.SUPER_ADMIN)
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .companyId(testCompanyId)
                .userId(testUserId)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyId, testUserId))
                .thenReturn(Optional.of(member));

        lenient().when(reconciliationRunRepository.saveAndFlush(any(HirrCreditReconciliationRunEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditReconciliationRunEntity run = inv.getArgument(0);
                    if (run.getId() == null) run.setId(101L);
                    return run;
                });
        lenient().when(reconciliationRunRepository.save(any(HirrCreditReconciliationRunEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(reconciliationFindingRepository.save(any(HirrCreditReconciliationFindingEntity.class)))
                .thenAnswer(inv -> {
                    HirrCreditReconciliationFindingEntity finding = inv.getArgument(0);
                    if (finding.getId() == null) finding.setId(201L);
                    return finding;
                });

        // Lenient defaults
        lenient().when(accountPositionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(reservationRepository.findByCompanyIdOrderByCreatedAtDesc(anyLong(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(anyLong(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(reservationRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(subscriptionRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        lenient().when(subscriptionRedemptionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(addonRedemptionRepository.findByCompanyIdOrderByCreatedAtDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        lenient().when(addonRedemptionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(addonPurchaseRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(jobPromotionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(resumeOperationRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(recruitmentRedemptionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        lenient().when(creditAwardRecordRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(ledgerTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        lenient().when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        lenient().when(ledgerTransactionRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        lenient().when(ledgerTransactionRepository.findByTransactionTypeOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
    }

    /**
     * Scenario A: Normal reward issuance produces 0 false discrepancies.
     */
    @Test
    @DisplayName("Scenario A: Legitimate reward and consistent ledger yields zero discrepancies")
    void testScenarioA_LegitimateRewardProducesZeroDiscrepancies() {
        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("100.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(881L)
                .creditAwardReference("CAR-ACME-881")
                .referralSubmissionId(101L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .accountPositionId(901L)
                .creditQuantity(new BigDecimal("100.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-TX-881")
                .build();

        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(771L)
                .transactionReference("CTX-TX-881")
                .accountPositionId(901L)
                .companyId(testCompanyId)
                .availableAfter(new BigDecimal("100.00"))
                .creditQuantity(new BigDecimal("100.00"))
                .build();

        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, testCompanyId))
                .thenReturn(Optional.of(wallet));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(wallet.getId()), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId()))
                .thenReturn(List.of(tx));
        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId)).thenReturn(List.of(award));
        when(ledgerTransactionRepository.findByTransactionReference("CTX-TX-881")).thenReturn(Optional.of(tx));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto response = reconciliationService.executeReconciliationRun(req, superAdminAuth);

        assertThat(response).isNotNull();
        assertThat(response.getInconsistenciesDetected()).isEqualTo(0);
        assertThat(response.getRunStatus()).isEqualTo("COMPLETED");
    }

    /**
     * Scenario B: Missing Financial Effect -> Detected -> Resolved via REPAIR_MISSING_AWARD_LEDGER_TX -> Clean rerun.
     */
    @Test
    @DisplayName("Scenario B: Missing award ledger entry detected, repaired idempotently, clean rerun")
    void testScenarioB_MissingAwardLedgerRepairedAndCleanRerun() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(882L)
                .creditAwardReference("CAR-ACME-882")
                .referralSubmissionId(102L)
                .qualifyingMilestone(RewardMilestone.FIRST_INTERVIEW_COMPLETED)
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .accountPositionId(901L)
                .creditQuantity(new BigDecimal("50.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference(null) // Missing!
                .build();

        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .build();

        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId)).thenReturn(List.of(award));

        // 1. Initial scan detects the missing ledger record
        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto run1 = reconciliationService.executeReconciliationRun(req, superAdminAuth);
        assertThat(run1.getInconsistenciesDetected()).isGreaterThanOrEqualTo(1);

        // 2. Perform authorized repair
        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(305L)
                .findingReference("CFIND-305")
                .discrepancyType("REWARD_LEDGER_RECORD_MISSING")
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .businessResourceId(882L)
                .operationReference("CAR-ACME-882")
                .accountPositionId(901L)
                .expectedCredits(new BigDecimal("50.00"))
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-305")).thenReturn(Optional.of(finding));
        when(creditAwardRecordRepository.findById(882L)).thenReturn(Optional.of(award));
        when(accountPositionRepository.findWithLockById(901L)).thenReturn(Optional.of(wallet));
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), eq(superAdminAuth)))
                .thenReturn(HirrCreditLedgerTransactionDto.builder()
                        .transactionReference("CTX-REPAIRED-882")
                        .creditQuantity(new BigDecimal("50.00"))
                        .build());

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("REPAIR_MISSING_AWARD_LEDGER_TX")
                .resolutionNotes("Resolution for Scenario B")
                .build();

        CreditReconciliationFindingDto resolved = reconciliationService.resolveReconciliationFinding(
                "CFIND-305", resolveReq, superAdminAuth
        );
        assertThat(resolved.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
        assertThat(award.getLedgerTransactionReference()).isEqualTo("CTX-REPAIRED-882");

        // 3. Rerun produces clean result
        HirrCreditLedgerTransactionEntity repairedTx = HirrCreditLedgerTransactionEntity.builder()
                .id(990L)
                .transactionReference("CTX-REPAIRED-882")
                .availableAfter(new BigDecimal("50.00"))
                .creditQuantity(new BigDecimal("50.00"))
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-REPAIRED-882")).thenReturn(Optional.of(repairedTx));

        wallet.setAvailableCredits(new BigDecimal("50.00"));
        wallet.setWalletStatus(HirrCreditWalletStatus.ACTIVE);
        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, testCompanyId))
                .thenReturn(Optional.of(wallet));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(wallet.getId()), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId()))
                .thenReturn(List.of(repairedTx));

        CreditReconciliationRunResultDto rerun = reconciliationService.executeReconciliationRun(req, superAdminAuth);
        assertThat(rerun.getInconsistenciesDetected()).isEqualTo(0);
        assertThat(rerun.getRunStatus()).isEqualTo("COMPLETED");
    }

    /**
     * Scenario C: Wallet Projection Mismatch -> Detected -> Resolved via RECONCILE_WALLET_BALANCE -> Clean rerun.
     */
    @Test
    @DisplayName("Scenario C: Wallet balance mismatch detected, synced from ledger, clean rerun")
    void testScenarioC_WalletProjectionMismatchRepairedAndCleanRerun() {
        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("300.00")) // Wallet out of sync
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        HirrCreditLedgerTransactionEntity latestTx = HirrCreditLedgerTransactionEntity.builder()
                .id(1005L)
                .transactionReference("CTX-SNAP-1005")
                .accountPositionId(901L)
                .availableAfter(new BigDecimal("450.00"))
                .pendingAfter(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .build();

        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, testCompanyId))
                .thenReturn(Optional.of(wallet));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(901L), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(901L))
                .thenReturn(List.of(latestTx));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        // 1. Initial scan flags mismatch
        CreditReconciliationRunResultDto run1 = reconciliationService.executeReconciliationRun(req, superAdminAuth);
        assertThat(run1.getInconsistenciesDetected()).isGreaterThanOrEqualTo(1);

        // 2. Perform RECONCILE_WALLET_BALANCE
        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(306L)
                .findingReference("CFIND-306")
                .discrepancyType("WALLET_LEDGER_BALANCE_MISMATCH")
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .accountPositionId(901L)
                .expectedCredits(new BigDecimal("450.00"))
                .actualCredits(new BigDecimal("300.00"))
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-306")).thenReturn(Optional.of(finding));
        when(accountPositionRepository.findWithLockById(901L)).thenReturn(Optional.of(wallet));

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("RECONCILE_WALLET_BALANCE")
                .resolutionNotes("Sync wallet projection from ledger")
                .build();

        CreditReconciliationFindingDto resolved = reconciliationService.resolveReconciliationFinding(
                "CFIND-306", resolveReq, superAdminAuth
        );
        assertThat(resolved.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);

        // 3. Rerun with wallet updated to 450 produces clean result
        wallet.setAvailableCredits(new BigDecimal("450.00"));
        CreditReconciliationRunResultDto rerun = reconciliationService.executeReconciliationRun(req, superAdminAuth);
        assertThat(rerun.getInconsistenciesDetected()).isEqualTo(0);
        assertThat(rerun.getRunStatus()).isEqualTo("COMPLETED");
    }

    /**
     * Scenario D: Duplicate Reward Issuance -> Detected -> Escalated for Manual Review (no silent deletion).
     */
    @Test
    @DisplayName("Scenario D: Duplicate reward issuance detected, marked MANUAL_REVIEW_REQUIRED, historical records preserved")
    void testScenarioD_DuplicateRewardEscalatedForManualReviewWithoutSilentDeletion() {
        ReferralCreditAwardRecordEntity award1 = ReferralCreditAwardRecordEntity.builder()
                .id(901L)
                .creditAwardReference("CAR-DUP-A")
                .referralSubmissionId(88L)
                .qualifyingMilestone(RewardMilestone.OFFER_ACCEPTED)
                .companyId(testCompanyId)
                .creditQuantity(new BigDecimal("200.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-TX-A")
                .build();

        ReferralCreditAwardRecordEntity award2 = ReferralCreditAwardRecordEntity.builder()
                .id(902L)
                .creditAwardReference("CAR-DUP-B")
                .referralSubmissionId(88L)
                .qualifyingMilestone(RewardMilestone.OFFER_ACCEPTED)
                .companyId(testCompanyId)
                .creditQuantity(new BigDecimal("200.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-TX-B")
                .build();

        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId)).thenReturn(List.of(award1, award2));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto response = reconciliationService.executeReconciliationRun(req, superAdminAuth);

        assertThat(response.getInconsistenciesDetected()).isGreaterThanOrEqualTo(1);
        verify(reconciliationFindingRepository).save(argThat(finding ->
                "DUPLICATE_REWARD_ISSUANCE".equals(finding.getDiscrepancyType()) &&
                finding.getResolutionStatus() == CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED
        ));

        // Verify neither award record was deleted from the repository
        verify(creditAwardRecordRepository, never()).delete(any(ReferralCreditAwardRecordEntity.class));
        verify(creditAwardRecordRepository, never()).deleteById(anyLong());
    }

    /**
     * Scenario E: Redemption & Entitlement Inconsistency -> Detected -> Compensating reversal -> Clean state.
     */
    @Test
    @DisplayName("Scenario E: Consumed credits without entitlement activation compensated via COMPENSATE_CREDITS")
    void testScenarioE_ActivationFailedCompensatedViaReversal() {
        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(308L)
                .findingReference("CFIND-308")
                .discrepancyType("ACTIVATION_FAILED_AFTER_CONSUMPTION")
                .category(CreditReconciliationCategory.ENTITLEMENT_INCONSISTENCY)
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .accountPositionId(901L)
                .ledgerTxReference("CTX-CONSUME-99")
                .expectedCredits(new BigDecimal("150.00"))
                .actualCredits(BigDecimal.ZERO)
                .creditDiscrepancyDelta(new BigDecimal("150.00"))
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-308")).thenReturn(Optional.of(finding));
        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), eq(superAdminAuth)))
                .thenReturn(CreditTransactionReversalDto.builder()
                        .compensatingTransactionReference("CTX-REV-COMP-99")
                        .build());

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("COMPENSATE_CREDITS")
                .resolutionNotes("Reverse consumed credits due to failed downstream entitlement")
                .build();

        CreditReconciliationFindingDto resolved = reconciliationService.resolveReconciliationFinding(
                "CFIND-308", resolveReq, superAdminAuth
        );

        assertThat(resolved.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
        verify(reservationService).reverseTransaction(argThat(revReq ->
                "CTX-CONSUME-99".equals(revReq.getOriginalTransactionReference()) &&
                revReq.getReversalReasonType() == CreditReversalReasonType.ENTITLEMENT_PROVISIONING_FAILURE
        ), eq(superAdminAuth));
    }

    /**
     * Scenario F: Concurrent reconciliation and resolution calls preserve idempotency without duplicate actions.
     */
    @Test
    @DisplayName("Scenario F: Concurrent reconciliation execution preserves idempotency and prevents race conditions")
    void testScenarioF_ConcurrentReconciliationExecution() throws InterruptedException {
        int threadCount = 8;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);

        HirrCreditReconciliationRunEntity existingRun = HirrCreditReconciliationRunEntity.builder()
                .id(999L)
                .runReference("CRUN-IDEM-999")
                .idempotencyKey("IDEM-CONCUR-KEY")
                .runStatus("COMPLETED_CLEAN")
                .build();

        when(reconciliationRunRepository.findByIdempotencyKey("IDEM-CONCUR-KEY")).thenReturn(Optional.of(existingRun));

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                            .idempotencyKey("IDEM-CONCUR-KEY")
                            .build();
                    CreditReconciliationRunResultDto res = reconciliationService.executeReconciliationRun(req, superAdminAuth);
                    if ("CRUN-IDEM-999".equals(res.getRunReference())) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    // Ignored in concurrency test
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean finished = doneLatch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(successCount.get()).isEqualTo(threadCount);
        verify(reconciliationRunRepository, never()).save(argThat(r -> r.getId() == null));
    }
}
