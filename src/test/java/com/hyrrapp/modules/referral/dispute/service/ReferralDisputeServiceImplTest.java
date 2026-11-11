package com.hyrrapp.modules.referral.dispute.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeAuditEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeMessageEntity;
import com.hyrrapp.modules.referral.dispute.enums.DisputeCategory;
import com.hyrrapp.modules.referral.dispute.enums.DisputeResolutionOutcome;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.repository.ReferralCreditAdjustmentRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeAuditRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeMessageRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dispute.service.impl.ReferralDisputeServiceImpl;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 87: Referral Dispute Service Implementation Tests")
class ReferralDisputeServiceImplTest {

    @Mock
    private ReferralDisputeRepository disputeRepository;
    @Mock
    private ReferralCreditAdjustmentRepository creditAdjustmentRepository;
    @Mock
    private ReferralDisputeMessageRepository disputeMessageRepository;
    @Mock
    private ReferralDisputeAuditRepository disputeAuditRepository;
    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditReconciliationFindingRepository reconciliationFindingRepository;
    @Mock
    private ReferralCampaignRepository referralCampaignRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralDisputeServiceImpl disputeService;

    private Authentication referrerAuth;
    private Authentication superAdminAuth;
    private Authentication unauthorizedUserAuth;
    private ReferralSubmissionEntity sampleSubmission;
    private HirrCreditAccountPositionEntity sampleWallet;

