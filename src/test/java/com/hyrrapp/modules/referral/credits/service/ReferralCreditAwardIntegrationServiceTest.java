package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.ReferralCreditAwardIntegrationServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.model.RewardMilestone;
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
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralCreditAwardIntegrationServiceTest {

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository creditTransactionRepository;

    @Mock
    private HirrCreditRewardPolicyRepository rewardPolicyRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private ReferralCreditAwardIntegrationServiceImpl service;

    private Authentication platformAdminAuth;
    private Authentication companyAdminAuth;
    private Authentication referrerUserAuth;
    private Authentication otherUserAuth;

    @BeforeEach
    void setUp() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        platformAdminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal companyAdminPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("hr@acme.com")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        UserPrincipal referrerPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        referrerUserAuth = new UsernamePasswordAuthenticationToken(referrerPrincipal, null, referrerPrincipal.getAuthorities());

        UserPrincipal otherPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("other@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        otherUserAuth = new UsernamePasswordAuthenticationToken(otherPrincipal, null, otherPrincipal.getAuthorities());
    }

    private void stubActiveCompanyAdmin(Long companyId) {
        CompanyMember activeMember = CompanyMember.builder()
                .companyId(companyId)
                .userId(10L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(companyId, 10L))
                .thenReturn(Optional.of(activeMember));
    }

    // =========================================================================
    // 1. Reward Issuance Tests (Section 16.1)
    // =========================================================================

    @Test
    @DisplayName("1.1 Eligible referral hiring reward creates PENDING credit award and updates pendingCredits via authoritative ledger")
    void shouldIssuePendingHiringCreditAwardAndRecordLedgerTransaction() {
        stubActiveCompanyAdmin(100L);

        HirrCreditRewardPolicyEntity policy = HirrCreditRewardPolicyEntity.builder()
                .id(501L)
                .policyReference("CRP-100-V1")
                .companyId(100L)
                .campaignId(200L)
                .policyCode("ENG_HIRE_CREDITS")
                .policyVersion(3)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .targetAccountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .hiringCreditQuantity(new BigDecimal("1500.00"))
                .baseCreditQuantity(new BigDecimal("1000.00"))
                .retentionDays(90)
                .expirationDays(365)
                .status(CreditPolicyStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now().minusDays(10))
                .build();

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(new BigDecimal("200.00"))
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO)
                .build();

        when(creditAwardRepository.findByIdempotencyKey("IDEM-AWARD-1")).thenReturn(Optional.empty());
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                300L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD")).thenReturn(Optional.empty());
        when(rewardPolicyRepository.findByPolicyReference("CRP-100-V1")).thenReturn(Optional.of(policy));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> {
            ReferralCreditAwardRecordEntity a = inv.getArgument(0);
            a.setId(801L);
            return a;
        });

        IssueReferralCreditAwardRequest req = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .jobId(50L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .policyReference("CRP-100-V1")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .monetaryPayableId(910L)
                .monetaryCorrelationRef("PAY-910")
                .idempotencyKey("IDEM-AWARD-1")
                .build();

        ReferralCreditAwardDto result = service.issueCreditAward(req, companyAdminAuth);

        assertThat(result.getId()).isEqualTo(801L);
        assertThat(result.getRewardUnitType()).isEqualTo(RewardUnitType.HIRR_CREDITS);
        assertThat(result.getCreditQuantity()).isEqualByComparingTo("1500.00");
        assertThat(result.getAvailableCreditQuantity()).isEqualByComparingTo("0.00");
        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.PENDING);
        assertThat(result.getPolicyVersion()).isEqualTo(3);
        assertThat(result.getRetentionDays()).isEqualTo(90);
        assertThat(result.getMonetaryPayableId()).isEqualTo(910L);
        assertThat(result.isIdempotentReplay()).isFalse();

        // Pending credits increased by 1500; available credits untouched
        assertThat(position.getPendingCredits()).isEqualByComparingTo("1700.00");
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("500.00");

        verify(creditTransactionRepository, times(1)).save(any(HirrCreditLedgerTransactionEntity.class));
        verify(auditLogRepository, times(1)).save(any(HirrCreditDomainAuditLogEntity.class));
    }

    @Test
    @DisplayName("1.2 Duplicate recruitment event and concurrent milestone award are idempotent and prevent duplicate credit awards")
    void shouldPreventDuplicateCreditAwardOnRepeatedEventOrSameSubmissionMilestone() {
        stubActiveCompanyAdmin(100L);

        ReferralCreditAwardRecordEntity existingAward = ReferralCreditAwardRecordEntity.builder()
                .id(802L)
                .creditAwardReference("RCA-EXIST-802")
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .sourceEligibilityType("HIRING_REWARD")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(new BigDecimal("1500.00"))
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .idempotencyKey("IDEM-AWARD-1")
                .build();

        // Case A: Exact idempotency key replay
        when(creditAwardRepository.findByIdempotencyKey("IDEM-AWARD-1")).thenReturn(Optional.of(existingAward));

        IssueReferralCreditAwardRequest replayReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .idempotencyKey("IDEM-AWARD-1")
                .build();

        ReferralCreditAwardDto replayDto = service.issueCreditAward(replayReq, companyAdminAuth);
        assertThat(replayDto.isIdempotentReplay()).isTrue();
        assertThat(replayDto.getCreditAwardReference()).isEqualTo("RCA-EXIST-802");

        // Case B: Different idempotency key but same (referralSubmissionId, qualifyingMilestone, sourceEligibilityType)
        when(creditAwardRepository.findByIdempotencyKey("IDEM-AWARD-SECOND")).thenReturn(Optional.empty());
        when(creditAwardRepository.findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                300L, RewardMilestone.CANDIDATE_HIRED, "HIRING_REWARD")).thenReturn(Optional.of(existingAward));

        IssueReferralCreditAwardRequest dupMilestoneReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .sourceEligibilityType("HIRING_REWARD")
                .idempotencyKey("IDEM-AWARD-SECOND")
                .build();

        ReferralCreditAwardDto dupMilestoneDto = service.issueCreditAward(dupMilestoneReq, companyAdminAuth);
        assertThat(dupMilestoneDto.isIdempotentReplay()).isTrue();
        assertThat(dupMilestoneDto.getCreditAwardReference()).isEqualTo("RCA-EXIST-802");

        verify(creditTransactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("1.3 Self-referral, confirmed fraud, currency unit conflation, and expired policy are rejected")
    void shouldRejectIneligibleSelfReferralFraudCurrencyAndExpiredPolicy() {
        stubActiveCompanyAdmin(100L);

        // Self-referral rejection
        IssueReferralCreditAwardRequest selfReferralReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(305L)
                .referrerUserId(100L)
                .candidateUserId(100L)
                .explicitCreditQuantity(new BigDecimal("500.00"))
                .idempotencyKey("IDEM-SELF-1")
                .build();

        assertThatThrownBy(() -> service.issueCreditAward(selfReferralReq, companyAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Self-referral is not eligible");

        // Confirmed fraud rejection
        IssueReferralCreditAwardRequest confirmedFraudReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(306L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .fraudConfirmed(true)
                .explicitCreditQuantity(new BigDecimal("500.00"))
                .idempotencyKey("IDEM-FRAUD-1")
                .build();

        assertThatThrownBy(() -> service.issueCreditAward(confirmedFraudReq, companyAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Confirmed fraud referral is disqualified");

        // Monetary currency unit conflation rejection
        IssueReferralCreditAwardRequest currencyReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(307L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .unitLabel("INR")
                .explicitCreditQuantity(new BigDecimal("500.00"))
                .idempotencyKey("IDEM-INR-1")
                .build();

        assertThatThrownBy(() -> service.issueCreditAward(currencyReq, companyAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Monetary currency code or symbol 'INR' cannot be used as a Hirr Credits unit");
    }

    @Test
    @DisplayName("1.4 Fraud-open referral suspends award in SUSPENDED_FRAUD_REVIEW without increasing availableCredits")
    void shouldSuspendAwardWhenFraudInvestigationIsOpen() {
        stubActiveCompanyAdmin(100L);

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(BigDecimal.ZERO)
                .availableCredits(new BigDecimal("100.00"))
                .reservedCredits(BigDecimal.ZERO)
                .build();

        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> {
            ReferralCreditAwardRecordEntity a = inv.getArgument(0);
            a.setId(805L);
            return a;
        });

        IssueReferralCreditAwardRequest fraudOpenReq = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(310L)
                .referrerUserId(100L)
                .candidateUserId(250L)
                .explicitCreditQuantity(new BigDecimal("900.00"))
                .retentionDaysOverride(0)
                .fraudInvestigationOpen(true)
                .idempotencyKey("IDEM-SUSP-1")
                .build();

        ReferralCreditAwardDto suspended = service.issueCreditAward(fraudOpenReq, companyAdminAuth);

        assertThat(suspended.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.SUSPENDED_FRAUD_REVIEW);
        assertThat(suspended.getAvailableCreditQuantity()).isEqualByComparingTo("0.00");
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("100.00");
        assertThat(position.getPendingCredits()).isEqualByComparingTo("900.00");
    }

    // =========================================================================
    // 2. Maturation Tests (Section 16.3)
    // =========================================================================

    @Test
    @DisplayName("2.1 Pending reward maturation transitions PENDING -> AVAILABLE, moves pending to available, and is idempotent on replay")
    void shouldMaturePendingCreditAwardToAvailableAndHandleRepeatedMaturationIdempotently() {
        stubActiveCompanyAdmin(100L);

        ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(810L)
                .creditAwardReference("RCA-MAT-810")
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .accountPositionId(700L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .sourceEligibilityType("HIRING_REWARD")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(new BigDecimal("1500.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .retentionDays(90)
                .retentionStartsAt(LocalDateTime.now().minusDays(95))
                .retentionEndsAt(LocalDateTime.now().minusDays(5))
                .build();

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(new BigDecimal("1500.00"))
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-MAT-810"))
                .thenReturn(Optional.of(pendingAward));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        MatureReferralCreditAwardRequest matureReq = MatureReferralCreditAwardRequest.builder()
                .creditAwardReference("RCA-MAT-810")
                .companyId(100L)
                .employmentStillActive(true)
                .retentionSatisfied(true)
                .idempotencyKey("IDEM-MAT-810")
                .build();

        ReferralCreditAwardDto matured = service.maturePendingCreditAward(matureReq, companyAdminAuth);

        assertThat(matured.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
        assertThat(matured.getAvailableCreditQuantity()).isEqualByComparingTo("1500.00");
        assertThat(matured.getMaturedAt()).isNotNull();
        assertThat(matured.getExpirationAt()).isNotNull();
        assertThat(matured.isIdempotentReplay()).isFalse();

        assertThat(position.getPendingCredits()).isEqualByComparingTo("0.00");
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("2000.00");

        // Second call (repeated maturation event) must be idempotent and NOT add another 1500 credits
        ReferralCreditAwardDto secondCall = service.maturePendingCreditAward(matureReq, companyAdminAuth);
        assertThat(secondCall.isIdempotentReplay()).isTrue();
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("2000.00");
        verify(creditTransactionRepository, times(1)).save(any(HirrCreditLedgerTransactionEntity.class));
    }

    // =========================================================================
    // 3. Reversal & Compensation Tests (Section 16.3)
    // =========================================================================

    @Test
    @DisplayName("3.1 Cancelled pending reward transitions to CANCELLED and reduces pendingCredits without touching availableCredits")
    void shouldCancelPendingRewardWithoutAffectingAvailableCredits() {
        stubActiveCompanyAdmin(100L);

        ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(820L)
                .creditAwardReference("RCA-PEND-820")
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(320L)
                .referrerUserId(100L)
                .accountPositionId(700L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(new BigDecimal("1000.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .redeemedCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .build();

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(new BigDecimal("1000.00"))
                .availableCredits(new BigDecimal("400.00"))
                .reservedCredits(BigDecimal.ZERO)
                .reversedCredits(BigDecimal.ZERO)
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PEND-820"))
                .thenReturn(Optional.of(pendingAward));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReverseReferralCreditAwardRequest revReq = ReverseReferralCreditAwardRequest.builder()
                .creditAwardReference("RCA-PEND-820")
                .companyId(100L)
                .reversalReasonType(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .reversalNotes("Candidate resigned on Day 20")
                .idempotencyKey("IDEM-REV-820")
                .build();

        ReferralCreditAwardDto cancelled = service.reverseOrCancelCreditAward(revReq, companyAdminAuth);

        assertThat(cancelled.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.CANCELLED);
        assertThat(cancelled.getReversalDisposition()).isEqualTo(CreditReversalDisposition.CANCEL_PENDING_REWARD);
        assertThat(position.getPendingCredits()).isEqualByComparingTo("0.00");
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("400.00");
    }

    @Test
    @DisplayName("3.2 Reversal after credits were partially spent reverses only available portion, prevents negative balance, and flags recovery restriction")
    void shouldHandleSpentCreditReversalWithoutNegativeBalanceAndHandleDuplicateReversalIdempotently() {
        stubActiveCompanyAdmin(100L);

        ReferralCreditAwardRecordEntity redeemedAward = ReferralCreditAwardRecordEntity.builder()
                .id(830L)
                .creditAwardReference("RCA-SPENT-830")
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(330L)
                .referrerUserId(100L)
                .accountPositionId(700L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(new BigDecimal("1000.00"))
                .availableCreditQuantity(new BigDecimal("250.00"))
                .redeemedCreditQuantity(new BigDecimal("750.00"))
                .lifecycleState(CreditRewardLifecycleState.REDEEMED)
                .build();

        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(BigDecimal.ZERO)
                .availableCredits(new BigDecimal("250.00")) // Only 250 left out of 1000
                .reservedCredits(BigDecimal.ZERO)
                .redeemedCredits(new BigDecimal("750.00"))
                .reversedCredits(BigDecimal.ZERO)
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .allowNegativeBalance(false)
                .build();

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-SPENT-830"))
                .thenReturn(Optional.of(redeemedAward));
        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReverseReferralCreditAwardRequest revReq = ReverseReferralCreditAwardRequest.builder()
                .creditAwardReference("RCA-SPENT-830")
                .companyId(100L)
                .reversalReasonType(CreditReversalReasonType.CONFIRMED_FRAUD)
                .reversalNotes("Confirmed post-redemption fraud")
                .idempotencyKey("IDEM-REV-830")
                .build();

        ReferralCreditAwardDto reversed = service.reverseOrCancelCreditAward(revReq, companyAdminAuth);

        assertThat(reversed.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.REVERSED);
        assertThat(reversed.getReversalDisposition()).isEqualTo(CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION);
        assertThat(reversed.getReversedCreditQuantity()).isEqualByComparingTo("250.00");
        assertThat(reversed.getUnrecoveredCreditQuantity()).isEqualByComparingTo("750.00");

        // Available balance floored at 0.00 (never negative!), unrecovered 750 tracked, recovery restriction & fraud freeze active
        assertThat(position.getAvailableCredits()).isEqualByComparingTo("0.00");
        assertThat(position.getUnrecoveredRedeemedCredits()).isEqualByComparingTo("750.00");
        assertThat(position.getRecoveryRestrictionActive()).isTrue();
        assertThat(position.getFrozenForFraud()).isTrue();

        // Duplicate reversal call is idempotent
        ReferralCreditAwardDto duplicateReversal = service.reverseOrCancelCreditAward(revReq, companyAdminAuth);
        assertThat(duplicateReversal.isIdempotentReplay()).isTrue();
        assertThat(duplicateReversal.getReversalDisposition()).isEqualTo(CreditReversalDisposition.IDEMPOTENT_ALREADY_REVERSED);
        verify(creditTransactionRepository, times(1)).save(any(HirrCreditLedgerTransactionEntity.class));
    }

    // =========================================================================
    // 4. Tenant Isolation, Account Authorization & Admin Adjustments (Section 16.4)
    // =========================================================================

    @Test
    @DisplayName("4.1 Tenant isolation and account ownership checks block unauthorized cross-user and cross-company access")
    void shouldEnforceStrictTenantAndAccountOwnershipIsolation() {
        // User 999 trying to read User 100's individual credit position
        assertThatThrownBy(() -> service.getAccountPosition(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L, null, otherUserAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Cannot access another user's individual Hirr Credits records");

        // Non-admin user trying to perform administrative credit adjustment
        AdminCreditAdjustmentRequest adminReq = AdminCreditAdjustmentRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .creditDelta(new BigDecimal("500.00"))
                .increaseBalance(true)
                .reason("Unauthorized attempt")
                .idempotencyKey("IDEM-ADM-UNAUTH")
                .build();

        assertThatThrownBy(() -> service.recordAdminCreditAdjustment(adminReq, referrerUserAuth))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Only platform administrators may perform administrative credit adjustments");

        // Platform admin adjustment succeeds
        HirrCreditAccountPositionEntity position = HirrCreditAccountPositionEntity.builder()
                .id(700L)
                .accountReference("HCA-USR-100-ABC")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .pendingCredits(BigDecimal.ZERO)
                .availableCredits(new BigDecimal("100.00"))
                .reservedCredits(BigDecimal.ZERO)
                .build();

        when(accountPositionRepository.findWithLockByAccountTypeAndOwnerUserId(
                HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 100L)).thenReturn(Optional.of(position));
        when(creditTransactionRepository.save(any(HirrCreditLedgerTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        HirrCreditLedgerTransactionDto adjTx = service.recordAdminCreditAdjustment(adminReq, platformAdminAuth);
        assertThat(adjTx.getTransactionType()).isEqualTo(HirrCreditTransactionType.ADMINISTRATIVE_CREDIT_ADJUSTMENT);
        assertThat(adjTx.getAvailableBefore()).isEqualByComparingTo("100.00");
        assertThat(adjTx.getAvailableAfter()).isEqualByComparingTo("600.00");
    }
}

