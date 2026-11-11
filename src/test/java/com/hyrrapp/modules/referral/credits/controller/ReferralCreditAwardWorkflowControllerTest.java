package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditAwardEligibilityStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditAwardIssuanceStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardApprovalStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIssuanceService;
import com.hyrrapp.modules.referral.model.RewardMilestone;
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
class ReferralCreditAwardWorkflowControllerTest {

    @Mock
    private ReferralCreditAwardIssuanceService awardIssuanceService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralCreditAwardWorkflowController controller;

    @Test
    @DisplayName("POST /evaluate-eligibility returns eligibility evaluation result")
    void shouldEvaluateEligibility() {
        EvaluateReferralAwardEligibilityRequest req = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .build();

        ReferralAwardEligibilityResultDto resultDto = ReferralAwardEligibilityResultDto.builder()
                .referralSubmissionId(100L)
                .eligibilityStatus(CreditAwardEligibilityStatus.ELIGIBLE)
                .eligible(true)
                .creditQuantity(new BigDecimal("500.00"))
                .build();

        when(awardIssuanceService.evaluateEligibility(req, authentication)).thenReturn(resultDto);

        ResponseEntity<ApiResponse<ReferralAwardEligibilityResultDto>> response =
                controller.evaluateEligibility(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().isEligible()).isTrue();
        assertThat(response.getBody().getData().getCreditQuantity()).isEqualByComparingTo("500.00");
    }

    @Test
    @DisplayName("POST /issue creates new award with 201 CREATED")
    void shouldIssueCreditAwardSuccessfully() {
        IssueCreditAwardWorkflowRequest req = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-CTRL-ISSUE-1")
                .build();

        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-CTRL-001")
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .ledgerTransactionReference("CTX-CTRL-001")
                .idempotentReplay(false)
                .build();

        when(awardIssuanceService.issueCreditAward(req, authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.issueCreditAward(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getCreditAwardReference()).isEqualTo("RCA-CTRL-001");
    }

    @Test
    @DisplayName("POST /issue returns 200 OK for idempotent replay")
    void shouldReturnOkForIdempotentReplay() {
        IssueCreditAwardWorkflowRequest req = IssueCreditAwardWorkflowRequest.builder()
                .referralSubmissionId(100L)
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .idempotencyKey("IDEM-CTRL-REPEAT-1")
                .build();

        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-CTRL-001")
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .idempotentReplay(true)
                .build();

        when(awardIssuanceService.issueCreditAward(req, authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.issueCreditAward(req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().isIdempotentReplay()).isTrue();
    }

    @Test
    @DisplayName("POST /{creditAwardReference}/approve approves pending award")
    void shouldApproveCreditAward() {
        ApproveCreditAwardRequest req = ApproveCreditAwardRequest.builder()
                .idempotencyKey("IDEM-CTRL-APP-1")
                .approvalNotes("Approved by owner")
                .build();

        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-PENDING-001")
                .approvalStatus(CreditRewardApprovalStatus.APPROVED)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .ledgerTransactionReference("CTX-APP-001")
                .build();

        when(awardIssuanceService.approveCreditAward("RCA-PENDING-001", req, authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.approveCreditAward("RCA-PENDING-001", req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getApprovalStatus()).isEqualTo(CreditRewardApprovalStatus.APPROVED);
    }

    @Test
    @DisplayName("POST /{creditAwardReference}/reject rejects pending award")
    void shouldRejectCreditAward() {
        RejectCreditAwardRequest req = RejectCreditAwardRequest.builder()
                .rejectionReason("Ineligible role")
                .idempotencyKey("IDEM-CTRL-REJ-1")
                .build();

        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-PENDING-001")
                .approvalStatus(CreditRewardApprovalStatus.REJECTED)
                .issuanceStatus(CreditAwardIssuanceStatus.REJECTED)
                .rejectionReason("Ineligible role")
                .build();

        when(awardIssuanceService.rejectCreditAward("RCA-PENDING-001", req, authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.rejectCreditAward("RCA-PENDING-001", req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getApprovalStatus()).isEqualTo(CreditRewardApprovalStatus.REJECTED);
    }

    @Test
    @DisplayName("POST /{creditAwardReference}/re-evaluate triggers re-evaluation")
    void shouldReEvaluateCreditAward() {
        ReEvaluateCreditAwardRequest req = ReEvaluateCreditAwardRequest.builder()
                .idempotencyKey("IDEM-CTRL-REEVAL-1")
                .build();

        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-PENDING-001")
                .eligibilityStatus(CreditAwardEligibilityStatus.ELIGIBLE)
                .build();

        when(awardIssuanceService.reEvaluateCreditAward("RCA-PENDING-001", req, authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.reEvaluateCreditAward("RCA-PENDING-001", req, authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getEligibilityStatus()).isEqualTo(CreditAwardEligibilityStatus.ELIGIBLE);
    }

    @Test
    @DisplayName("GET /{creditAwardReference} returns award detail")
    void shouldGetCreditAward() {
        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-GET-001")
                .creditQuantity(new BigDecimal("500.00"))
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .build();

        when(awardIssuanceService.getCreditAward("RCA-GET-001", authentication)).thenReturn(detailDto);

        ResponseEntity<ApiResponse<ReferralCreditAwardDetailDto>> response =
                controller.getCreditAward("RCA-GET-001", authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getCreditAwardReference()).isEqualTo("RCA-GET-001");
    }

    @Test
    @DisplayName("GET / returns paginated awards")
    void shouldListCreditAwards() {
        ReferralCreditAwardDetailDto detailDto = ReferralCreditAwardDetailDto.builder()
                .creditAwardReference("RCA-LIST-001")
                .build();

        Page<ReferralCreditAwardDetailDto> paged = new PageImpl<>(List.of(detailDto));
        when(awardIssuanceService.listCreditAwards(any(), any(Pageable.class), eq(authentication))).thenReturn(paged);

        ResponseEntity<ApiResponse<Page<ReferralCreditAwardDetailDto>>> response =
                controller.listCreditAwards(null, PageRequest.of(0, 20), authentication);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getContent()).hasSize(1);
    }
}

