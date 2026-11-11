package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.model.FeatureRedemptionContractSpec;
import com.hyrrapp.modules.referral.credits.service.HirrCreditsDomainRuleService;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HirrCreditsDomainControllerTest {

    @Mock
    private HirrCreditsDomainRuleService creditsDomainRuleService;

    @InjectMocks
    private HirrCreditsDomainController controller;

    @Test
    @DisplayName("GET /overview returns Module 56 domain overview")
    void shouldGetOverview() {
        HirrCreditsDomainOverviewDto dto = HirrCreditsDomainOverviewDto.builder()
                .moduleNumber(56)
                .monetaryEquivalenceForbidden(true)
                .cashWithdrawalsForbidden(true)
                .build();
        when(creditsDomainRuleService.getCreditsDomainOverview()).thenReturn(dto);

        ResponseEntity<ApiResponse<HirrCreditsDomainOverviewDto>> response = controller.getOverview();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getModuleNumber()).isEqualTo(56);
    }

    @Test
    @DisplayName("GET /redemption-contracts returns feature redemption contract specs")
    void shouldGetRedemptionContracts() {
        FeatureRedemptionContractSpec spec = FeatureRedemptionContractSpec.builder()
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .defaultCreditsRequired(new BigDecimal("100.00"))
                .build();
        when(creditsDomainRuleService.getFeatureRedemptionContracts()).thenReturn(List.of(spec));

        ResponseEntity<ApiResponse<List<FeatureRedemptionContractSpec>>> response = controller.getRedemptionContracts();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("POST /reward-policies creates a new versioned credit reward policy")
    void shouldCreateRewardPolicy() {
        Authentication auth = mock(Authentication.class);
        CreateCreditRewardPolicyRequest req = CreateCreditRewardPolicyRequest.builder()
                .companyId(100L)
                .policyCode("ENG_CREDITS")
                .policyName("Engineering Credits")
                .baseCreditQuantity(new BigDecimal("1000.00"))
                .build();
        CreditRewardPolicyDto created = CreditRewardPolicyDto.builder()
                .id(10L)
                .companyId(100L)
                .policyCode("ENG_CREDITS")
                .policyVersion(1)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .status(CreditPolicyStatus.ACTIVE)
                .build();

        when(creditsDomainRuleService.createOrVersionRewardPolicy(eq(req), eq(auth))).thenReturn(created);

        ResponseEntity<ApiResponse<CreditRewardPolicyDto>> response = controller.createRewardPolicy(req, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getData().getPolicyCode()).isEqualTo("ENG_CREDITS");
    }

    @Test
    @DisplayName("POST /pricing-policies creates a new versioned feature redemption pricing policy")
    void shouldCreatePricingPolicy() {
        Authentication auth = mock(Authentication.class);
        CreateCreditPricingPolicyRequest req = CreateCreditPricingPolicyRequest.builder()
                .policyCode("PRICE_RESUME_10")
                .featureType(RedeemableFeatureType.RESUME_PARSING_QUOTA)
                .featureCode("RESUME_PARSING_PACK_10")
                .featureName("Resume Pack 10")
                .creditsRequired(new BigDecimal("100.00"))
                .build();
        CreditRedemptionPricingPolicyDto created = CreditRedemptionPricingPolicyDto.builder()
                .id(20L)
                .policyCode("PRICE_RESUME_10")
                .policyVersion(1)
                .creditsRequired(new BigDecimal("100.00"))
                .status(CreditPolicyStatus.ACTIVE)
                .build();

        when(creditsDomainRuleService.createOrVersionPricingPolicy(eq(req), eq(auth))).thenReturn(created);

        ResponseEntity<ApiResponse<CreditRedemptionPricingPolicyDto>> response = controller.createPricingPolicy(req, auth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().getData().getCreditsRequired()).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("POST /evaluate-eligibility, /validate-transaction, /evaluate-redemption, and /evaluate-reversal return domain decisions")
    void shouldEvaluateEligibilityTransactionRedemptionAndReversal() {
        Authentication auth = mock(Authentication.class);

        CreditRewardEligibilityDecisionDto eligDto = CreditRewardEligibilityDecisionDto.builder()
                .eligible(true)
                .recommendedState(CreditRewardLifecycleState.AVAILABLE)
                .approvedCreditQuantity(new BigDecimal("1000.00"))
                .build();
        when(creditsDomainRuleService.evaluateRewardEligibility(any(), eq(auth))).thenReturn(eligDto);

        ResponseEntity<ApiResponse<CreditRewardEligibilityDecisionDto>> eligResp =
                controller.evaluateRewardEligibility(new EvaluateCreditRewardEligibilityRequest(), auth);
        assertThat(eligResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(eligResp.getBody().getData().isEligible()).isTrue();

        CreditTransactionValidationResultDto txDto = CreditTransactionValidationResultDto.builder()
                .valid(true)
                .normalizedCreditQuantity(new BigDecimal("500.00"))
                .build();
        when(creditsDomainRuleService.validateCreditTransaction(any(), eq(auth))).thenReturn(txDto);

        ResponseEntity<ApiResponse<CreditTransactionValidationResultDto>> txResp =
                controller.validateCreditTransaction(new ValidateCreditTransactionRequest(), auth);
        assertThat(txResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(txResp.getBody().getData().isValid()).isTrue();

        CreditRedemptionEvaluationDto redDto = CreditRedemptionEvaluationDto.builder()
                .approved(true)
                .reservationState(CreditReservationState.CONSUMED)
                .build();
        when(creditsDomainRuleService.evaluateRedemptionRules(any(), eq(auth))).thenReturn(redDto);

        ResponseEntity<ApiResponse<CreditRedemptionEvaluationDto>> redResp =
                controller.evaluateRedemption(new EvaluateCreditRedemptionRequest(), auth);
        assertThat(redResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(redResp.getBody().getData().isApproved()).isTrue();

        CreditReversalDecisionDto revDto = CreditReversalDecisionDto.builder()
                .disposition(CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS)
                .nextRewardState(CreditRewardLifecycleState.REVERSED)
                .build();
        when(creditsDomainRuleService.evaluateReversalAndCompensation(any(), eq(auth))).thenReturn(revDto);

        ResponseEntity<ApiResponse<CreditReversalDecisionDto>> revResp =
                controller.evaluateReversal(new EvaluateCreditReversalRequest(), auth);
        assertThat(revResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(revResp.getBody().getData().getDisposition()).isEqualTo(CreditReversalDisposition.REVERSE_AVAILABLE_CREDITS);
    }
}

