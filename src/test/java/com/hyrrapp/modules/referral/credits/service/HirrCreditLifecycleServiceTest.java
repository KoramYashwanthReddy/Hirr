package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditLifecycleServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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
class HirrCreditLifecycleServiceTest {

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private HirrCreditLedgerService ledgerService;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private HirrCreditRewardPolicyRepository rewardPolicyRepository;

    @Mock
    private HirrCreditDomainAuditLogRepository auditLogRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private HirrCreditLifecycleServiceImpl lifecycleService;

    private ReferralCreditAwardRecordEntity pendingAward;
    private ReferralCreditAwardRecordEntity availableAward;
    private HirrCreditAccountPositionEntity walletPosition;
    private Authentication adminAuth;
    private Authentication userAuth;

    @BeforeEach
    void setUp() {
        LocalDateTime now = LocalDateTime.now();

        pendingAward = ReferralCreditAwardRecordEntity.builder()
                .id(100L)
                .creditAwardReference("RCA-PENDING-001")
                .companyId(10L)
                .campaignId(50L)
                .referralSubmissionId(200L)
                .referrerUserId(77L)
                .accountPositionId(1000L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .sourceEligibilityType("HIRING_REWARD")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("500.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .redeemedCreditQuantity(BigDecimal.ZERO)
                .expiredCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .retentionDays(90)
                .retentionStartsAt(now.minusDays(95))
                .retentionEndsAt(now.minusDays(5)) // Retention period already completed!
                .fraudInvestigationOpen(false)
                .fraudConfirmed(false)
                .approvalStatus(CreditRewardApprovalStatus.AUTO_APPROVED)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .idempotencyKey("IDEM-PEND-001")
                .build();

        availableAward = ReferralCreditAwardRecordEntity.builder()
                .id(200L)
                .creditAwardReference("RCA-AVAIL-001")
                .companyId(10L)
                .campaignId(50L)
                .referralSubmissionId(201L)
                .referrerUserId(77L)
                .accountPositionId(1000L)
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .sourceEligibilityType("HIRING_REWARD")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .creditQuantity(new BigDecimal("500.00"))
                .availableCreditQuantity(new BigDecimal("500.00"))
                .redeemedCreditQuantity(BigDecimal.ZERO)
                .expiredCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .maturedAt(now.minusDays(400))
                .expirationAt(now.minusDays(10)) // Expiration period reached!
                .fraudInvestigationOpen(false)
                .fraudConfirmed(false)
                .approvalStatus(CreditRewardApprovalStatus.AUTO_APPROVED)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .idempotencyKey("IDEM-AVAIL-001")
                .build();

        walletPosition = HirrCreditAccountPositionEntity.builder()
                .id(1000L)
                .accountReference("HCA-USR-77-ACTIVE")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .pendingCredits(new BigDecimal("500.00"))
                .availableCredits(new BigDecimal("500.00"))
                .reservedCredits(BigDecimal.ZERO)
                .redeemedCredits(BigDecimal.ZERO)
                .expiredCredits(BigDecimal.ZERO)
                .build();

        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hirrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        UserPrincipal userPrincipal = UserPrincipal.builder()
                .id(77L)
                .email("referrer@hirrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());
    }

    @Test
    @DisplayName("Mature single award successfully when retention period is satisfied")
    void shouldMaturePendingAwardWhenRetentionSatisfied() {
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001"))
                .thenReturn(Optional.of(pendingAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-MATURE-001")
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("500.00"))
                .availableAfter(new BigDecimal("500.00"))
                .pendingAfter(BigDecimal.ZERO)
                .transactionStatus("COMMITTED")
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-REQ-001")
                .build();

        CreditAwardLifecycleDetailDto result = lifecycleService.matureSingleAward("RCA-PENDING-001", req, adminAuth);

        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
        assertThat(result.getAvailableCreditQuantity()).isEqualByComparingTo("500.00");
        assertThat(result.getMaturationTxReference()).isEqualTo("CTX-MATURE-001");
        assertThat(result.getMaturedAt()).isNotNull();
        assertThat(result.getExpirationAt()).isNotNull();

        verify(ledgerService, times(1)).recordTransaction(any(RecordLedgerTransactionRequest.class), any());
        verify(eventPublisher, times(1)).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Reject maturation when retention window has not yet concluded")
    void shouldRejectMaturationBeforeRetentionEndsAt() {
        pendingAward.setRetentionEndsAt(LocalDateTime.now().plusDays(30)); // 30 days in future!
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001"))
                .thenReturn(Optional.of(pendingAward));

        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-REQ-EARLY")
                .build();

        assertThatThrownBy(() -> lifecycleService.matureSingleAward("RCA-PENDING-001", req, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Retention period has not elapsed");
    }

    @Test
    @DisplayName("Allow early maturation when forceOverrideRetentionWindow is explicitly set")
    void shouldAllowMaturationBeforeRetentionEndsAtWhenOverrideSet() {
        pendingAward.setRetentionEndsAt(LocalDateTime.now().plusDays(30));
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001"))
                .thenReturn(Optional.of(pendingAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-MATURE-EARLY")
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("500.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-REQ-OVERRIDE")
                .forceOverrideRetentionWindow(true)
                .build();

        CreditAwardLifecycleDetailDto result = lifecycleService.matureSingleAward("RCA-PENDING-001", req, adminAuth);

        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
        verify(ledgerService, times(1)).recordTransaction(any(RecordLedgerTransactionRequest.class), any());
    }

    @Test
    @DisplayName("Hold maturation when fraud investigation is open")
    void shouldHoldMaturationWhenFraudInvestigationOpen() {
        pendingAward.setFraudInvestigationOpen(true);
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001"))
                .thenReturn(Optional.of(pendingAward));

        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-REQ-FRAUD")
                .build();

        assertThatThrownBy(() -> lifecycleService.matureSingleAward("RCA-PENDING-001", req, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("fraud investigation remains open");
    }

    @Test
    @DisplayName("Return idempotent replay when award is already AVAILABLE")
    void shouldReturnIdempotentReplayWhenAlreadyAvailable() {
        pendingAward.setLifecycleState(CreditRewardLifecycleState.AVAILABLE);
        pendingAward.setAvailableCreditQuantity(new BigDecimal("500.00"));
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-PENDING-001"))
                .thenReturn(Optional.of(pendingAward));

        CreditMaturationRequest req = CreditMaturationRequest.builder()
                .idempotencyKey("MAT-REQ-REPLAY")
                .build();

        CreditAwardLifecycleDetailDto result = lifecycleService.matureSingleAward("RCA-PENDING-001", req, adminAuth);

        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
        verify(ledgerService, never()).recordTransaction(any(), any());
    }

    @Test
    @DisplayName("Expire available award when expiration timestamp is reached")
    void shouldExpireAvailableAwardWhenExpirationReached() {
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-AVAIL-001"))
                .thenReturn(Optional.of(availableAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-EXPIRE-001")
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .creditQuantity(new BigDecimal("500.00"))
                .availableAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        CreditExpirationRequest req = CreditExpirationRequest.builder()
                .idempotencyKey("EXP-REQ-001")
                .build();

        CreditAwardLifecycleDetailDto result = lifecycleService.expireSingleAward("RCA-AVAIL-001", req, adminAuth);

        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.EXPIRED);
        assertThat(result.getAvailableCreditQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getExpiredCreditQuantity()).isEqualByComparingTo("500.00");
        assertThat(result.getExpirationTxReference()).isEqualTo("CTX-EXPIRE-001");

        verify(ledgerService, times(1)).recordTransaction(any(RecordLedgerTransactionRequest.class), any());
    }

    @Test
    @DisplayName("Reject expiration when expiration timestamp has not yet passed")
    void shouldRejectExpirationBeforeExpirationDate() {
        availableAward.setExpirationAt(LocalDateTime.now().plusDays(60));
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-AVAIL-001"))
                .thenReturn(Optional.of(availableAward));

        CreditExpirationRequest req = CreditExpirationRequest.builder()
                .idempotencyKey("EXP-EARLY")
                .build();

        assertThatThrownBy(() -> lifecycleService.expireSingleAward("RCA-AVAIL-001", req, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Credit award validity has not elapsed");
    }

    @Test
    @DisplayName("Disallow expiration for non-expiring credit policy")
    void shouldDisallowExpiringNonExpiringPolicy() {
        availableAward.setExpirationAt(null); // non-expiring
        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-AVAIL-001"))
                .thenReturn(Optional.of(availableAward));

        CreditExpirationRequest req = CreditExpirationRequest.builder()
                .idempotencyKey("EXP-NON-EXP")
                .build();

        assertThatThrownBy(() -> lifecycleService.expireSingleAward("RCA-AVAIL-001", req, adminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("NON_EXPIRING policy and cannot be expired");
    }

    @Test
    @DisplayName("Expire only remaining available amount when award is partially consumed")
    void shouldExpireOnlyRemainingAvailableAmountForPartiallyConsumedAward() {
        // Award was 500, but 300 was already redeemed, leaving 200 available
        availableAward.setCreditQuantity(new BigDecimal("500.00"));
        availableAward.setRedeemedCreditQuantity(new BigDecimal("300.00"));
        availableAward.setAvailableCreditQuantity(new BigDecimal("200.00"));

        when(creditAwardRepository.findWithLockByCreditAwardReference("RCA-AVAIL-001"))
                .thenReturn(Optional.of(availableAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-EXPIRE-PARTIAL")
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .creditQuantity(new BigDecimal("200.00"))
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(ledgerTx);

        CreditExpirationRequest req = CreditExpirationRequest.builder()
                .idempotencyKey("EXP-PARTIAL-001")
                .build();

        CreditAwardLifecycleDetailDto result = lifecycleService.expireSingleAward("RCA-AVAIL-001", req, adminAuth);

        assertThat(result.getLifecycleState()).isEqualTo(CreditRewardLifecycleState.EXPIRED);
        assertThat(result.getAvailableCreditQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getExpiredCreditQuantity()).isEqualByComparingTo("200.00");
    }

    @Test
    @DisplayName("Execute batch maturation sweep across eligible pending awards")
    void shouldExecuteMaturationSweepInBoundedBatch() {
        when(creditAwardRepository.findPendingAwardsEligibleForMaturation(any(), any()))
                .thenReturn(List.of(pendingAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-SWEEP-MAT")
                .transactionType(HirrCreditTransactionType.CREDIT_MATURATION)
                .creditQuantity(new BigDecimal("500.00"))
                .build();
        when(ledgerService.recordTransaction(any(), any())).thenReturn(ledgerTx);

        CreditLifecycleSweepRequest sweepReq = CreditLifecycleSweepRequest.builder()
                .batchSize(50)
                .build();

        CreditMaturationSweepResultDto result = lifecycleService.executeMaturationSweep(sweepReq, adminAuth);

        assertThat(result.getProcessedCount()).isEqualTo(1);
        assertThat(result.getMaturedCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isEqualTo(0);
        assertThat(result.getTotalCreditsMatured()).isEqualByComparingTo("500.00");
        assertThat(result.getMaturedAwardReferences()).contains("RCA-PENDING-001");
    }

    @Test
    @DisplayName("Execute batch expiration sweep across eligible available awards")
    void shouldExecuteExpirationSweepInBoundedBatch() {
        when(creditAwardRepository.findAvailableAwardsEligibleForExpiration(any(), any()))
                .thenReturn(List.of(availableAward));
        when(accountPositionRepository.findWithLockById(1000L)).thenReturn(Optional.of(walletPosition));
        when(creditAwardRepository.save(any(ReferralCreditAwardRecordEntity.class))).thenAnswer(i -> i.getArgument(0));

        HirrCreditLedgerTransactionDto ledgerTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-SWEEP-EXP")
                .transactionType(HirrCreditTransactionType.CREDIT_EXPIRATION)
                .creditQuantity(new BigDecimal("500.00"))
                .build();
        when(ledgerService.recordTransaction(any(), any())).thenReturn(ledgerTx);

        CreditLifecycleSweepRequest sweepReq = CreditLifecycleSweepRequest.builder()
                .batchSize(50)
                .build();

        CreditExpirationSweepResultDto result = lifecycleService.executeExpirationSweep(sweepReq, adminAuth);

        assertThat(result.getProcessedCount()).isEqualTo(1);
        assertThat(result.getExpiredCount()).isEqualTo(1);
        assertThat(result.getFailedCount()).isEqualTo(0);
        assertThat(result.getTotalCreditsExpired()).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("Provide accurate lifecycle diagnostic audit summary")
    void shouldProvideAccurateLifecycleAuditSummary() {
        when(creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(10L, CreditRewardLifecycleState.PENDING))
                .thenReturn(List.of(pendingAward));
        when(creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(10L, CreditRewardLifecycleState.AVAILABLE))
                .thenReturn(List.of(availableAward));
        when(creditAwardRepository.findByCompanyIdAndLifecycleStateOrderByCreatedAtDesc(10L, CreditRewardLifecycleState.EXPIRED))
                .thenReturn(List.of());

        CreditLifecycleAuditSummaryDto summary = lifecycleService.getLifecycleAuditSummary(10L, adminAuth);

        assertThat(summary.getTotalPendingAwards()).isEqualTo(1);
        assertThat(summary.getTotalPendingCredits()).isEqualByComparingTo("500.00");
        assertThat(summary.getTotalAvailableAwards()).isEqualTo(1);
        assertThat(summary.getTotalAvailableCredits()).isEqualByComparingTo("500.00");
        assertThat(summary.getOverdueMaturationAwardsCount()).isEqualTo(1);
    }
}

