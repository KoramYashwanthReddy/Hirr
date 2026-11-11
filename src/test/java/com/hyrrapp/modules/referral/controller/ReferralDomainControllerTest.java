package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.service.ReferralDomainValidationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReferralDomainControllerTest {

    @Mock
    private ReferralDomainValidationService domainValidationService;

    @InjectMocks
    private ReferralDomainController controller;

    @Test
    @DisplayName("Should return 200 OK with domain overview")
    void shouldReturnDomainOverview() {
        ReferralDomainOverviewDto overviewDto = ReferralDomainOverviewDto.builder()
                .domainName("Module 02 — Referral Domain Model & Business Rules Definition")
                .totalConcepts(8)
                .totalBusinessRules(24)
                .activeEnforcedRules(20)
                .financialSettlementDecoupled(true)
                .multiTenantSchemaIsolationGuaranteed(true)
                .build();

        when(domainValidationService.getDomainOverview()).thenReturn(overviewDto);

        ResponseEntity<ApiResponse<ReferralDomainOverviewDto>> response = controller.getDomainOverview();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalConcepts()).isEqualTo(8);
        assertThat(response.getBody().getData().getTotalBusinessRules()).isEqualTo(24);
    }

    @Test
    @DisplayName("Should return 200 OK with domain concepts")
    void shouldReturnDomainConcepts() {
        ReferralDomainConceptDto concept = ReferralDomainConceptDto.builder()
                .conceptId("CON-01")
                .name("Referral Program & Campaign Configuration")
                .ownership("COMPANY_ADMIN")
                .build();

        when(domainValidationService.getDomainConcepts()).thenReturn(List.of(concept));

        ResponseEntity<ApiResponse<List<ReferralDomainConceptDto>>> response = controller.getDomainConcepts();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().getFirst().getConceptId()).isEqualTo("CON-01");
    }

    @Test
    @DisplayName("Should return 200 OK with filtered business rules")
    void shouldReturnBusinessRules() {
        ReferralBusinessRuleDto rule = ReferralBusinessRuleDto.builder()
                .ruleId("REF-DOM-010")
                .ruleName("Anti-Self-Referral Restriction")
                .category(ReferralRuleCategory.REFERRAL_ELIGIBILITY)
                .enforcementLayer(RuleEnforcementLayer.ENTITY_INVARIANT)
                .status(RuleStatus.ACTIVE_ENFORCED)
                .build();

        when(domainValidationService.getBusinessRules(eq(ReferralRuleCategory.REFERRAL_ELIGIBILITY), eq(RuleEnforcementLayer.ENTITY_INVARIANT)))
                .thenReturn(List.of(rule));

        ResponseEntity<ApiResponse<List<ReferralBusinessRuleDto>>> response = controller.getBusinessRules(
                ReferralRuleCategory.REFERRAL_ELIGIBILITY, RuleEnforcementLayer.ENTITY_INVARIANT
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().getFirst().getRuleId()).isEqualTo("REF-DOM-010");
    }

    @Test
    @DisplayName("Should return 200 OK when business rule is found by ID")
    void shouldReturnBusinessRuleByIdWhenFound() {
        ReferralBusinessRuleDto rule = ReferralBusinessRuleDto.builder()
                .ruleId("REF-DOM-001")
                .ruleName("Referrer Authenticated User Invariant")
                .build();

        when(domainValidationService.getBusinessRuleById("REF-DOM-001")).thenReturn(rule);

        ResponseEntity<ApiResponse<ReferralBusinessRuleDto>> response = controller.getBusinessRuleById("REF-DOM-001");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getRuleId()).isEqualTo("REF-DOM-001");
    }

    @Test
    @DisplayName("Should return 404 NOT_FOUND when business rule does not exist")
    void shouldReturn404WhenRuleNotFound() {
        when(domainValidationService.getBusinessRuleById("REF-UNKNOWN")).thenReturn(null);

        ResponseEntity<ApiResponse<ReferralBusinessRuleDto>> response = controller.getBusinessRuleById("REF-UNKNOWN");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getMessage()).contains("not found");
    }

    @Test
    @DisplayName("Should return 200 OK with policy boundaries")
    void shouldReturnPolicyBoundaries() {
        ReferralPolicyBoundaryDto policy = ReferralPolicyBoundaryDto.builder()
                .boundaryId("POL-01")
                .name("Tenant Boundary Isolation")
                .build();

        when(domainValidationService.getPolicyBoundaries()).thenReturn(List.of(policy));

        ResponseEntity<ApiResponse<List<ReferralPolicyBoundaryDto>>> response = controller.getPolicyBoundaries();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().getFirst().getBoundaryId()).isEqualTo("POL-01");
    }

    @Test
    @DisplayName("Should return 200 OK when validating domain payload")
    void shouldValidateDomainPayload() {
        ReferralDomainValidationRequest request = ReferralDomainValidationRequest.builder()
                .companyId(100L)
                .referrerUserId(10L)
                .candidateUserId(20L)
                .jobId(500L)
                .currency("USD")
                .bountyAmount(BigDecimal.valueOf(1000))
                .build();

        ReferralDomainValidationResultDto mockResult = ReferralDomainValidationResultDto.builder()
                .valid(true)
                .referralEligibility(ReferralEligibilityStatus.ELIGIBLE)
                .rewardEligibility(RewardEligibilityStatus.PENDING_QUALIFICATION)
                .ruleViolations(Collections.emptyList())
                .evaluatedRulesCount(8)
                .financialSettlementAdvice("Domain rules satisfied.")
                .build();

        when(domainValidationService.validateReferralDomainPayload(any(ReferralDomainValidationRequest.class)))
                .thenReturn(mockResult);

        ResponseEntity<ApiResponse<ReferralDomainValidationResultDto>> response = controller.validateDomainPayload(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().isValid()).isTrue();
        assertThat(response.getBody().getData().getReferralEligibility()).isEqualTo(ReferralEligibilityStatus.ELIGIBLE);
        assertThat(response.getBody().getData().getRewardEligibility()).isEqualTo(RewardEligibilityStatus.PENDING_QUALIFICATION);
    }
}
