package com.hyrrapp.modules.referral.maturation;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.hiring.entity.ReferralJoiningConfirmationEntity;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralJoiningConfirmationRepository;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.maturation.dto.*;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardMaturationRecordEntity;
import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardRetentionPolicyEntity;
import com.hyrrapp.modules.referral.maturation.enums.DeadlineConvention;
import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardMaturationRecordRepository;
import com.hyrrapp.modules.referral.maturation.repository.ReferralRewardRetentionPolicyRepository;
import com.hyrrapp.modules.referral.maturation.service.impl.ReferralRewardMaturationServiceImpl;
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
class ReferralRewardMaturationServiceTest {

    @Mock
    private ReferralPendingPayableRepository payableRepository;

    @Mock
    private ReferralRewardEscrowAllocationRepository allocationRepository;

    @Mock
    private ReferralRewardMaturationRecordRepository maturationRecordRepository;

    @Mock
    private ReferralRewardRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private ReferralJoiningConfirmationRepository joiningConfirmationRepository;

    @Mock
    private ReferralEarlyTerminationRepository earlyTerminationRepository;

    @Mock
    private ReferralEscrowAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @InjectMocks
    private ReferralRewardMaturationServiceImpl maturationService;

    private final Long companyId = 100L;
    private final Long campaignId = 200L;
    private final Long submissionId = 300L;
    private final Long payableId = 400L;
    private final Long allocationId = 500L;
    private final Long beneficiaryUserId = 50L;

    private Authentication authentication;
    private User testUser;
    private ReferralPendingPayableEntity payable;
    private ReferralRewardEscrowAllocationEntity allocation;
    private ReferralSubmissionEntity submission;
    private ReferralRewardRetentionPolicyEntity policy;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(maturationService, "conflictRegistry", conflictRegistry);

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
                .netPayableAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(PendingPayableStatus.PENDING_MATURATION)
                .retentionDays(90)
                .maturationDueDate(LocalDateTime.now().minusDays(5)) // overdue
                .createdAt(LocalDateTime.now().minusDays(100))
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
                .netPayableAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(EscrowAllocationStatus.ALLOCATED)
                .build();

