package com.hyrrapp.modules.support.authorization;

import com.hyrrapp.modules.support.authorization.dto.*;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.authorization.service.impl.SupportAuthorizationServiceImpl;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportAuthorizationServiceTest {

    @Mock
    private SupportIdentityService supportIdentityService;

    private SupportAuthorizationServiceImpl authorizationService;

    @BeforeEach
    void setUp() {
        authorizationService = new SupportAuthorizationServiceImpl(supportIdentityService);
        authorizationService.init();
    }

    @Test
    @DisplayName("Registry Initialization & Summary Verification")
    void testSummaryAndRegistryBasics() {
        SupportAuthorizationSummaryDto summary = authorizationService.getSummary();
        assertNotNull(summary);
        assertEquals(18, summary.getTotalPermissions());
        assertEquals(7, summary.getTotalMappedRoles());
        assertEquals("DENY_BY_DEFAULT", summary.getDefaultDecision());
        assertTrue(summary.getSupportedScopes().contains("GLOBAL"));
        assertTrue(summary.getSupportedScopes().contains("COMPANY"));

        List<PermissionDto> permissions = authorizationService.getRegisteredPermissions();
        assertEquals(18, permissions.size());

        List<RolePermissionMatrixDto> matrix = authorizationService.getRolePermissionMatrix();
        assertEquals(7, matrix.size());
    }

    @Test
    @DisplayName("Active Tier 1 Agent is Permitted to Read Tickets")
    void testActiveAgentPermittedTicketRead() {
        SupportRoleAssignmentDto activeAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-01")
                .userId(101L)
                .userEmail("agent101@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(activeAgent));

        boolean canRead = authorizationService.hasPermission(101L, "support.ticket.read");
        assertTrue(canRead, "Active Tier 1 support agent must be authorized to read tickets");
    }

    @Test
    @DisplayName("Active Tier 1 Agent is Denied Critical Identity Management Permissions")
    void testActiveAgentDeniedIdentityManage() {
        SupportRoleAssignmentDto activeAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-01")
                .userId(101L)
                .userEmail("agent101@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(activeAgent));

        boolean canManageIdentity = authorizationService.hasPermission(101L, "support.identity.manage");
        assertFalse(canManageIdentity, "Tier 1 agent must not have permission to manage support identity roles");
    }

    @Test
    @DisplayName("Suspended Support Role Assignment Fails Closed with Immediate Access Denial")
    void testSuspendedAssignmentDeniedAccess() {
        SupportRoleAssignmentDto suspendedAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-02")
                .userId(102L)
                .userEmail("suspended@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .status("SUSPENDED")
                .suspensionReason("Pending security review")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(suspendedAgent));

        boolean canRead = authorizationService.hasPermission(102L, "support.ticket.read");
        assertFalse(canRead, "Suspended agent must immediately be denied access");

        AuthorizationDecision decision = authorizationService.evaluate(102L, "support.ticket.read", "GLOBAL", null, "TICKET", "TCK-1", "127.0.0.1");
        assertFalse(decision.isAllowed());
        assertTrue(decision.getDenialReason().contains("ASSIGNMENT_SUSPENDED"));
    }

    @Test
    @DisplayName("Revoked Support Role Assignment Permanently Denied Access")
    void testRevokedAssignmentDeniedAccess() {
        SupportRoleAssignmentDto revokedAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-03")
                .userId(103L)
                .userEmail("revoked@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .status("REVOKED")
                .revocationReason("Offboarded")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(revokedAgent));

        boolean canRead = authorizationService.hasPermission(103L, "support.ticket.read");
        assertFalse(canRead, "Revoked agent must be denied access permanently");
    }

    @Test
    @DisplayName("Company Scope Boundary Prevents Cross-Tenant IDOR Ticket Access")
    void testCompanyScopeBoundaryEnforced() {
        SupportRoleAssignmentDto companyScopedAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-04")
                .userId(104L)
                .userEmail("acme.agent@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("COMPANY")
                .scopeId("COMP-ACME-CORP")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(companyScopedAgent));

        // Permitted on own company tickets
        boolean ownCompany = authorizationService.hasPermission(104L, "support.ticket.read", "COMPANY", "COMP-ACME-CORP");
        assertTrue(ownCompany, "Agent should access tickets belonging to their assigned company");

        // Denied on foreign company tickets
        boolean foreignCompany = authorizationService.hasPermission(104L, "support.ticket.read", "COMPANY", "COMP-FOREIGN-TECH");
        assertFalse(foreignCompany, "Agent must not access tickets belonging to a foreign company");
    }

    @Test
    @DisplayName("Unknown Permission Fails Closed (Deny by Default)")
    void testUnknownPermissionFailsClosed() {
        boolean unknownPerm = authorizationService.hasPermission(101L, "support.unregistered.hack");
        assertFalse(unknownPerm, "Unknown permission must fail closed");

        AuthorizationDecision decision = authorizationService.evaluate(101L, "support.unregistered.hack", "GLOBAL", null, null, null, null);
        assertFalse(decision.isAllowed());
        assertTrue(decision.getDenialReason().contains("UNKNOWN_PERMISSION"));
    }

    @Test
    @DisplayName("Policy Simulation Evaluates Decisions and Returns Rule Guarantees")
    void testPolicySimulationPermittedAndDeniedScenarios() {
        // 1. Simulation of authorized scenario
        AuthorizationSimulationRequest allowedReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_MANAGER")
                .requestedPermission("support.ticket.assign")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult allowedRes = authorizationService.simulate(allowedReq);
        assertTrue(allowedRes.isAllowed());
        assertEquals("PERMITTED", allowedRes.getDecision());
        assertFalse(allowedRes.getAppliedRules().isEmpty());
        assertFalse(allowedRes.getSecurityGuarantees().isEmpty());

        // 2. Simulation of unauthorized scenario
        AuthorizationSimulationRequest deniedReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_AGENT")
                .requestedPermission("support.identity.manage")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult deniedRes = authorizationService.simulate(deniedReq);
        assertFalse(deniedRes.isAllowed());
        assertEquals("DENIED", deniedRes.getDecision());

        // 3. Simulation of tenant scope mismatch
        AuthorizationSimulationRequest scopeMismatchReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_AGENT")
                .requestedPermission("support.ticket.read")
                .scopeType("COMPANY")
                .scopeId("COMP-A")
                .resourceCompanyId("COMP-B")
                .build();

        AuthorizationSimulationResult mismatchRes = authorizationService.simulate(scopeMismatchReq);
        assertFalse(mismatchRes.isAllowed());
        assertTrue(mismatchRes.getReason().contains("Tenant scope boundary violation"));
    }

    @Test
    @DisplayName("Enforce Throws AccessDeniedException When Access Denied")
    void testEnforceThrowsAccessDeniedException() {
        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of());

        assertThrows(AccessDeniedException.class, () ->
                authorizationService.enforce(999L, "support.ticket.read", "GLOBAL", null)
        );
    }

    @Test
    @DisplayName("Decision Caching and User Eviction Invalidation")
    void testDecisionCacheAndInvalidation() {
        SupportRoleAssignmentDto activeAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEST-05")
                .userId(105L)
                .userEmail("cached.agent@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(activeAgent));

        // First call evaluates & caches
        boolean firstCall = authorizationService.hasPermission(105L, "support.ticket.read");
        assertTrue(firstCall);

        // Invalidate user cache
        authorizationService.invalidateUserCache(105L);

        // Subsequent call re-queries authoritative service
        boolean secondCall = authorizationService.hasPermission(105L, "support.ticket.read");
        assertTrue(secondCall);
    }
}

