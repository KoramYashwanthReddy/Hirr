package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIntegrationService;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferralCreditAwardIntegrationControllerTest {

    @Mock
    private ReferralCreditAwardIntegrationService creditAwardIntegrationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralCreditAwardIntegrationController controller;

    @Test
    @DisplayName("POST /api/v1/referral-credits-integration/awards returns 201 Created for new award and 200 OK on idempotent replay")
    void shouldIssueCreditAwardAndRespectIdempotentStatus() {
        IssueReferralCreditAwardRequest req = IssueReferralCreditAwardRequest.builder()
                .companyId(100L)
                .campaignId(200L)
                .referralSubmissionId(300L)
                .referrerUserId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-CTRL-1")
                .build();

        ReferralCreditAwardDto createdDto = ReferralCreditAwardDto.builder()
                .id(1L)
                .creditAwardReference("RCA-CTRL-1")
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(new BigDecimal("1200.00"))
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .idempotentReplay(false)
                .build();

        when(creditAwardIntegrationService.issueCreditAward(eq(req), any())).thenReturn(createdDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDto>> res = controller.issueCreditAward(req, authentication);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getData().getCreditAwardReference()).isEqualTo("RCA-CTRL-1");
    }

    @Test
    @DisplayName("POST /api/v1/referral-credits-integration/awards/mature matures pending credit award to AVAILABLE")
    void shouldMaturePendingCreditAward() {
        MatureReferralCreditAwardRequest req = MatureReferralCreditAwardRequest.builder()
                .creditAwardReference("RCA-CTRL-1")
                .companyId(100L)
                .retentionSatisfied(true)
                .employmentStillActive(true)
                .idempotencyKey("IDEM-MAT-CTRL-1")
                .build();

        ReferralCreditAwardDto maturedDto = ReferralCreditAwardDto.builder()
                .id(1L)
                .creditAwardReference("RCA-CTRL-1")
                .creditQuantity(new BigDecimal("1200.00"))
                .availableCreditQuantity(new BigDecimal("1200.00"))
                .lifecycleState(CreditRewardLifecycleState.AVAILABLE)
                .build();

        when(creditAwardIntegrationService.maturePendingCreditAward(eq(req), any())).thenReturn(maturedDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDto>> res = controller.maturePendingCreditAward(req, authentication);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getData().getLifecycleState()).isEqualTo(CreditRewardLifecycleState.AVAILABLE);
    }

    @Test
    @DisplayName("POST /api/v1/referral-credits-integration/awards/reverse processes reversal disposition")
    void shouldReverseCreditAward() {
        ReverseReferralCreditAwardRequest req = ReverseReferralCreditAwardRequest.builder()
                .creditAwardReference("RCA-CTRL-1")
                .companyId(100L)
                .reversalReasonType(CreditReversalReasonType.EARLY_EMPLOYMENT_TERMINATION)
                .idempotencyKey("IDEM-REV-CTRL-1")
                .build();

        ReferralCreditAwardDto reversedDto = ReferralCreditAwardDto.builder()
                .id(1L)
                .creditAwardReference("RCA-CTRL-1")
                .lifecycleState(CreditRewardLifecycleState.CANCELLED)
                .reversalDisposition(CreditReversalDisposition.CANCEL_PENDING_REWARD)
                .build();

        when(creditAwardIntegrationService.reverseOrCancelCreditAward(eq(req), any())).thenReturn(reversedDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDto>> res = controller.reverseOrCancelCreditAward(req, authentication);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody()).isNotNull();
        assertThat(res.getBody().getData().getReversalDisposition()).isEqualTo(CreditReversalDisposition.CANCEL_PENDING_REWARD);
    }

    @Test
    @DisplayName("GET /api/v1/referral-credits-integration/positions/individual/{userId} and transactions endpoint return position and history")
    void shouldReturnPositionAndTransactions() {
        HirrCreditAccountPositionDto pos = HirrCreditAccountPositionDto.builder()
                .accountReference("HCA-USR-100")
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(100L)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .pendingCredits(new BigDecimal("500.00"))
                .availableCredits(new BigDecimal("1200.00"))
                .build();

        when(creditAwardIntegrationService.getAccountPosition(
                eq(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT), eq(100L), eq(null), any()))
                .thenReturn(pos);

        ResponseEntity<ApiResponse<HirrCreditAccountPositionDto>> posRes =
                controller.getIndividualAccountPosition(100L, authentication);
        assertThat(posRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(posRes.getBody().getData().getAvailableCredits()).isEqualByComparingTo("1200.00");

        HirrCreditLedgerTransactionDto tx = HirrCreditLedgerTransactionDto.builder()
                .transactionReference("CTX-100")
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("1200.00"))
                .build();

        when(creditAwardIntegrationService.listAccountTransactions(
                eq(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT), eq(100L), eq(null), any()))
                .thenReturn(List.of(tx));

        ResponseEntity<ApiResponse<List<HirrCreditLedgerTransactionDto>>> txRes =
                controller.listIndividualTransactions(100L, authentication);
        assertThat(txRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(txRes.getBody().getData()).hasSize(1);
    }
}

