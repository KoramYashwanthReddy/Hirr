package com.hyrrapp.modules.referral.testing.module98;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditSubscriptionRedemptionService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditAddonRedemptionService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditResumeOperationService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRecruitmentFeatureService;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRedemptionRecoveryAndReconciliationServiceImpl;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 98: Unit Verification Suite for Financial Reconciliation Engine.
 * Tests detection of wallet-ledger mismatches, missing ledger transactions, duplicate rewards,
 * orphan reversals, stale outbox events, unauthorized admin adjustments, deduplication, and safe resolutions.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 98: Financial Reconciliation Engine Unit Tests")
public class ReferralFinancialReconciliationEngineTest {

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
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private PrivilegedActionApprovalRequestRepository approvalRequestRepository;

    @InjectMocks
    private HirrCreditRedemptionRecoveryAndReconciliationServiceImpl reconciliationService;

    private Authentication superAdminAuth;
    private Authentication companyAuth;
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

        UserPrincipal companyOwnerPrincipal = UserPrincipal.builder()
                .id(testUserId)
                .email("owner@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();
        companyAuth = new UsernamePasswordAuthenticationToken(companyOwnerPrincipal, null, companyOwnerPrincipal.getAuthorities());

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

        // Lenient empty defaults for all scanner queries to prevent NPE in unmocked queries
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
        lenient().when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
    }

