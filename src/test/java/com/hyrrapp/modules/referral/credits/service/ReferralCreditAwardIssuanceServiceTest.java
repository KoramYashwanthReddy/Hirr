package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditRewardPolicyEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditDomainAuditLogRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditRewardPolicyRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.credits.service.impl.ReferralCreditAwardIssuanceServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralCreditAwardIssuanceServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private HirrCreditRewardPolicyRepository rewardPolicyRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditWalletService walletService;

    @Mock
    private HirrCreditLedgerService ledgerService;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private ReferralCreditAwardIssuanceServiceImpl awardIssuanceService;

    private ReferralSubmissionEntity testSubmission;
    private ReferralCampaignEntity testCampaign;
    private HirrCreditRewardPolicyEntity testPolicy;
    private HirrCreditAccountPositionEntity testWalletPosition;
    private HirrCreditWalletSummaryDto testWalletSummary;
    private Authentication adminAuth;
    private Authentication companyAdminAuth;
    private Authentication referrerUserAuth;
    private Authentication otherUserAuth;

    @BeforeEach
    void setUp() {
        testSubmission = ReferralSubmissionEntity.builder()
                .id(100L)
                .companyId(10L)
                .campaignId(50L)
                .referrerUserId(77L)
                .candidateUserId(88L)
                .candidateEmail("candidate@test.com")
                .jobId(200L)
                .lifecycleStatus(ReferralLifecycleState.COMPLETED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .build();

        testCampaign = ReferralCampaignEntity.builder()
                .id(50L)
                .companyId(10L)
                .campaignCode("CAMP-ENG-2026")
                .name("Engineering Referral Campaign")
                .status(ReferralCampaignStatus.ACTIVE)
                .bountyAmount(new BigDecimal("500.00"))
                .build();

        testPolicy = HirrCreditRewardPolicyEntity.builder()
                .id(1L)
                .policyReference("POL-ENG-HIRE-V1")
                .companyId(10L)
                .campaignId(50L)
                .policyCode("ENG_HIRE_REWARD")
                .policyName("Engineering Hire Reward Policy")
                .policyVersion(1)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .rewardStructureType(CreditRewardStructureType.FIXED_CREDITS)
                .hiringCreditQuantity(new BigDecimal("500.00"))
                .interviewMicroCreditQuantity(new BigDecimal("100.00"))
                .baseCreditQuantity(new BigDecimal("50.00"))
                .targetMilestone(RewardMilestone.CANDIDATE_HIRED)
                .retentionDays(90)
                .expirationDays(365)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now().minusDays(10))
                .build();

        testWalletPosition = HirrCreditAccountPositionEntity.builder()
                .id(1000L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(BigDecimal.ZERO)
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .redeemedCredits(BigDecimal.ZERO)
                .build();

        testWalletSummary = HirrCreditWalletSummaryDto.builder()
                .walletId(1000L)
                .walletReference("HCA-USR-77-ACTIVE")
                .ownerType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .availableCredits(BigDecimal.ZERO)
                .pendingCredits(BigDecimal.ZERO)
                .build();

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal companyAdminPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("hr@company10.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        UserPrincipal referrerPrincipal = UserPrincipal.builder()
                .id(77L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        referrerUserAuth = new UsernamePasswordAuthenticationToken(referrerPrincipal, null, referrerPrincipal.getAuthorities());

        UserPrincipal otherPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("stranger@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        otherUserAuth = new UsernamePasswordAuthenticationToken(otherPrincipal, null, otherPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Evaluate eligibility returns ELIGIBLE for qualifying candidate hired submission")
    void shouldEvaluateEligibleForValidSubmission() {
        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(testCampaign));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.empty());
        when(rewardPolicyRepository.findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(10L, 50L, CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of(testPolicy));

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, adminAuth);

        assertThat(result.isEligible()).isTrue();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ELIGIBLE);
        assertThat(result.getCreditQuantity()).isEqualByComparingTo("500.00");
        assertThat(result.getRetentionDays()).isEqualTo(90);
        assertThat(result.getRecommendedLifecycleState()).isEqualTo(CreditRewardLifecycleState.PENDING);
        assertThat(result.getRuleViolations()).isEmpty();
    }

    @Test
    @DisplayName("Evaluate eligibility rejects self-referrals")
    void shouldRejectSelfReferral() {
        testSubmission.setCandidateUserId(77L); // candidate == referrer!
        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(testCampaign));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.empty());

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, adminAuth);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.REJECTED);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("ERR_SELF_REFERRAL_DISALLOWED"));
    }

    @Test
    @DisplayName("Evaluate eligibility returns PENDING_QUALIFICATION if candidate not yet reached milestone")
    void shouldReturnPendingQualificationWhenMilestoneNotReached() {
        testSubmission.setLifecycleStatus(ReferralLifecycleState.SUBMITTED); // not yet hired!
        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(testCampaign));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.empty());

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, adminAuth);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.PENDING_QUALIFICATION);
        assertThat(result.getRuleViolations()).anyMatch(v -> v.contains("ERR_QUALIFYING_MILESTONE_NOT_REACHED"));
    }

    @Test
    @DisplayName("Evaluate eligibility returns ALREADY_ISSUED when duplicate award exists")
    void shouldReturnAlreadyIssuedWhenAwardExists() {
        ReferralCreditAwardRecordEntity existingAward = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .creditAwardReference("RCA-EXISTING-001")
                .ledgerTransactionReference("CTX-LEDGER-001")
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .creditQuantity(new BigDecimal("500.00"))
                .build();

        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.of(existingAward));

        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralAwardEligibilityResultDto result = awardIssuanceService.evaluateEligibility(req, adminAuth);

        assertThat(result.isEligible()).isFalse();
        assertThat(result.getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ALREADY_ISSUED);
        assertThat(result.getExistingCreditAwardReference()).isEqualTo("RCA-EXISTING-001");
        assertThat(result.getExistingLedgerTransactionReference()).isEqualTo("CTX-LEDGER-001");
    }

    @Test
    @DisplayName("issueCreditAward atomically provisions wallet, saves award, and calls Module 61 ledger service")
    void shouldSuccessfullyIssueCreditAwardWithLedgerTransaction() {
        when(creditAwardRepository.findByIdempotencyKey("IDEM-AWARD-ISSUE-1")).thenReturn(Optional.empty());
        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.empty());
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(testCampaign));
        when(rewardPolicyRepository.findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(10L, 50L, CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of(testPolicy));

        when(walletService.provisionIndividualWallet(eq(77L), any(), any())).thenReturn(testWalletSummary);

        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> {
            ReferralCreditAwardRecordEntity entity = inv.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(555L);
            }
            return entity;
        });

        HirrCreditLedgerTransactionDto ledgerTxDto = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-AWARD-LEDGER-999")
                .creditQuantity(new BigDecimal("500.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), eq(adminAuth)))
                .thenReturn(ledgerTxDto);

        IssueCreditAwardWorkflowRequest request = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-AWARD-ISSUE-1")
                .build();

        ReferralCreditAwardDetailDto result = awardIssuanceService.issueCreditAward(request, adminAuth);

        assertThat(result).isNotNull();
        assertThat(result.getIssuanceStatus()).isEqualTo(CreditAwardIssuanceStatus.ISSUED);
        assertThat(result.getLedgerTransactionReference()).isEqualTo("CTX-AWARD-LEDGER-999");
        assertThat(result.getCreditQuantity()).isEqualByComparingTo("500.00");
        assertThat(result.getRecipientWalletReference()).isEqualTo("HCA-USR-77-ACTIVE");
        verify(ledgerService).recordTransaction(any(RecordLedgerTransactionRequest.class), eq(adminAuth));
        verify(auditLogRepository).save(any(HirrCreditDomainAuditLogEntity.class));
    }

    @Test
    @DisplayName("issueCreditAward returns existing award on duplicate idempotencyKey")
    void shouldReturnExistingAwardOnDuplicateIdempotencyKey() {
        ReferralCreditAwardRecordEntity existingAward = ReferralCreditAwardRecordEntity.builder()
                .id(222L)
                .creditAwardReference("RCA-REPEAT-001")
                .ledgerTransactionReference("CTX-PREV-001")
                .accountPositionId(1000L)
                .creditQuantity(new BigDecimal("500.00"))
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .build();

        when(creditAwardRepository.findByIdempotencyKey("IDEM-REPEAT-1")).thenReturn(Optional.of(existingAward));
        when(accountPositionRepository.findById(1000L)).thenReturn(Optional.of(testWalletPosition));

        IssueCreditAwardWorkflowRequest request = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-REPEAT-1")
                .build();

        ReferralCreditAwardDetailDto result = awardIssuanceService.issueCreditAward(request, adminAuth);

        assertThat(result.getCreditAwardReference()).isEqualTo("RCA-REPEAT-001");
        assertThat(result.isIdempotentReplay()).isTrue();
        verifyNoInteractions(ledgerService);
    }

    @Test
    @DisplayName("High-value award requiring approval creates award in PENDING_APPROVAL status without ledger mutation")
    void shouldCreatePendingApprovalAwardForHighValue() {
        testPolicy.setHiringCreditQuantity(new BigDecimal("1500.00")); // high-value >= 1000
        when(creditAwardRepository.findByIdempotencyKey("IDEM-HIGH-VAL-1")).thenReturn(Optional.empty());
        when(referralSubmissionRepository.findById(100L)).thenReturn(Optional.of(testSubmission));
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(100L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD"))
                .thenReturn(Optional.empty());
        when(referralCampaignRepository.findById(50L)).thenReturn(Optional.of(testCampaign));
        when(rewardPolicyRepository.findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(10L, 50L, CreditPolicyStatus.ACTIVE))
                .thenReturn(List.of(testPolicy));
        when(walletService.provisionIndividualWallet(eq(77L), any(), any())).thenReturn(testWalletSummary);
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        IssueCreditAwardWorkflowRequest request = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-HIGH-VAL-1")
                .build();

        ReferralCreditAwardDetailDto result = awardIssuanceService.issueCreditAward(request, adminAuth);

        assertThat(result.getIssuanceStatus()).isEqualTo(CreditAwardIssuanceStatus.PENDING_APPROVAL);
        assertThat(result.getApprovalStatus()).isEqualTo(CreditRewardApprovalStatus.PENDING_APPROVAL);
        assertThat(result.getLedgerTransactionReference()).isNull();
        verifyNoInteractions(ledgerService);
    }

    @Test
    @DisplayName("approveCreditAward transitions PENDING_APPROVAL award to ISSUED and posts ledger transaction")
    void shouldApproveCreditAwardSuccessfully() {
        ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(777L)
                .creditAwardReference("RCA-PENDING-001")
                .companyId(10L)
                .accountPositionId(1000L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .referrerUserId(77L)
                .referralSubmissionId(100L)
                .creditQuantity(new BigDecimal("1500.00"))
                .retentionDays(90)
                .approvalStatus(CreditRewardApprovalStatus.PENDING_APPROVAL)
                .issuanceStatus(CreditAwardIssuanceStatus.PENDING_APPROVAL)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001")).thenReturn(Optional.of(pendingAward));
        when(accountPositionRepository.findById(1000L)).thenReturn(Optional.of(testWalletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTxDto = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-APPROVED-LEDGER-001")
                .creditQuantity(new BigDecimal("1500.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), eq(adminAuth))).thenReturn(ledgerTxDto);

        ApproveCreditAwardRequest req = ApproveCreditAwardRequest.builder()
                .creditAwardReference("RCA-PENDING-001")
                .approvalNotes("Verified executive engineering hire")
                .idempotencyKey("IDEM-APPROVE-1")
                .build();

        ReferralCreditAwardDetailDto result = awardIssuanceService.approveCreditAward("RCA-PENDING-001", req, adminAuth);

        assertThat(result.getApprovalStatus()).isEqualTo(CreditRewardApprovalStatus.APPROVED);
        assertThat(result.getIssuanceStatus()).isEqualTo(CreditAwardIssuanceStatus.ISSUED);
        assertThat(result.getLedgerTransactionReference()).isEqualTo("CTX-APPROVED-LEDGER-001");
        verify(ledgerService).recordTransaction(any(RecordLedgerTransactionRequest.class), eq(adminAuth));
    }

    @Test
    @DisplayName("rejectCreditAward transitions pending award to REJECTED and CANCELLED")
    void shouldRejectCreditAwardSuccessfully() {
        ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(777L)
                .creditAwardReference("RCA-PENDING-002")
                .companyId(10L)
                .accountPositionId(1000L)
                .approvalStatus(CreditRewardApprovalStatus.PENDING_APPROVAL)
                .issuanceStatus(CreditAwardIssuanceStatus.PENDING_APPROVAL)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-002")).thenReturn(Optional.of(pendingAward));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(accountPositionRepository.findById(1000L)).thenReturn(Optional.of(testWalletPosition));

        RejectCreditAwardRequest req = RejectCreditAwardRequest.builder()
                .creditAwardReference("RCA-PENDING-002")
                .rejectionReason("Candidate withdrew prior to joining confirmation")
                .idempotencyKey("IDEM-REJECT-1")
                .build();

        ReferralCreditAwardDetailDto result = awardIssuanceService.rejectCreditAward("RCA-PENDING-002", req, adminAuth);

        assertThat(result.getApprovalStatus()).isEqualTo(CreditRewardApprovalStatus.REJECTED);
        assertThat(result.getIssuanceStatus()).isEqualTo(CreditAwardIssuanceStatus.REJECTED);
        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.CANCELLED);
        assertThat(result.getRejectionReason()).contains("Candidate withdrew");
        verifyNoInteractions(ledgerService);
    }

    @Test
    @DisplayName("rejectCreditAward fails if award is already ISSUED to ledger")
    void shouldFailRejectionOnAlreadyIssuedAward() {
        ReferralCreditAwardRecordEntity issuedAward = ReferralCreditAwardRecordEntity.builder()
                .id(777L)
                .creditAwardReference("RCA-ISSUED-001")
                .companyId(10L)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-ISSUED-001")).thenReturn(Optional.of(issuedAward));

        RejectCreditAwardRequest req = RejectCreditAwardRequest.builder()
                .creditAwardReference("RCA-ISSUED-001")
                .rejectionReason("Try to reject issued award")
                .idempotencyKey("IDEM-REJECT-FAIL")
                .build();

        assertThatThrownBy(() -> awardIssuanceService.rejectCreditAward("RCA-ISSUED-001", req, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Cannot reject an award that has already been issued to the ledger");
    }

    @Test
    @DisplayName("Cross-tenant user cannot view or approve another company's award")
    void shouldEnforceTenantIsolationOnAwardAccess() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(777L)
                .creditAwardReference("RCA-SECRET-001")
                .companyId(10L)
                .referrerUserId(77L)
                .build();

        when(creditAwardRepository.findByCreditAwardReference("RCA-SECRET-001")).thenReturn(Optional.of(award));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> awardIssuanceService.getCreditAward("RCA-SECRET-001", otherUserAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Access denied");
    }

    @Test
    @DisplayName("listCreditAwards returns paginated awards matching filter")
    void shouldListCreditAwardsWithPagination() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .creditAwardReference("RCA-FILTER-001")
                .companyId(10L)
                .referrerUserId(77L)
                .accountPositionId(1000L)
                .creditQuantity(new BigDecimal("500.00"))
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .build();

        Page<ReferralCreditAwardRecordEntity> pagedResult = new PageImpl<>(List.of(award));
        when(creditAwardRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagedResult);
        when(accountPositionRepository.findById(1000L)).thenReturn(Optional.of(testWalletPosition));

        CreditAwardFilterRequest filter = CreditAwardFilterRequest.builder()
                .companyId(10L)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .build();

        Page<ReferralCreditAwardDetailDto> result = awardIssuanceService.listCreditAwards(filter, PageRequest.of(0, 10), adminAuth);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCreditAwardReference()).isEqualTo("RCA-FILTER-001");
    }
}

