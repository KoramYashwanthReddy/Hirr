package com.hyrrapp.modules.referral.compensation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignBountyReservationRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.compensation.dto.*;
import com.hyrrapp.modules.referral.compensation.entity.ReferralRewardCompensationRecordEntity;
import com.hyrrapp.modules.referral.compensation.enums.CompensationImpactDecisionOutcome;
import com.hyrrapp.modules.referral.compensation.enums.CompensationTriggerType;
import com.hyrrapp.modules.referral.compensation.enums.TerminationCompensationStatus;
import com.hyrrapp.modules.referral.compensation.repository.ReferralRewardCompensationRecordRepository;
import com.hyrrapp.modules.referral.compensation.service.impl.ReferralRewardCompensationServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.ledger.dto.JournalDto;
import com.hyrrapp.modules.referral.ledger.enums.PostingStatus;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardRetentionPolicyEntity;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardRetentionPolicyRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.repository.ReferralEarlyTerminationRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralRewardCompensationServiceTest {

    @Mock
    private ReferralRewardCompensationRecordRepository compensationRecordRepository;

    @Mock
    private ReferralPendingPayableRepository payableRepository;

    @Mock
    private ReferralRewardEscrowAllocationRepository allocationRepository;

    @Mock
    private ReferralEarlyTerminationRepository earlyTerminationRepository;

    @Mock
    private ReferralRewardRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private CampaignReferralBudgetRepository campaignBudgetRepository;

    @Mock
    private CampaignBountyReservationRepository reservationRepository;

    @Mock
    private ReferralLedgerService ledgerService;

    @Mock
    private ReferralEscrowAuditLogRepository auditLogRepository;

    @Mock
    private ReferralFinancialLockCoordinator lockCoordinator;

    @Mock
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralRewardCompensationServiceImpl compensationService;

    private final Long companyId = 100L;
    private final Long campaignId = 200L;
    private final Long submissionId = 300L;
    private final Long payableId = 400L;
    private final Long allocationId = 500L;
    private final Long terminationId = 600L;
    private final Long beneficiaryUserId = 50L;
    private final Long journalId = 700L;

    private Authentication authentication;
    private User testUser;
    private ReferralPendingPayableEntity payable;
    private ReferralRewardEscrowAllocationEntity allocation;
    private ReferralEarlyTerminationEntity earlyTermination;
    private ReferralRewardRetentionPolicyEntity policy;
    private CampaignReferralBudgetEntity campaignBudget;
    private ReferralSubmissionEntity submission;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(compensationService, "conflictRegistry", conflictRegistry);

        testUser = User.builder()
                .id(999L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        authentication = new UsernamePasswordAuthenticationToken(
                testUser.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );

        payable = ReferralPendingPayableEntity.builder()
                .id(payableId)
                .payableReference("PAY-REF-400")
                .allocationId(allocationId)
                .companyId(companyId)
                .campaignId(campaignId)
                .beneficiaryUserId(beneficiaryUserId)
                .referralSubmissionId(submissionId)
                .rewardObligationReference("REW-OBL-300-88")
                .grossAmount(new BigDecimal("1000.00"))
                .taxWithheldAmount(new BigDecimal("100.00"))
                .netPayableAmount(new BigDecimal("900.00"))
                .currency("USD")
                .status(PendingPayableStatus.PENDING_MATURATION)
                .retentionDays(90)
                .ledgerJournalId(journalId)
                .ledgerJournalNumber("JRN-ORIG-100")
                .build();

        allocation = ReferralRewardEscrowAllocationEntity.builder()
                .id(allocationId)
                .allocationReference("ESC-ALLOC-500")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .beneficiaryUserId(beneficiaryUserId)
                .rewardObligationReference("REW-OBL-300-88")
                .grossAmount(new BigDecimal("1000.00"))
                .platformFeeAmount(new BigDecimal("50.00"))
                .withholdingTaxAmount(new BigDecimal("100.00"))
                .netPayableAmount(new BigDecimal("850.00"))
                .currency("USD")
                .status(EscrowAllocationStatus.ALLOCATED)
                .ledgerJournalId(journalId)
                .ledgerJournalNumber("JRN-ORIG-100")
                .build();

        earlyTermination = ReferralEarlyTerminationEntity.builder()
                .id(terminationId)
                .jobApplicationId(10L)
                .referralSubmissionId(submissionId)
                .joiningConfirmationId(20L)
                .companyId(companyId)
                .candidateUserId(beneficiaryUserId)
                .joiningDate(LocalDate.now().minusDays(40))
                .terminationDate(LocalDate.now())
                .daysEmployed(40)
                .requiredRetentionDays(90)
                .retentionPeriodMet(false)
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .build();

        policy = ReferralRewardRetentionPolicyEntity.builder()
                .id(1L)
                .policyCode("STANDARD_90_DAY")
                .policyName("Standard 90 Days")
                .companyId(companyId)
                .retentionDays(90)
                .versionNumber(1)
                .status(RetentionPolicyStatus.ACTIVE)
                .requiresJoiningConfirmation(true)
                .disqualifyOnEarlyTermination(true)
                .build();

        campaignBudget = CampaignReferralBudgetEntity.builder()
                .id(1L)
                .budgetCode("CAMP-BUDGET-200")
                .companyId(companyId)
                .campaignId(campaignId)
                .currency("USD")
                .allocatedBudget(new BigDecimal("10000.00"))
                .reservedAmount(BigDecimal.ZERO)
                .consumedAmount(new BigDecimal("1000.00"))
                .availableBudget(new BigDecimal("9000.00"))
                .build();

        submission = ReferralSubmissionEntity.builder()
                .id(submissionId)
                .companyId(companyId)
                .campaignId(campaignId)
                .referrerUserId(beneficiaryUserId)
                .lifecycleStatus(ReferralLifecycleState.ELIGIBLE)
                .build();
    }

    private void mockAuthSuccess() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("17.1: Valid verified early termination forfeits reward, posts compensating journal, and restores budget")
    void test17_1_ValidEarlyTermination() {
        mockAuthSuccess();

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(allocationRepository.findWithLockById(allocationId)).thenReturn(Optional.of(allocation));
        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));

        JournalDto compJournal = JournalDto.builder()
                .id(701L)
                .journalNumber("JRN-REV-101")
                .postingStatus(PostingStatus.POSTED)
                .build();
        when(ledgerService.compensateJournal(eq(companyId), eq(journalId), any(), any()))
                .thenReturn(compJournal);

        when(campaignBudgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId))
                .thenReturn(Optional.of(campaignBudget));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .reason("Candidate resigned after 40 days")
                .idempotencyKey("COMP-REQ-101")
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertNotNull(result);
        assertEquals(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED, result.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.PROCESSED, result.getStatus());
        assertEquals("JRN-REV-101", result.getCompensatingJournalNumber());
        assertTrue(result.getBudgetRestored());
        assertEquals(new BigDecimal("1000.00"), result.getRestoredBudgetAmount());

        assertEquals(PendingPayableStatus.FORFEITED, payable.getStatus());
        assertEquals(EscrowAllocationStatus.FORFEITED, allocation.getStatus());
        assertEquals(ReferralLifecycleState.DISQUALIFIED, submission.getLifecycleStatus());
        assertEquals(0, campaignBudget.getConsumedAmount().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("10000.00"), campaignBudget.getAvailableBudget());

        verify(payableRepository, times(1)).save(payable);
        verify(allocationRepository, times(1)).save(allocation);
        verify(campaignBudgetRepository, times(1)).save(campaignBudget);
        verify(auditLogRepository, times(1)).save(any(ReferralEscrowAuditLogEntity.class));
    }

    @Test
    @DisplayName("17.2: Unverified early termination event routes to HELD_FOR_MANUAL_REVIEW without reversing finances")
    void test17_2_UnverifiedEarlyTermination() {
        mockAuthSuccess();
        earlyTermination.setVerificationStatus(OutcomeVerificationStatus.REQUIRES_REVIEW);

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertEquals(CompensationImpactDecisionOutcome.HELD_FOR_MANUAL_REVIEW, result.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.REQUIRES_REVIEW, result.getStatus());
        assertFalse(result.getBudgetRestored());

        // Verify no financial reversal was executed
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
        verify(payableRepository, never()).save(payable);
    }

    @Test
    @DisplayName("17.5: Already paid out reward routes to RECOVERY_REQUIRED_POST_PAYOUT (no automatic wallet clawback)")
    void test17_5_PaidRewardRoutesToRecoveryRequired() {
        mockAuthSuccess();
        payable.setStatus(PendingPayableStatus.PAID);

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(allocationRepository.findWithLockById(allocationId)).thenReturn(Optional.of(allocation));
        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertEquals(CompensationImpactDecisionOutcome.RECOVERY_REQUIRED_POST_PAYOUT, result.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.REQUIRES_REVIEW, result.getStatus());
        assertFalse(result.getBudgetRestored());

        // Assert no automatic ledger reversal occurred
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
        assertEquals(PendingPayableStatus.PAID, payable.getStatus());
    }

    @Test
    @DisplayName("17.6: Candidate completed retention requirement before separation -> NO_ACTION")
    void test17_6_RetentionPeriodMet() {
        mockAuthSuccess();
        earlyTermination.setDaysEmployed(95); // 95 days > 90 days required
        earlyTermination.setRetentionPeriodMet(true);

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertEquals(CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED, result.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.NO_ACTION, result.getStatus());
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    @DisplayName("17.7: Policy explicitly does not disqualify for early termination -> NO_ACTION")
    void test17_7_PolicyDoesNotDisqualify() {
        mockAuthSuccess();
        policy.setDisqualifyOnEarlyTermination(false);

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertEquals(CompensationImpactDecisionOutcome.NO_FINANCIAL_ACTION_REQUIRED, result.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.NO_ACTION, result.getStatus());
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    @DisplayName("17.9: Duplicate compensation event returns existing record idempotently without duplicate journal")
    void test17_9_DuplicateEventReturnsExistingRecord() {
        mockAuthSuccess();
        String idempotencyKey = "IDEM-REPEAT-999";

        ReferralRewardCompensationRecordEntity existingRecord = ReferralRewardCompensationRecordEntity.builder()
                .compensationReference("COMP-REC-EXISTING")
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .beneficiaryUserId(beneficiaryUserId)
                .earlyTerminationId(terminationId)
                .payableId(payableId)
                .decisionOutcome(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED)
                .status(TerminationCompensationStatus.PROCESSED)
                .grossAmount(new BigDecimal("1000.00"))
                .netPayableAmount(new BigDecimal("900.00"))
                .taxWithheldAmount(new BigDecimal("100.00"))
                .platformCommissionAmount(BigDecimal.ZERO)
                .currency("USD")
                .budgetRestored(true)
                .restoredBudgetAmount(new BigDecimal("1000.00"))
                .idempotencyKey(idempotencyKey)
                .processedAt(LocalDateTime.now().minusHours(1))
                .build();

        when(compensationRecordRepository.findByIdempotencyKey(idempotencyKey))
                .thenReturn(Optional.of(existingRecord));

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .idempotencyKey(idempotencyKey)
                .build();

        CompensationDecisionResultDto result = compensationService.processEarlyTerminationCompensation(companyId, req, authentication);

        assertEquals("COMP-REC-EXISTING", result.getCompensationReference());
        verify(conflictRegistry, times(1)).recordIdempotencyReplay(eq("COMPENSATION"), eq(idempotencyKey));
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    @DisplayName("17.10: Tenant isolation rejects unauthorized cross-tenant compensation attempt")
    void test17_10_TenantIsolation_AccessDenied() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.empty());

        ProcessEarlyTerminationCompensationRequest req = ProcessEarlyTerminationCompensationRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        assertThrows(AccessDeniedException.class, () ->
                compensationService.processEarlyTerminationCompensation(companyId, req, authentication));
    }

    @Test
    @DisplayName("17.11: Dry-run financial impact evaluation produces accurate forecast without modifying state")
    void test17_11_DryRunEvaluation() {
        mockAuthSuccess();

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        EvaluateCompensationImpactRequest req = EvaluateCompensationImpactRequest.builder()
                .earlyTerminationId(terminationId)
                .build();

        CompensationDecisionResultDto forecast = compensationService.evaluateFinancialImpact(companyId, req, authentication);

        assertEquals("DRY-RUN-EVALUATION", forecast.getCompensationReference());
        assertEquals(CompensationImpactDecisionOutcome.COMPENSATING_JOURNAL_POSTED, forecast.getDecisionOutcome());
        assertEquals(TerminationCompensationStatus.PROCESSED, forecast.getStatus());
        assertTrue(forecast.getBudgetRestored());
        assertEquals(new BigDecimal("1000.00"), forecast.getRestoredBudgetAmount());

        // Zero database modifications
        verify(payableRepository, never()).save(any());
        verify(allocationRepository, never()).save(any());
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    @DisplayName("17.12: Batch processing evaluates and compensates all verified pending terminations")
    void test17_12_BatchProcessing() {
        testUser.setRole(Role.SYSTEM_ADMIN);
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(earlyTerminationRepository.findByVerificationStatus(eq(OutcomeVerificationStatus.VERIFIED), any()))
                .thenReturn(new PageImpl<>(List.of(earlyTermination), PageRequest.of(0, 50), 1));

        when(earlyTerminationRepository.findById(terminationId)).thenReturn(Optional.of(earlyTermination));
        when(payableRepository.findByReferralSubmissionId(submissionId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        when(allocationRepository.findWithLockById(allocationId)).thenReturn(Optional.of(allocation));
        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));

        JournalDto compJournal = JournalDto.builder().id(701L).journalNumber("JRN-REV-101").build();
        when(ledgerService.compensateJournal(eq(companyId), eq(journalId), any(), any()))
                .thenReturn(compJournal);

        when(campaignBudgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId))
                .thenReturn(Optional.of(campaignBudget));

        when(compensationRecordRepository.save(any(ReferralRewardCompensationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        BatchCompensationExecutionSummaryDto summary = compensationService.processBatchVerifiedEarlyTerminations(50, authentication);

        assertEquals(1, summary.getTotalDiscovered());
        assertEquals(1, summary.getTotalEvaluated());
        assertEquals(1, summary.getTotalCompensated());
        assertEquals(0, summary.getTotalFailed());
    }

    @Test
    void compensationRejectsMissingAuthenticationBeforeReadingFinancialData() {
        assertThrows(AccessDeniedException.class, () -> compensationService.searchCompensationRecords(
                companyId, null, PageRequest.of(0, 20), null));
        verifyNoInteractions(compensationRecordRepository);
    }

    @Test
    void compensationRejectsRecruiterMutationEvenWithActiveMembership() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, testUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder()
                        .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));

        assertThrows(AccessDeniedException.class, () -> compensationService.processEarlyTerminationCompensation(
                companyId, ProcessEarlyTerminationCompensationRequest.builder().earlyTerminationId(terminationId).build(), authentication));
        verifyNoInteractions(compensationRecordRepository);
    }

    @Test
    void compensationRejectsInactiveCompanyAdmin() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(companyId, testUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder()
                        .role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.SUSPENDED).build()));

        assertThrows(AccessDeniedException.class, () -> compensationService.searchCompensationRecords(
                companyId, null, PageRequest.of(0, 20), authentication));
        verifyNoInteractions(compensationRecordRepository);
    }

    @Test
    void compensationRejectsCrossCompanyIdempotencyReplay() {
        mockAuthSuccess();
        when(compensationRecordRepository.findByIdempotencyKey("replay"))
                .thenReturn(Optional.of(ReferralRewardCompensationRecordEntity.builder()
                        .companyId(200L).earlyTerminationId(terminationId).build()));

        assertThrows(AccessDeniedException.class, () -> compensationService.processEarlyTerminationCompensation(
                companyId, ProcessEarlyTerminationCompensationRequest.builder()
                        .earlyTerminationId(terminationId).idempotencyKey("replay").build(), authentication));
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    void compensationRejectsSameCompanyKeyReusedForAnotherTermination() {
        mockAuthSuccess();
        when(compensationRecordRepository.findByIdempotencyKey("replay"))
                .thenReturn(Optional.of(ReferralRewardCompensationRecordEntity.builder()
                        .companyId(companyId).earlyTerminationId(terminationId + 1).build()));

        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> compensationService.processEarlyTerminationCompensation(
                        companyId, ProcessEarlyTerminationCompensationRequest.builder()
                                .earlyTerminationId(terminationId).idempotencyKey("replay").build(), authentication));
        verify(ledgerService, never()).compensateJournal(any(), any(), any(), any());
    }

    @Test
    void compensationBatchRejectsCompanyAdminBeforeListingWork() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        assertThrows(AccessDeniedException.class,
                () -> compensationService.processBatchVerifiedEarlyTerminations(50, authentication));
        verifyNoInteractions(earlyTerminationRepository);
    }
}