        submission = ReferralSubmissionEntity.builder()
                .id(submissionId)
                .companyId(companyId)
                .campaignId(campaignId)
                .referrerUserId(beneficiaryUserId)
                .lifecycleStatus(ReferralLifecycleState.ELIGIBLE)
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
                .deadlineConvention(DeadlineConvention.END_OF_DAY)
                .timeZone("UTC")
                .build();
    }

    private void mockAuthSuccess() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        CompanyMember member = CompanyMember.builder()
                .id(1L)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("16.3: Successful maturation of overdue reward with confirmed joining")
    void test16_3_SuccessfulMaturation() {
        mockAuthSuccess();

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        // Confirmed joining date 100 days ago (satisfied 90-day retention)
        ReferralJoiningConfirmationEntity joining = ReferralJoiningConfirmationEntity.builder()
                .id(10L)
                .referralSubmissionId(submissionId)
                .actualJoiningDate(LocalDate.now().minusDays(100))
                .status(JoiningConfirmationStatus.CONFIRMED)
                .isSuperseded(false)
                .build();
        when(joiningConfirmationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(List.of(joining));
        when(earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(Collections.emptyList());

        when(maturationRecordRepository.save(any())).thenAnswer(inv -> {
            ReferralRewardMaturationRecordEntity rec = inv.getArgument(0);
            rec.setId(777L);
            return rec;
        });

        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication);

        assertTrue(result.isMatured());
        assertEquals(MaturationRecordStatus.MATURED, result.getStatus());
        assertEquals(PendingPayableStatus.READY_FOR_PAYOUT, payable.getStatus());
        assertEquals(EscrowAllocationStatus.MATURED, allocation.getStatus());
        verify(payableRepository, times(1)).save(payable);
        verify(allocationRepository, times(1)).save(allocation);
        verify(auditLogRepository, times(1)).save(any(ReferralEscrowAuditLogEntity.class));
    }

    @Test
    @DisplayName("16.4: Premature maturation is rejected when retention period is still active")
    void test16_4_PrematureMaturationRejected() {
        mockAuthSuccess();

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        // Joined only 30 days ago; required is 90 days
        ReferralJoiningConfirmationEntity joining = ReferralJoiningConfirmationEntity.builder()
                .id(10L)
                .referralSubmissionId(submissionId)
                .actualJoiningDate(LocalDate.now().minusDays(30))
                .status(JoiningConfirmationStatus.CONFIRMED)
                .isSuperseded(false)
                .build();
        when(joiningConfirmationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(List.of(joining));
        when(earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(Collections.emptyList());

        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication);

        assertFalse(result.isMatured());
        assertEquals(MaturationRecordStatus.HELD_FOR_REVIEW, result.getStatus());
        assertTrue(result.getFailureReason().contains("Retention period still active"));
        assertEquals(PendingPayableStatus.PENDING_MATURATION, payable.getStatus());
        verify(maturationRecordRepository, never()).save(any());
    }

    @Test
    @DisplayName("16.2: Missing joining confirmation holds reward for review")
    void test16_2_MissingJoiningConfirmationHoldsForReview() {
        mockAuthSuccess();

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        // No confirmed joining records
        when(joiningConfirmationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(Collections.emptyList());
        when(earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(Collections.emptyList());

        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication);

        assertFalse(result.isMatured());
        assertEquals(MaturationRecordStatus.HELD_FOR_REVIEW, result.getStatus());
        assertTrue(result.getFailureReason().contains("joining confirmation not found"));
    }

    @Test
    @DisplayName("16.9: Verified early termination disqualifies and forfeits reward")
    void test16_9_DisqualifyingEarlyTerminationForfeitsReward() {
        mockAuthSuccess();

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        // Early termination confirmed before retention met
        ReferralEarlyTerminationEntity term = ReferralEarlyTerminationEntity.builder()
                .id(99L)
                .verificationStatus(OutcomeVerificationStatus.VERIFIED)
                .retentionPeriodMet(false)
                .terminationReasonCategory("EARLY_RESIGNATION")
                .build();
        when(earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(List.of(term));

        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication);

        assertFalse(result.isMatured());
        assertEquals(MaturationRecordStatus.DISQUALIFIED, result.getStatus());
        assertEquals(PendingPayableStatus.FORFEITED, payable.getStatus());
        assertEquals(EscrowAllocationStatus.FORFEITED, allocation.getStatus());
        assertTrue(result.getFailureReason().contains("early termination confirmed"));
    }

    @Test
    @DisplayName("16.5: Duplicate execution on already matured reward is safely handled")
    void test16_5_DuplicateExecutionOnMaturedReward() {
        mockAuthSuccess();

        payable.setStatus(PendingPayableStatus.READY_FOR_PAYOUT);

        ReferralRewardMaturationRecordEntity existingRecord = ReferralRewardMaturationRecordEntity.builder()
                .id(888L)
                .maturationReference("MAT-REC-EXISTING")
                .payableId(payableId)
                .allocationId(allocationId)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submissionId)
                .beneficiaryUserId(beneficiaryUserId)
                .retentionStartDate(LocalDate.now().minusDays(100))
                .retentionDays(90)
                .maturationDeadline(LocalDateTime.now().minusDays(10))
                .maturedAmount(new BigDecimal("1000.00"))
                .currency("USD")
                .status(MaturationRecordStatus.MATURED)
                .build();

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(maturationRecordRepository.findByPayableId(payableId)).thenReturn(Optional.of(existingRecord));

        RewardMaturationEvaluationResultDto result = maturationService.evaluatePayableMaturation(
                companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication);

        assertTrue(result.isMatured());
        assertEquals("MAT-REC-EXISTING", result.getMaturationReference());
        verify(payableRepository, never()).save(payable);
        verify(conflictRegistry, times(1)).recordIdempotencyReplay(anyString(), anyString());
    }

    @Test
    @DisplayName("16.6: Scheduled maturation processor processes overdue payables in batch")
    void test16_6_ScheduledBatchProcessing() {
        when(payableRepository.findByStatusAndMaturationDueDateLessThanEqual(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(payable), PageRequest.of(0, 50), 1));

        when(payableRepository.findWithLockById(payableId)).thenReturn(Optional.of(payable));
        when(allocationRepository.findById(allocationId)).thenReturn(Optional.of(allocation));
        when(submissionRepository.findById(submissionId)).thenReturn(Optional.of(submission));
        when(retentionPolicyRepository.findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(any(), any(), any()))
                .thenReturn(Optional.of(policy));

        ReferralJoiningConfirmationEntity joining = ReferralJoiningConfirmationEntity.builder()
                .id(10L)
                .referralSubmissionId(submissionId)
                .actualJoiningDate(LocalDate.now().minusDays(120))
                .status(JoiningConfirmationStatus.CONFIRMED)
                .isSuperseded(false)
                .build();
        when(joiningConfirmationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(List.of(joining));
        when(earlyTerminationRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submissionId))
                .thenReturn(Collections.emptyList());
        when(maturationRecordRepository.save(any(ReferralRewardMaturationRecordEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        BatchMaturationExecutionSummaryDto summary = maturationService.executeScheduledMaturationRun(50);

        assertEquals(1, summary.getTotalDiscovered());
        assertEquals(1, summary.getTotalEvaluated());
        assertEquals(1, summary.getTotalMatured());
        assertEquals(0, summary.getTotalFailed());
    }

    @Test
    @DisplayName("16.10: Tenant isolation rejects cross-tenant maturation attempts")
    void test16_10_TenantIsolation_AccessDenied() {
        when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(companyId), eq(testUser.getId())))
                .thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class, () ->
                maturationService.evaluatePayableMaturation(
                        companyId, payableId, EvaluatePayableMaturationRequest.builder().build(), authentication));
    }
}