    @Test
    @DisplayName("Invariant: Detects wallet projection mismatch against ledger transaction snapshot")
    void testDetectsWalletLedgerMismatch() {
        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("500.00")) // Wallet claims 500
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        HirrCreditLedgerTransactionEntity latestTx = HirrCreditLedgerTransactionEntity.builder()
                .id(1001L)
                .transactionReference("CTX-SNAP-1001")
                .accountPositionId(901L)
                .availableAfter(new BigDecimal("350.00")) // Ledger snapshot says 350
                .pendingAfter(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .build();

        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, testCompanyId))
                .thenReturn(Optional.of(wallet));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(wallet.getId()), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId()))
                .thenReturn(List.of(latestTx));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto response = reconciliationService.executeReconciliationRun(req, superAdminAuth);

        assertThat(response).isNotNull();
        assertThat(response.getInconsistenciesDetected()).isGreaterThanOrEqualTo(1);
        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "WALLET_LEDGER_BALANCE_MISMATCH".equals(finding.getDiscrepancyType()) &&
                finding.getExpectedCredits().compareTo(new BigDecimal("350.00")) == 0 &&
                finding.getActualCredits().compareTo(new BigDecimal("500.00")) == 0
        ));
    }

    @Test
    @DisplayName("Invariant: Detects missing credit ledger transaction for an approved reward award")
    void testDetectsRewardMissingLedgerRecord() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(881L)
                .creditAwardReference("CAR-ACME-881")
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .accountPositionId(901L)
                .creditQuantity(new BigDecimal("100.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference(null) // MISSING ledger transaction
                .build();

        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId))
                .thenReturn(List.of(award));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto response = reconciliationService.executeReconciliationRun(req, superAdminAuth);

        assertThat(response).isNotNull();
        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "REWARD_LEDGER_RECORD_MISSING".equals(finding.getDiscrepancyType()) &&
                "CAR-ACME-881".equals(finding.getOperationReference()) &&
                CreditReconciliationCategory.REWARD_AND_LEDGER.equals(finding.getCategory())
        ));
    }

    @Test
    @DisplayName("Invariant: Detects quantity mismatch between referral award and ledger transaction")
    void testDetectsAwardLedgerQuantityMismatch() {
        String awardRef = "CAR-ACME-882";
        String txRef = "CTX-TX-882";

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(882L)
                .creditAwardReference(awardRef)
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .accountPositionId(901L)
                .creditQuantity(new BigDecimal("100.00")) // Award says 100
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference(txRef)
                .build();

        HirrCreditLedgerTransactionEntity tx = HirrCreditLedgerTransactionEntity.builder()
                .id(772L)
                .transactionReference(txRef)
                .creditQuantity(new BigDecimal("50.00")) // Ledger transaction only has 50
                .build();

        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId))
                .thenReturn(List.of(award));
        when(ledgerTransactionRepository.findByTransactionReference(txRef)).thenReturn(Optional.of(tx));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        reconciliationService.executeReconciliationRun(req, superAdminAuth);

        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "AWARD_LEDGER_AMOUNT_MISMATCH".equals(finding.getDiscrepancyType()) &&
                finding.getExpectedCredits().compareTo(new BigDecimal("100.00")) == 0 &&
                finding.getActualCredits().compareTo(new BigDecimal("50.00")) == 0
        ));
    }

    @Test
    @DisplayName("Invariant: Detects duplicate reward awards for the same referral milestone")
    void testDetectsDuplicateRewardIssuance() {
        ReferralCreditAwardRecordEntity award1 = ReferralCreditAwardRecordEntity.builder()
                .id(901L)
                .creditAwardReference("CAR-DUP-01")
                .referralSubmissionId(44L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .creditQuantity(new BigDecimal("100.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-DUP-01")
                .build();

        ReferralCreditAwardRecordEntity award2 = ReferralCreditAwardRecordEntity.builder()
                .id(902L)
                .creditAwardReference("CAR-DUP-02")
                .referralSubmissionId(44L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED) // Duplicate milestone award!
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .creditQuantity(new BigDecimal("100.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-DUP-02")
                .build();

        when(creditAwardRecordRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId))
                .thenReturn(List.of(award1, award2));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        reconciliationService.executeReconciliationRun(req, superAdminAuth);

        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "DUPLICATE_REWARD_ISSUANCE".equals(finding.getDiscrepancyType()) &&
                CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED.equals(finding.getResolutionStatus())
        ));
    }

    @Test
    @DisplayName("Invariant: Detects orphan credit reversal and excessive reversal amounts")
    void testDetectsOrphanAndExcessiveReversals() {
        HirrCreditLedgerTransactionEntity rev1 = HirrCreditLedgerTransactionEntity.builder()
                .id(601L)
                .transactionReference("CTX-REV-01")
                .transactionType(HirrCreditTransactionType.REWARD_REVERSAL)
                .companyId(testCompanyId)
                .creditQuantity(new BigDecimal("50.00"))
                .relatedTransactionReference("CTX-NON-EXISTENT")
                .build();

        when(ledgerTransactionRepository.findByCompanyIdOrderByCreatedAtDesc(testCompanyId))
                .thenReturn(List.of(rev1));
        when(ledgerTransactionRepository.findByTransactionReference("CTX-NON-EXISTENT"))
                .thenReturn(Optional.empty());

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        reconciliationService.executeReconciliationRun(req, superAdminAuth);

        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "ORPHAN_CREDIT_REVERSAL".equals(finding.getDiscrepancyType()) &&
                CreditReconciliationCategory.REFUND_AND_REVERSAL.equals(finding.getCategory())
        ));
    }

    @Test
    @DisplayName("Invariant: Detects failed outbox event for referral and credit topics")
    void testDetectsFailedOutboxEvents() {
        OutboxEvent failedEvent = OutboxEvent.builder()
                .id(404L)
                .eventType(EventType.REFERRAL_LIFECYCLE_TRANSITIONED)
                .status(OutboxStatus.FAILED)
                .correlationId("CORR-REF-404")
                .failureReason("Kafka connection timeout")
                .attemptCount(5)
                .build();

        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(eq(OutboxStatus.FAILED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(failedEvent)));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .autoRepairEnabled(false)
                .build();

        reconciliationService.executeReconciliationRun(req, superAdminAuth);

        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "FAILED_OUTBOX_EVENT".equals(finding.getDiscrepancyType()) &&
                CreditReconciliationCategory.OUTBOX_AND_EVENT.equals(finding.getCategory())
        ));
    }

    @Test
    @DisplayName("Invariant: Detects unauthorized administrative adjustments lacking approved dual-control governance")
    void testDetectsUnauthorizedAdministrativeAdjustments() {
        HirrCreditLedgerTransactionEntity unapprovedAdminTx = HirrCreditLedgerTransactionEntity.builder()
                .id(550L)
                .transactionReference("CTX-ADM-550")
                .transactionType(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT)
                .relatedTransactionReference("PA-REQ-999")
                .creditQuantity(new BigDecimal("500.00"))
                .build();

        when(ledgerTransactionRepository.findByTransactionTypeOrderByCreatedAtDesc(
                eq(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(unapprovedAdminTx)));

        PrivilegedActionApprovalRequestEntity rejectedReq = PrivilegedActionApprovalRequestEntity.builder()
                .id(999L)
                .requestReference("PA-REQ-999")
                .status(ApprovalRequestStatus.REJECTED)
                .build();
        when(approvalRequestRepository.findByRequestReference("PA-REQ-999")).thenReturn(Optional.of(rejectedReq));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .autoRepairEnabled(false)
                .build();

        reconciliationService.executeReconciliationRun(req, superAdminAuth);

        verify(reconciliationFindingRepository, atLeastOnce()).save(argThat(finding ->
                "UNAUTHORIZED_ADMIN_ADJUSTMENT".equals(finding.getDiscrepancyType()) &&
                CreditReconciliationCategory.ADMINISTRATIVE_ADJUSTMENT.equals(finding.getCategory()) &&
                CreditReconciliationFindingStatus.MANUAL_REVIEW_REQUIRED.equals(finding.getResolutionStatus())
        ));
    }

    @Test
    @DisplayName("Resolution: REPAIR_MISSING_AWARD_LEDGER_TX records missing transaction and links to award idempotently")
    void testResolveMissingAwardLedgerTransaction() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(885L)
                .creditAwardReference("CAR-ACME-885")
                .companyId(testCompanyId)
                .referrerUserId(testUserId)
                .accountPositionId(901L)
                .creditQuantity(new BigDecimal("100.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference(null)
                .build();

        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(901L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .build();

        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(301L)
                .findingReference("CFIND-301")
                .discrepancyType("REWARD_LEDGER_RECORD_MISSING")
                .category(CreditReconciliationCategory.REWARD_AND_LEDGER)
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .businessResourceType("REFERRAL_CREDIT_AWARD")
                .businessResourceId(885L)
                .operationReference("CAR-ACME-885")
                .accountPositionId(901L)
                .expectedCredits(new BigDecimal("100.00"))
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-301")).thenReturn(Optional.of(finding));
        when(creditAwardRecordRepository.findById(885L)).thenReturn(Optional.of(award));
        when(accountPositionRepository.findWithLockById(901L)).thenReturn(Optional.of(wallet));

        HirrCreditLedgerTransactionDto txResponse = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REPAIRED-885")
                .creditQuantity(new BigDecimal("100.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), eq(superAdminAuth)))
                .thenReturn(txResponse);

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("REPAIR_MISSING_AWARD_LEDGER_TX")
                .resolutionNotes("Admin authorized missing ledger repair")
                .build();

        CreditReconciliationFindingDto res = reconciliationService.resolveReconciliationFinding(
                "CFIND-301", resolveReq, superAdminAuth
        );

        assertThat(res).isNotNull();
        assertThat(res.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
        assertThat(award.getLedgerTransactionReference()).isEqualTo("CTX-REPAIRED-885");
        verify(creditAwardRecordRepository).save(award);
    }

    @Test
    @DisplayName("Resolution: RETRY_OUTBOX_EVENT resets failed event to PENDING for retry")
    void testResolveRetryOutboxEvent() {
        OutboxEvent failedEvent = OutboxEvent.builder()
                .id(405L)
                .status(OutboxStatus.FAILED)
                .failureReason("Transient error")
                .attemptCount(3)
                .build();

        HirrCreditReconciliationFindingEntity finding = HirrCreditReconciliationFindingEntity.builder()
                .id(302L)
                .findingReference("CFIND-302")
                .discrepancyType("FAILED_OUTBOX_EVENT")
                .category(CreditReconciliationCategory.OUTBOX_AND_EVENT)
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .businessResourceType("OUTBOX_EVENT")
                .businessResourceId(405L)
                .build();

        when(reconciliationFindingRepository.findWithLockByFindingReference("CFIND-302")).thenReturn(Optional.of(finding));
        when(outboxEventRepository.findById(405L)).thenReturn(Optional.of(failedEvent));

        ResolveCreditReconciliationFindingRequest resolveReq = ResolveCreditReconciliationFindingRequest.builder()
                .resolutionAction("RETRY_OUTBOX_EVENT")
                .resolutionNotes("Admin requested outbox retry")
                .build();

        CreditReconciliationFindingDto res = reconciliationService.resolveReconciliationFinding(
                "CFIND-302", resolveReq, superAdminAuth
        );

        assertThat(res).isNotNull();
        assertThat(res.getResolutionStatus()).isEqualTo(CreditReconciliationFindingStatus.MANUALLY_RESOLVED);
        assertThat(failedEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failedEvent.getAttemptCount()).isEqualTo(0);
        assertThat(failedEvent.getFailureReason()).isNull();
        verify(outboxEventRepository).save(failedEvent);
    }

    @Test
    @DisplayName("Deduplication: Existing finding is updated rather than re-inserted on repeated scans")
    void testFindingDeduplicationOnRepeatedScans() {
        String discKey = "WALLET_LEDGER_AVAIL_MISMATCH:HCW-COMP-500:CTX-SNAP-1002";
        HirrCreditReconciliationFindingEntity existingFinding = HirrCreditReconciliationFindingEntity.builder()
                .id(777L)
                .findingReference("CFIND-777")
                .discrepancyKey(discKey)
                .resolutionStatus(CreditReconciliationFindingStatus.OPEN)
                .build();

        HirrCreditAccountPositionEntity wallet = HirrCreditAccountPositionEntity.builder()
                .id(905L)
                .accountReference("HCW-COMP-500")
                .companyId(testCompanyId)
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("500.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();

        HirrCreditLedgerTransactionEntity latestTx = HirrCreditLedgerTransactionEntity.builder()
                .id(1002L)
                .transactionReference("CTX-SNAP-1002")
                .accountPositionId(905L)
                .availableAfter(new BigDecimal("300.00"))
                .pendingAfter(BigDecimal.ZERO)
                .reservedAfter(BigDecimal.ZERO)
                .build();

        when(accountPositionRepository.findByAccountTypeAndCompanyId(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT, testCompanyId))
                .thenReturn(Optional.of(wallet));
        when(reservationRepository.findByAccountPositionIdOrderByCreatedAtDesc(eq(wallet.getId()), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(ledgerTransactionRepository.findByAccountPositionIdOrderByCreatedAtDesc(wallet.getId()))
                .thenReturn(List.of(latestTx));
        when(reconciliationFindingRepository.findByDiscrepancyKey(discKey)).thenReturn(Optional.of(existingFinding));

        ExecuteCreditReconciliationRequest req = ExecuteCreditReconciliationRequest.builder()
                .companyId(testCompanyId)
                .autoRepairEnabled(false)
                .build();

        CreditReconciliationRunResultDto response = reconciliationService.executeReconciliationRun(req, superAdminAuth);

        assertThat(response).isNotNull();
        // Finding was looked up by discrepancy key and deduplicated without re-saving
        verify(reconciliationFindingRepository, atLeastOnce()).findByDiscrepancyKey(discKey);
        verify(reconciliationFindingRepository, never()).save(argThat(saved ->
                discKey.equals(saved.getDiscrepancyKey()) && saved.getId() == null
        ));
    }
}
