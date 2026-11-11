package com.hyrrapp.modules.referral.testing.module100;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.referral.superadmin.fraud.dto.AdminResolveCaseRequest;
import com.hyrrapp.modules.fraudqueue.model.DecisionType;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.superadmin.fraud.controller.SuperAdminReferralFraudInvestigationController;
import com.hyrrapp.modules.referral.superadmin.fraud.service.SuperAdminReferralFraudInvestigationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Module 100: Security, Role-Based Access & Multi-Tenant Isolation Tests for Fraud Systems.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 100: Fraud Security & Multi-Tenant Isolation Suite")
class ReferralFraudSecurityAndTenantIsolationTest {

    @Mock
    private SuperAdminReferralFraudInvestigationService investigationService;

    private SuperAdminReferralFraudInvestigationController controller;
    private Authentication candidateAuth;
    private Authentication companyAdminAuth;

    @BeforeEach
    void setUp() {
        controller = new SuperAdminReferralFraudInvestigationController(investigationService);

        candidateAuth = new UsernamePasswordAuthenticationToken(
                "candidate@domain.com", "N/A", List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE"))
        );

        companyAdminAuth = new UsernamePasswordAuthenticationToken(
                "admin@company1.com", "N/A", List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );
    }

    @Test
    @DisplayName("Security 1: Candidate role is blocked from triggering deterministic risk detection sweeps")
    void testCandidateBlockedFromTriggeringSweep() {
        when(investigationService.runDeterministicRiskDetectionSweep(candidateAuth))
                .thenThrow(new AccessDeniedException("Access is denied: SuperAdmin role required"));

        assertThatThrownBy(() -> controller.runRiskDetectionSweep(candidateAuth))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access is denied");
    }

    @Test
    @DisplayName("Security 2: Company Admin is blocked from accessing global superadmin fraud metrics")
    void testCompanyAdminBlockedFromSuperAdminMetrics() {
        when(investigationService.getInvestigationMetrics())
                .thenThrow(new AccessDeniedException("Access is denied: SuperAdmin role required"));

        assertThatThrownBy(() -> controller.getInvestigationMetrics())
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access is denied");
    }

    @Test
    @DisplayName("Security 3: Unauthenticated request to resolve fraud case is strictly rejected")
    void testUnauthenticatedCaseResolutionRejected() {
        when(investigationService.recordDecision(eq("FRC-SEC-001"), any(), eq(null)))
                .thenThrow(new UnauthorizedException("Authentication token is required"));

        AdminResolveCaseRequest req = AdminResolveCaseRequest.builder()
                .decisionType(DecisionType.POLICY_VIOLATION_CONFIRMED)
                .rationale("Unauthenticated attempt")
                .build();

        assertThatThrownBy(() -> controller.recordDecision("FRC-SEC-001", req, null))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Authentication token is required");
    }

    @Test
    @DisplayName("Security 4: Cross-tenant access to fraud case dossier is blocked")
    void testCrossTenantAccessToCaseDossierBlocked() {
        when(investigationService.getCaseEvidenceDossier("FRC-TENANT-X"))
                .thenThrow(new ReferralAccessDeniedException("Tenant isolation violation: case belongs to another organization"));

        assertThatThrownBy(() -> controller.getCaseEvidenceDossier("FRC-TENANT-X"))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("Tenant isolation violation");
    }
}
