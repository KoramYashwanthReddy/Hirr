package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.AddonPurchaseEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.repository.AddonPurchaseRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.entity.JobPromotion;
import com.hyrrapp.modules.jobs.repository.JobPromotionRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.impl.HirrCreditRefundAndReversalPolicyServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class HirrCreditRefundAndReversalPolicyServiceTest {

    @Mock
    private HirrCreditRefundPolicyRepository refundPolicyRepository;
    @Mock
    private HirrCreditRefundRequestRepository refundRequestRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private HirrCreditReservationRepository reservationRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRepository;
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
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private JobPromotionRepository jobPromotionRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private HirrCreditRefundAndReversalPolicyServiceImpl refundService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private Authentication adminAuth;
    private Authentication userAuth;
    private Authentication companyAdminAuth;

    private HirrCreditAccountPositionEntity userWallet;
    private HirrCreditAccountPositionEntity companyWallet;

    @BeforeEach
    void setUp() {
        adminPrincipal = new UserPrincipal(
                1L, "admin", "admin@hirrapp.com", "pass", "System Admin",
                Role.ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );
        adminAuth = new UsernamePasswordAuthenticationToken(adminPrincipal, null, adminPrincipal.getAuthorities());

        userPrincipal = new UserPrincipal(
                101L, "john", "john@hirrapp.com", "pass", "John Doe",
                Role.USER, true, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        userAuth = new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());

        companyAdminPrincipal = new UserPrincipal(
                201L, "compAdmin", "compadmin@acme.com", "pass", "Acme Admin",
                Role.COMPANY_ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdminPrincipal, null, companyAdminPrincipal.getAuthorities());

        userWallet = HirrCreditAccountPositionEntity.builder()
                .id(10L)
                .accountReference("W-USER-101")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(101L)
                .availableCredits(new BigDecimal("100.00"))
                .pendingCredits(new BigDecimal("50.00"))
                .reservedCredits(new BigDecimal("20.00"))
                .redeemedCredits(new BigDecimal("200.00"))
                .reversedCredits(BigDecimal.ZERO)
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .recoveryRestrictionActive(false)
                .build();

        companyWallet = HirrCreditAccountPositionEntity.builder()
                .id(20L)
                .accountReference("W-COMP-501")
                .accountType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(501L)
                .availableCredits(new BigDecimal("500.00"))
                .pendingCredits(BigDecimal.ZERO)
                .reservedCredits(new BigDecimal("100.00"))
                .redeemedCredits(new BigDecimal("1000.00"))
                .reversedCredits(BigDecimal.ZERO)
                .unrecoveredRedeemedCredits(BigDecimal.ZERO)
                .recoveryRestrictionActive(false)
                .build();

        when(accountPositionRepository.findById(10L)).thenReturn(Optional.of(userWallet));
        when(accountPositionRepository.findWithLockById(10L)).thenReturn(Optional.of(userWallet));
        when(accountPositionRepository.findById(20L)).thenReturn(Optional.of(companyWallet));
        when(accountPositionRepository.findWithLockById(20L)).thenReturn(Optional.of(companyWallet));

        CompanyMember companyMember = CompanyMember.builder()
                .companyId(501L)
                .userId(201L)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(companyMember));

        when(refundRequestRepository.save(any(HirrCreditRefundRequestEntity.class))).thenAnswer(inv -> {
            HirrCreditRefundRequestEntity req = inv.getArgument(0);
            if (req.getId() == null) req.setId(999L);
            return req;
        });
        when(refundPolicyRepository.save(any(HirrCreditRefundPolicyEntity.class))).thenAnswer(inv -> {
            HirrCreditRefundPolicyEntity p = inv.getArgument(0);
            if (p.getId() == null) p.setId(888L);
            return p;
        });
    }

    // =========================================================================
    // 1. EVALUATION TESTS (PRORATED, FULL, INELIGIBLE, PARTIAL CAPPING)
    // =========================================================================

    @Test
    @DisplayName("Evaluate eligibility: unconsumed reservation release is fully eligible")
    void evaluateEligibility_unconsumedReservation_isFullyEligible() {
        HirrCreditReservationEntity res = HirrCreditReservationEntity.builder()
                .id(1L)
                .reservationReference("RES-001")
                .accountPositionId(10L)
                .walletReference("W-USER-101")
                .ownerUserId(101L)
                .reservedCreditAmount(new BigDecimal("20.00"))
                .consumedCreditAmount(BigDecimal.ZERO)
                .releasedCreditAmount(BigDecimal.ZERO)
                .reservationState(CreditReservationState.RESERVED)
                .reservationTxReference("CTX-RES-001")
                .build();
        when(reservationRepository.findByReservationReference("RES-001")).thenReturn(Optional.of(res));

        EvaluateCreditRefundEligibilityRequest req = EvaluateCreditRefundEligibilityRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.RESERVATION_RELEASE)
                .originalReservationReference("RES-001")
                .build();

        CreditRefundEligibilityDecisionDto decision = refundService.evaluateRefundOrReversalEligibility(req, userAuth);

        assertThat(decision.isEligible()).isTrue();
        assertThat(decision.getResolvedAdjustmentCategory()).isEqualTo(CreditAdjustmentCategory.RESERVATION_RELEASE);
        assertThat(decision.getEligibleCreditAmount()).isEqualByComparingTo("20.00");
        assertThat(decision.isApprovalRequired()).isFalse();
    }

    @Test
    @DisplayName("Evaluate eligibility: subscription cancellation with remaining period is prorated")
    void evaluateEligibility_subscriptionCancellation_prorated() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime periodStart = now.minusDays(10);
        LocalDateTime periodEnd = now.plusDays(20); // total 30 days, 20 days remaining (~66.67%)

        HirrCreditSubscriptionRedemptionEntity subRed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(1L)
                .redemptionReference("CSRED-100")
                .accountPositionId(10L)
                .walletReference("W-USER-101")
                .ownerUserId(101L)
                .creditsRequired(new BigDecimal("300.00"))
                .consumptionTxReference("CTX-CONS-SUB")
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .redemptionStatus(SubscriptionRedemptionStatus.COMPLETED)
                .build();
        when(subscriptionRedemptionRepository.findByRedemptionReference("CSRED-100")).thenReturn(Optional.of(subRed));

        HirrCreditLedgerTransactionEntity consTx = HirrCreditLedgerTransactionEntity.builder()
                .id(50L)
                .transactionReference("CTX-CONS-SUB")
                .creditQuantity(new BigDecimal("300.00"))
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-CONS-SUB")).thenReturn(Optional.of(consTx));
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(50L)).thenReturn(Collections.emptyList());

        EvaluateCreditRefundEligibilityRequest req = EvaluateCreditRefundEligibilityRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT)
                .originalOperationReference("CSRED-100")
                .build();

        CreditRefundEligibilityDecisionDto decision = refundService.evaluateRefundOrReversalEligibility(req, userAuth);

        assertThat(decision.isEligible()).isTrue();
        assertThat(decision.getResolvedAdjustmentCategory()).isEqualTo(CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT);
        assertThat(decision.getEligibleCreditAmount()).isGreaterThan(BigDecimal.ZERO);
        assertThat(decision.getEligibleCreditAmount()).isLessThan(new BigDecimal("300.00"));
    }

    @Test
    @DisplayName("Evaluate eligibility: already fully refunded operation is ineligible")
    void evaluateEligibility_alreadyFullyRefunded_isIneligible() {
        HirrCreditSubscriptionRedemptionEntity subRed = HirrCreditSubscriptionRedemptionEntity.builder()
                .id(2L)
                .redemptionReference("CSRED-200")
                .accountPositionId(10L)
                .walletReference("W-USER-101")
                .ownerUserId(101L)
                .creditsRequired(new BigDecimal("100.00"))
                .consumptionTxReference("CTX-CONS-SUB2")
                .redemptionStatus(SubscriptionRedemptionStatus.COMPENSATED)
                .build();
        when(subscriptionRedemptionRepository.findByRedemptionReference("CSRED-200")).thenReturn(Optional.of(subRed));

        HirrCreditLedgerTransactionEntity consTx = HirrCreditLedgerTransactionEntity.builder()
                .id(51L)
                .transactionReference("CTX-CONS-SUB2")
                .creditQuantity(new BigDecimal("100.00"))
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-CONS-SUB2")).thenReturn(Optional.of(consTx));

        HirrCreditLedgerTransactionEntity priorRefundTx = HirrCreditLedgerTransactionEntity.builder()
                .id(52L)
                .transactionReference("CTX-REF-PRIOR")
                .creditQuantity(new BigDecimal("100.00"))
                .compensatedTransactionId(51L)
                .build();
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(51L))
                .thenReturn(List.of(priorRefundTx));

        EvaluateCreditRefundEligibilityRequest req = EvaluateCreditRefundEligibilityRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.CANCELLATION_ADJUSTMENT)
                .originalOperationReference("CSRED-200")
                .build();

        CreditRefundEligibilityDecisionDto decision = refundService.evaluateRefundOrReversalEligibility(req, userAuth);

        assertThat(decision.isEligible()).isFalse();
        assertThat(decision.getIneligibilityCode()).isEqualTo("ALREADY_FULLY_REFUNDED");
        assertThat(decision.getRemainingReversibleAmount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // =========================================================================
    // 2. SPENT-CREDIT AWARD REVERSAL POLICIES
    // =========================================================================

    @Test
    @DisplayName("Award reversal: unspent pending credits are cancelled immediately")
    void submitRefundOrReversal_pendingAward_cancelledImmediately() {
        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(1L)
                .creditAwardReference("CAWD-PEND-01")
                .accountPositionId(10L)
                .companyId(501L)
                .referrerUserId(101L)
                .creditQuantity(new BigDecimal("50.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .reversedCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .ledgerTransactionReference("CTX-AWD-01")
                .build();
        when(creditAwardRepository.findByCreditAwardReference("CAWD-PEND-01")).thenReturn(Optional.of(award));
        when(creditAwardRepository.findWithLockByCreditAwardReference("CAWD-PEND-01")).thenReturn(Optional.of(award));

        HirrCreditLedgerTransactionDto compTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REV-01")
                .availableAfter(new BigDecimal("100.00"))
                .pendingAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(compTx);

        SubmitCreditRefundOrReversalRequest req = SubmitCreditRefundOrReversalRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                .originalAwardReference("CAWD-PEND-01")
                .reasonType(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .reasonNotes("Candidate left company within retention period")
                .idempotencyKey("IDEM-REV-AWD-01")
                .build();

        CreditRefundRequestResultDto result = refundService.submitRefundOrReversalRequest(req, adminAuth);

        assertThat(result.getRequestStatus()).isEqualTo(CreditRefundRequestStatus.COMPLETED);
        assertThat(result.getUnspentReversedAmount()).isEqualByComparingTo("50.00");
        assertThat(result.getUnrecoveredDeficitAmount()).isEqualByComparingTo("0.00");
        assertThat(result.getReversalDisposition()).isEqualTo(CreditReversalDisposition.CANCEL_PENDING_REWARD);
        verify(ledgerService).recordTransaction(any(RecordLedgerTransactionRequest.class), any());
    }

    @Test
    @DisplayName("Award reversal: available award already spent records unrecovered deficit under ALLOW_DEFICIT_WITH_RESTRICTION")
    void submitRefundOrReversal_spentAward_recordsDeficit() {
        // User has only 10 available credits, but award was 50 (40 credits were already spent)
        userWallet.setAvailableCredits(new BigDecimal("10.00"));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(2L)
                .creditAwardReference("CAWD-SPENT-01")
                .accountPositionId(10L)
                .companyId(501L)
                .referrerUserId(101L)
                .creditQuantity(new BigDecimal("50.00"))
                .availableCreditQuantity(new BigDecimal("10.00"))
                .reversedCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-AWD-02")
                .build();
        when(creditAwardRepository.findByCreditAwardReference("CAWD-SPENT-01")).thenReturn(Optional.of(award));
        when(creditAwardRepository.findWithLockByCreditAwardReference("CAWD-SPENT-01")).thenReturn(Optional.of(award));

        HirrCreditLedgerTransactionDto compTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REV-02")
                .availableAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(compTx);

        SubmitCreditRefundOrReversalRequest req = SubmitCreditRefundOrReversalRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                .originalAwardReference("CAWD-SPENT-01")
                .reasonType(CreditReversalReasonType.CONFIRMED_FRAUD)
                .reasonNotes("Self-referral fraud confirmed post-payout")
                .spentCreditReversalModeOverride(SpentCreditReversalPolicyMode.ALLOW_DEFICIT_WITH_RESTRICTION)
                .idempotencyKey("IDEM-REV-AWD-02")
                .build();

        CreditRefundRequestResultDto result = refundService.submitRefundOrReversalRequest(req, adminAuth);

        assertThat(result.getRequestStatus()).isEqualTo(CreditRefundRequestStatus.COMPLETED);
        assertThat(result.getUnspentReversedAmount()).isEqualByComparingTo("10.00");
        assertThat(result.getUnrecoveredDeficitAmount()).isEqualByComparingTo("40.00");
        assertThat(result.getReversalDisposition()).isEqualTo(CreditReversalDisposition.PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION);
    }

    @Test
    @DisplayName("Award reversal: spent award with REVERSE_UNSPENT_ONLY reverses only unspent portion")
    void submitRefundOrReversal_spentAward_reverseUnspentOnly() {
        userWallet.setAvailableCredits(new BigDecimal("15.00"));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(3L)
                .creditAwardReference("CAWD-SPENT-02")
                .accountPositionId(10L)
                .companyId(501L)
                .referrerUserId(101L)
                .creditQuantity(new BigDecimal("60.00"))
                .availableCreditQuantity(new BigDecimal("15.00"))
                .reversedCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .ledgerTransactionReference("CTX-AWD-03")
                .build();
        when(creditAwardRepository.findByCreditAwardReference("CAWD-SPENT-02")).thenReturn(Optional.of(award));
        when(creditAwardRepository.findWithLockByCreditAwardReference("CAWD-SPENT-02")).thenReturn(Optional.of(award));

        HirrCreditLedgerTransactionDto compTx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-REV-03")
                .availableAfter(BigDecimal.ZERO)
                .build();
        when(ledgerService.recordTransaction(any(RecordLedgerTransactionRequest.class), any())).thenReturn(compTx);

        SubmitCreditRefundOrReversalRequest req = SubmitCreditRefundOrReversalRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.AWARD_REVERSAL)
                .originalAwardReference("CAWD-SPENT-02")
                .reasonType(CreditReversalReasonType.INVALID_REFERRAL_EVIDENCE)
                .reasonNotes("Disqualified evidence")
                .spentCreditReversalModeOverride(SpentCreditReversalPolicyMode.REVERSE_UNSPENT_ONLY)
                .idempotencyKey("IDEM-REV-AWD-03")
                .build();

        CreditRefundRequestResultDto result = refundService.submitRefundOrReversalRequest(req, adminAuth);

        // Requested was 60.00, but only 15.00 was reversed; status PARTIALLY_COMPLETED
        assertThat(result.getRequestStatus()).isEqualTo(CreditRefundRequestStatus.PARTIALLY_COMPLETED);
        assertThat(result.getApprovedCreditAmount()).isEqualByComparingTo("15.00");
        assertThat(result.getUnspentReversedAmount()).isEqualByComparingTo("15.00");
        assertThat(result.getUnrecoveredDeficitAmount()).isEqualByComparingTo("0.00");
    }

    // =========================================================================
    // 3. SEPARATION OF DUTIES & APPROVAL WORKFLOW
    // =========================================================================

    @Test
    @DisplayName("Approval workflow: request above threshold enters PENDING_APPROVAL and cannot be self-approved by requester")
    void approvalWorkflow_separationOfDutiesEnforced() {
        HirrCreditLedgerTransactionEntity origTx = HirrCreditLedgerTransactionEntity.builder()
                .id(100L)
                .transactionReference("CTX-HIGH-VAL")
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .accountPositionId(20L)
                .companyId(501L)
                .creditQuantity(new BigDecimal("800.00")) // Above 500 threshold
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-HIGH-VAL")).thenReturn(Optional.of(origTx));
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(100L)).thenReturn(Collections.emptyList());

        SubmitCreditRefundOrReversalRequest submitReq = SubmitCreditRefundOrReversalRequest.builder()
                .adjustmentCategory(CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND)
                .originalLedgerTxReference("CTX-HIGH-VAL")
                .requestedCreditAmount(new BigDecimal("800.00"))
                .reasonType(CreditReversalReasonType.BILLING_DISPUTE_OR_OVERCHARGE)
                .reasonNotes("Disputed bulk charge")
                .idempotencyKey("IDEM-HIGH-01")
                .build();

        CreditRefundRequestResultDto submitResult = refundService.submitRefundOrReversalRequest(submitReq, companyAdminAuth);
        assertThat(submitResult.getRequestStatus()).isEqualTo(CreditRefundRequestStatus.PENDING_APPROVAL);
        assertThat(submitResult.getApprovalRequired()).isTrue();

        // Attempt self-approval by same requester (companyAdminPrincipal, id=201) -> must fail SoD
        HirrCreditRefundRequestEntity pendingEntity = HirrCreditRefundRequestEntity.builder()
                .id(99L)
                .requestReference(submitResult.getRequestReference())
                .accountPositionId(20L)
                .companyId(501L)
                .originalCreditAmount(new BigDecimal("800.00"))
                .requestedCreditAmount(new BigDecimal("800.00"))
                .eligibleCreditAmount(new BigDecimal("800.00"))
                .approvedCreditAmount(new BigDecimal("800.00"))
                .originalLedgerTxReference("CTX-HIGH-VAL")
                .adjustmentCategory(CreditAdjustmentCategory.CONSUMED_CREDIT_REFUND)
                .policyCode("POL-DEFAULT-GENERAL_LEDGER")
                .policyVersion(1)
                .requestStatus(CreditRefundRequestStatus.PENDING_APPROVAL)
                .requestedByUserId(201L) // requester is user 201
                .reasonType(CreditReversalReasonType.BILLING_DISPUTE_OR_OVERCHARGE)
                .reasonNotes("Disputed")
                .build();
        when(refundRequestRepository.findWithLockByRequestReference(submitResult.getRequestReference()))
                .thenReturn(Optional.of(pendingEntity));

        ApproveOrRejectCreditRefundRequest approveReq = ApproveOrRejectCreditRefundRequest.builder()
                .approved(true)
                .reviewNotes("Self-approving my request")
                .idempotencyKey("IDEM-REVW-01")
                .build();

        assertThatThrownBy(() -> refundService.reviewRefundOrReversalRequest(submitResult.getRequestReference(), approveReq, companyAdminAuth))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Separation of duties violation");

        // Approval by a different authorized administrator (adminPrincipal, id=1) -> succeeds
        CreditTransactionReversalDto revDto = CreditTransactionReversalDto.builder()
                .compensatingTransactionReference("CTX-COMP-800")
                .reversalAmount(new BigDecimal("800.00"))
                .build();
        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), any())).thenReturn(revDto);

        CreditRefundRequestResultDto approvedResult = refundService.reviewRefundOrReversalRequest(
                submitResult.getRequestReference(), approveReq, adminAuth
        );

        assertThat(approvedResult.getRequestStatus()).isEqualTo(CreditRefundRequestStatus.COMPLETED);
        assertThat(approvedResult.getCompensatingLedgerTxReference()).isEqualTo("CTX-COMP-800");
    }

    // =========================================================================
    // 4. DOWNSTREAM INTEGRATIONS (SUBSCRIPTION, ADDON, RESUME, RECRUITMENT)
    // =========================================================================

    @Test
    @DisplayName("Cancellation integration: recruitment campaign cancel updates JobPromotion and refunds credits")
    void processCancellation_recruitmentFeature_cancelsPromotionAndRefunds() {
        LocalDateTime now = LocalDateTime.now();
        HirrCreditRecruitmentFeatureRedemptionEntity recRed = HirrCreditRecruitmentFeatureRedemptionEntity.builder()
                .id(1L)
                .redemptionReference("RFCRED-701")
                .accountPositionId(20L)
                .walletReference("W-COMP-501")
                .companyId(501L)
                .creditsRequired(new BigDecimal("200.00"))
                .creditsConsumed(new BigDecimal("200.00"))
                .consumptionLedgerTxRef("CTX-CONS-REC")
                .promotionId(777L)
                .targetJobId(888L)
                .effectiveFrom(now.minusDays(1))
                .expiresAt(now.plusDays(13))
                .redemptionStatus(RecruitmentFeatureRedemptionStatus.COMPLETED)
                .activationStatus(RecruitmentFeatureActivationStatus.ACTIVE)
                .build();
        when(recruitmentRedemptionRepository.findByRedemptionReference("RFCRED-701")).thenReturn(Optional.of(recRed));

        HirrCreditLedgerTransactionEntity consTx = HirrCreditLedgerTransactionEntity.builder()
                .id(70L)
                .transactionReference("CTX-CONS-REC")
                .creditQuantity(new BigDecimal("200.00"))
                .build();
        when(ledgerTransactionRepository.findByTransactionReference("CTX-CONS-REC")).thenReturn(Optional.of(consTx));
        when(ledgerTransactionRepository.findByCompensatedTransactionIdOrderByCreatedAtAsc(70L)).thenReturn(Collections.emptyList());

        JobPromotion promo = JobPromotion.builder()
                .id(777L)
                .companyId(501L)
                .status(com.hyrrapp.modules.jobs.enums.JobPromotionStatus.ACTIVE)
                .build();
        when(jobPromotionRepository.findById(777L)).thenReturn(Optional.of(promo));

        JobPosting job = JobPosting.builder()
                .id(888L)
                .companyId(501L)
                .isFeatured(true)
                .featuredCreditRedemptionRef("RFCRED-701")
                .build();
        when(jobPostingRepository.findById(888L)).thenReturn(Optional.of(job));

        CreditTransactionReversalDto revDto = CreditTransactionReversalDto.builder()
                .compensatingTransactionReference("CTX-COMP-REC")
                .reversalAmount(new BigDecimal("185.00"))
                .build();
        when(reservationService.reverseTransaction(any(ReverseCreditTransactionRequest.class), any())).thenReturn(revDto);

        CreditRefundRequestResultDto result = refundService.processRedemptionCancellationAdjustment(
                "RFCRED-701",
                new BigDecimal("185.00"),
                CreditReversalReasonType.CAMPAIGN_CANCELLATION,
                "Early cancel of featured promotion",
                "IDEM-REC-CANCEL-01",
                companyAdminAuth
        );

        assertThat(result.getRequestStatus()).isIn(CreditRefundRequestStatus.COMPLETED, CreditRefundRequestStatus.PARTIALLY_COMPLETED);
        assertThat(result.getCompensatingLedgerTxReference()).isEqualTo("CTX-COMP-REC");
        assertThat(promo.getStatus()).isEqualTo(com.hyrrapp.modules.jobs.enums.JobPromotionStatus.CANCELLED);
        assertThat(job.getIsFeatured()).isFalse();
    }
}