    @BeforeEach
    void setUp() {
        UserPrincipal referrerPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("referrer@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        referrerAuth = new UsernamePasswordAuthenticationToken(referrerPrincipal, null, referrerPrincipal.getAuthorities());

        UserPrincipal superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("REFERRAL_DISPUTE_INVESTIGATE")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(superAdminPrincipal, null, superAdminPrincipal.getAuthorities());

        UserPrincipal unauthorizedPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("stranger@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
        unauthorizedUserAuth = new UsernamePasswordAuthenticationToken(unauthorizedPrincipal, null, unauthorizedPrincipal.getAuthorities());

        sampleSubmission = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(10L)
                .campaignId(20L)
                .referrerUserId(101L)
                .candidateFirstName("Jane")
                .candidateLastName("Doe")
                .candidateEmail("jane.doe@example.com")
                .submittedAt(LocalDateTime.now())
                .build();

        sampleWallet = HirrCreditAccountPositionEntity.builder()
                .id(301L)
                .accountReference("WLT-USR-101")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .availableCredits(new BigDecimal("100.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(BigDecimal.ZERO)
                .build();
    }

    @Test
    @DisplayName("Submit dispute successfully when caller is the referrer and no active dispute exists")
    void shouldSubmitDisputeSuccessfully() {
        when(referralSubmissionRepository.findById(501L)).thenReturn(Optional.of(sampleSubmission));
        when(disputeRepository.findActiveDisputesBySubmissionId(501L)).thenReturn(Collections.emptyList());
        when(creditAwardRecordRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(501L)).thenReturn(Collections.emptyList());
        when(accountPositionRepository.findByAccountTypeAndOwnerUserId(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, 101L))
                .thenReturn(Optional.of(sampleWallet));
        when(disputeRepository.save(any(ReferralDisputeEntity.class))).thenAnswer(invocation -> {
            ReferralDisputeEntity e = invocation.getArgument(0);
            e.setId(701L);
            return e;
        });

        CreateReferralDisputeRequest request = CreateReferralDisputeRequest.builder()
                .referralSubmissionId(501L)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .disputeReason("Referral was hired over 30 days ago but credits not awarded")
                .expectedCredits(new BigDecimal("100.00"))
                .build();

        ReferralDisputeDetailDto result = disputeService.submitDispute(request, referrerAuth);

        assertThat(result).isNotNull();
        assertThat(result.getDisputeReference()).startsWith("DSP-");
        assertThat(result.getStatus()).isEqualTo(DisputeStatus.SUBMITTED);
        assertThat(result.getSubmitterUserId()).isEqualTo(101L);
        assertThat(result.getDisputeCategory()).isEqualTo(DisputeCategory.REWARD_NOT_RECEIVED);

        verify(disputeMessageRepository, times(1)).save(any(ReferralDisputeMessageEntity.class));
        verify(disputeAuditRepository, times(1)).save(any(ReferralDisputeAuditEntity.class));
    }

    @Test
    @DisplayName("Submit dispute throws AccessDeniedException when caller is not referrer or admin")
    void shouldDenyDisputeSubmissionForUnauthorizedUser() {
        when(referralSubmissionRepository.findById(501L)).thenReturn(Optional.of(sampleSubmission));

        CreateReferralDisputeRequest request = CreateReferralDisputeRequest.builder()
                .referralSubmissionId(501L)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .disputeReason("Unauthorized dispute attempt")
                .build();

        assertThatThrownBy(() -> disputeService.submitDispute(request, unauthorizedUserAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Access denied");

        verify(disputeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Submit dispute throws ReferralConflictException when active dispute already exists")
    void shouldDenyDuplicateActiveDispute() {
        when(referralSubmissionRepository.findById(501L)).thenReturn(Optional.of(sampleSubmission));
        ReferralDisputeEntity existing = ReferralDisputeEntity.builder()
                .id(700L)
                .disputeReference("DSP-EXISTING")
                .status(DisputeStatus.UNDER_REVIEW)
                .build();
        when(disputeRepository.findActiveDisputesBySubmissionId(501L)).thenReturn(List.of(existing));

        CreateReferralDisputeRequest request = CreateReferralDisputeRequest.builder()
                .referralSubmissionId(501L)
                .disputeCategory(DisputeCategory.REWARD_NOT_RECEIVED)
                .disputeReason("Second dispute attempt")
                .build();

        assertThatThrownBy(() -> disputeService.submitDispute(request, referrerAuth))
                .isInstanceOf(ReferralConflictException.class)
                .hasMessageContaining("active dispute already exists");

        verify(disputeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Status transition: SUBMITTED -> UNDER_REVIEW -> AWAITING_INFORMATION -> UNDER_REVIEW")
    void shouldFollowValidStateTransitions() {
        ReferralDisputeEntity dispute = ReferralDisputeEntity.builder()
                .id(701L)
                .disputeReference("DSP-TRANS-01")
                .status(DisputeStatus.SUBMITTED)
                .submitterUserId(101L)
                .companyId(10L)
                .build();

        when(disputeRepository.findByDisputeReference("DSP-TRANS-01")).thenReturn(Optional.of(dispute));
        when(disputeRepository.save(any(ReferralDisputeEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. SUBMITTED -> UNDER_REVIEW
        ReferralDisputeDetailDto step1 = disputeService.updateStatus("DSP-TRANS-01",
                new UpdateDisputeStatusRequest(DisputeStatus.UNDER_REVIEW, "Beginning investigation"), superAdminAuth);
        assertThat(step1.getStatus()).isEqualTo(DisputeStatus.UNDER_REVIEW);

        // 2. Request Information: UNDER_REVIEW -> AWAITING_INFORMATION
        ReferralDisputeDetailDto step2 = disputeService.requestInformation("DSP-TRANS-01",
                new RequestDisputeInformationRequest("Please upload offer acceptance confirmation", null), superAdminAuth);
        assertThat(step2.getStatus()).isEqualTo(DisputeStatus.AWAITING_INFORMATION);

        // 3. Submitter provides info: AWAITING_INFORMATION -> UNDER_REVIEW
        ReferralDisputeDetailDto step3 = disputeService.provideInformation("DSP-TRANS-01",
                new ProvideDisputeInformationRequest("Candidate joined on Oct 1st"), referrerAuth);
        assertThat(step3.getStatus()).isEqualTo(DisputeStatus.UNDER_REVIEW);
    }

    @Test
    @DisplayName("Invalid state transition throws ReferralDomainException")
    void shouldRejectInvalidStateTransition() {
        ReferralDisputeEntity dispute = ReferralDisputeEntity.builder()
                .id(701L)
                .disputeReference("DSP-INVALID")
                .status(DisputeStatus.CLOSED)
                .build();

        when(disputeRepository.findByDisputeReference("DSP-INVALID")).thenReturn(Optional.of(dispute));

        assertThatThrownBy(() -> disputeService.updateStatus("DSP-INVALID",
                new UpdateDisputeStatusRequest(DisputeStatus.AWAITING_INFORMATION, "Invalid jump"), superAdminAuth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Invalid status transition");
    }

    @Test
    @DisplayName("Resolve dispute records resolution outcome and separates financial adjustment")
    void shouldResolveDisputeWithoutDirectLedgerExecution() {
        ReferralDisputeEntity dispute = ReferralDisputeEntity.builder()
                .id(701L)
                .disputeReference("DSP-RESOLVE-01")
                .status(DisputeStatus.UNDER_REVIEW)
                .companyId(10L)
                .submitterUserId(101L)
                .walletReference("WLT-USR-101")
                .accountPositionId(301L)
                .adjustmentRequired(false)
                .build();

        when(disputeRepository.findByDisputeReference("DSP-RESOLVE-01")).thenReturn(Optional.of(dispute));
        when(accountPositionRepository.findById(301L)).thenReturn(Optional.of(sampleWallet));
        when(creditAdjustmentRepository.save(any())).thenAnswer(i -> {
            var adj = (com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity) i.getArgument(0);
            adj.setId(801L);
            return adj;
        });
        when(disputeRepository.save(any(ReferralDisputeEntity.class))).thenAnswer(i -> i.getArgument(0));

        ResolveDisputeRequest request = ResolveDisputeRequest.builder()
                .outcome(DisputeResolutionOutcome.REWARD_ELIGIBLE_UNISSUED)
                .rationale("Confirmed candidate joined and completed probation. Reward due.")
                .adjustmentRequired(true)
                .proposedCreditDelta(new BigDecimal("100.00"))
                .increaseBalance(true)
                .build();

        ReferralDisputeDetailDto resolved = disputeService.resolveDispute("DSP-RESOLVE-01", request, superAdminAuth);

        assertThat(resolved.getStatus()).isEqualTo(DisputeStatus.RESOLVED);
        assertThat(resolved.getResolutionOutcome()).isEqualTo(DisputeResolutionOutcome.REWARD_ELIGIBLE_UNISSUED);
        assertThat(resolved.getAdjustmentRequired()).isTrue();
        assertThat(resolved.getAdjustmentStatus()).isEqualTo(com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus.REQUESTED);

        // Verify ledger was NOT executed directly during dispute resolution
        verifyNoInteractions(ledgerTransactionRepository);
    }

    @Test
    @DisplayName("Reopening resolved dispute transitions back to UNDER_REVIEW and preserves audit")
    void shouldReopenResolvedDispute() {
        ReferralDisputeEntity dispute = ReferralDisputeEntity.builder()
                .id(701L)
                .disputeReference("DSP-REOPEN-01")
                .status(DisputeStatus.RESOLVED)
                .resolutionOutcome(DisputeResolutionOutcome.ORIGINAL_DECISION_UPHELD)
                .reopenedCount(0)
                .build();

        when(disputeRepository.findByDisputeReference("DSP-REOPEN-01")).thenReturn(Optional.of(dispute));
        when(disputeRepository.save(any(ReferralDisputeEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReferralDisputeDetailDto reopened = disputeService.reopenDispute("DSP-REOPEN-01",
                new ReopenDisputeRequest("New employment verification document submitted"), superAdminAuth);

        assertThat(reopened.getStatus()).isEqualTo(DisputeStatus.UNDER_REVIEW);
        assertThat(reopened.getReopenedCount()).isEqualTo(1);
        verify(disputeAuditRepository).save(argThat(a -> a.getAction() == com.hyrrapp.modules.referral.dispute.enums.DisputeAuditAction.REOPENED));
    }
}

