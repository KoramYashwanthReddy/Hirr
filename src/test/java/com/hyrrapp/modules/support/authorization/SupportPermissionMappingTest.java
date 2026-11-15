package com.hyrrapp.modules.support.authorization;

import com.hyrrapp.modules.support.authorization.dto.AuthorizationDecision;
import com.hyrrapp.modules.support.authorization.dto.AuthorizationSimulationRequest;
import com.hyrrapp.modules.support.authorization.dto.AuthorizationSimulationResult;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import com.hyrrapp.modules.support.authorization.entity.SupportRolePermissionRegistry;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.authorization.service.impl.SupportAuthorizationServiceImpl;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.entity.SupportRole;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SRUI-08: Fine-Grained Support Permissions & Role-to-Permission Mapping Test")
class SupportPermissionMappingTest {

    @Mock
    private SupportIdentityService supportIdentityService;

    private SupportAuthorizationService authorizationService;

    @BeforeEach
    void setUp() {
        authorizationService = new SupportAuthorizationServiceImpl(supportIdentityService);
        ((SupportAuthorizationServiceImpl) authorizationService).init();
    }

    @Test
    @DisplayName("Catalog: All 29 Canonical Permissions Conform to support.<domain>.<action> Naming Convention")
    void testPermissionCatalogNamingAndProperties() {
        SupportPermission[] allPermissions = SupportPermission.values();
        assertEquals(29, allPermissions.length, "Catalog must define exactly 29 canonical support permissions");

        for (SupportPermission perm : allPermissions) {
            String id = perm.getPermissionId();
            assertNotNull(id, "Permission id must not be null");
            assertTrue(id.startsWith("support."), "Permission id must begin with 'support.': " + id);
            assertEquals(3, id.split("\\.").length, "Permission id must follow 3-token convention support.<domain>.<action>: " + id);

            assertNotNull(perm.getDomain(), "Domain must be present");
            assertNotNull(perm.getAction(), "Action must be present");
            assertNotNull(perm.getDisplayName(), "DisplayName must be present");
            assertNotNull(perm.getDescription(), "Description must be present");
            assertNotNull(perm.getSensitivity(), "Sensitivity must be present");
            assertFalse(perm.getSupportedScopes().isEmpty(), "Supported scopes must not be empty");

            // Verify lookup helpers
            Optional<SupportPermission> resolved = SupportPermission.fromPermissionId(id);
            assertTrue(resolved.isPresent(), "Lookup by permissionId must succeed: " + id);
            assertEquals(perm, resolved.get());

            assertTrue(SupportPermission.isValidPermissionId(id));
            assertTrue(SupportPermission.isValidPermissionId(id.toUpperCase(Locale.ROOT)));
        }

        // Invalid permission lookups
        assertFalse(SupportPermission.isValidPermissionId(null));
        assertFalse(SupportPermission.isValidPermissionId(""));
        assertFalse(SupportPermission.isValidPermissionId("support.unregistered.exploit"));
        assertTrue(SupportPermission.fromPermissionId(null).isEmpty());
        assertTrue(SupportPermission.fromPermissionId("invalid.perm").isEmpty());
    }

    @Test
    @DisplayName("Registry: Exact Role-to-Permission Cardinality for All 5 Canonical Roles")
    void testRolePermissionCardinality() {
        Set<SupportPermission> agentPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_AGENT);
        assertEquals(15, agentPerms.size(), "SUPPORT_AGENT must possess exactly 15 operational permissions");

        Set<SupportPermission> specialistPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_SPECIALIST);
        assertEquals(19, specialistPerms.size(), "SUPPORT_SPECIALIST must possess exactly 19 technical escalation permissions");

        Set<SupportPermission> managerPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_MANAGER);
        assertEquals(26, managerPerms.size(), "SUPPORT_MANAGER must possess exactly 26 management permissions");

        Set<SupportPermission> adminPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_ADMIN);
        assertEquals(29, adminPerms.size(), "SUPPORT_ADMIN must possess all 29 support permissions");

        Set<SupportPermission> auditorPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_AUDITOR);
        assertEquals(11, auditorPerms.size(), "SUPPORT_AUDITOR must possess exactly 11 read-only compliance permissions");

        // Platform roles
        assertEquals(29, SupportRolePermissionRegistry.getPermissionsForRole("ADMIN").size());
        assertEquals(29, SupportRolePermissionRegistry.getPermissionsForRole("ROLE_ADMIN").size());
        assertEquals(29, SupportRolePermissionRegistry.getPermissionsForRole("SUPER_ADMIN").size());
        assertEquals(29, SupportRolePermissionRegistry.getPermissionsForRole("ROLE_SUPER_ADMIN").size());

        // Unknown role returns empty
        assertTrue(SupportRolePermissionRegistry.getPermissionsForRole((SupportRole) null).isEmpty());
        assertTrue(SupportRolePermissionRegistry.getPermissionsForRole("UNKNOWN_ROLE").isEmpty());
    }

    @Test
    @DisplayName("Hierarchy: Specialist Inherits Agent, Manager Inherits Specialist, Admin Inherits All")
    void testRoleHierarchyInheritance() {
        Set<SupportPermission> agentPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_AGENT);
        Set<SupportPermission> specialistPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_SPECIALIST);
        Set<SupportPermission> managerPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_MANAGER);
        Set<SupportPermission> adminPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_ADMIN);

        // Specialist strictly contains all Agent permissions
        assertTrue(specialistPerms.containsAll(agentPerms), "Specialist must inherit all Agent permissions");

        // Manager strictly contains all Specialist permissions
        assertTrue(managerPerms.containsAll(specialistPerms), "Manager must inherit all Specialist permissions");

        // Admin strictly contains all Manager permissions
        assertTrue(adminPerms.containsAll(managerPerms), "Admin must inherit all Manager permissions");

        // Differential verification
        Set<SupportPermission> specialistDelta = new HashSet<>(specialistPerms);
        specialistDelta.removeAll(agentPerms);
        assertEquals(Set.of(
                SupportPermission.TICKET_ESCALATE,
                SupportPermission.ATTACHMENT_RESCAN,
                SupportPermission.EVIDENCE_READ,
                SupportPermission.AUDIT_READ
        ), specialistDelta, "Specialist delta must match exactly 4 technical permissions");

        Set<SupportPermission> managerDelta = new HashSet<>(managerPerms);
        managerDelta.removeAll(specialistPerms);
        assertEquals(Set.of(
                SupportPermission.TICKET_CLOSE,
                SupportPermission.TICKET_ASSIGN,
                SupportPermission.WORKLOAD_READ,
                SupportPermission.WORKLOAD_MANAGE,
                SupportPermission.RETENTION_MANAGE,
                SupportPermission.IDENTITY_READ,
                SupportPermission.AUTHORIZATION_READ
        ), managerDelta, "Manager delta must match exactly 7 operational management permissions");

        Set<SupportPermission> adminDelta = new HashSet<>(adminPerms);
        adminDelta.removeAll(managerPerms);
        assertEquals(Set.of(
                SupportPermission.QUEUE_MANAGE,
                SupportPermission.IDENTITY_MANAGE,
                SupportPermission.AUTHORIZATION_MANAGE
        ), adminDelta, "Admin delta must match exactly 3 administrative governance permissions");
    }

    @Test
    @DisplayName("Auditor Boundary: Strictly ZERO Mutation Permissions (100% Read-Only)")
    void testAuditorStrictReadOnlyBoundary() {
        Set<SupportPermission> auditorPerms = SupportRolePermissionRegistry.getPermissionsForRole(SupportRole.SUPPORT_AUDITOR);

        for (SupportPermission perm : auditorPerms) {
            assertFalse(perm.isMutation(), "Auditor permission must not be a mutation: " + perm.getPermissionId());
            assertEquals("READ", perm.getAction(), "Auditor permission action must be READ: " + perm.getPermissionId());
        }

        // Specifically assert that Auditor CANNOT perform any lifecycle mutations
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_CREATE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_UPDATE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_CLOSE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_ESCALATE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_REOPEN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_SELF_ASSIGN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.TICKET_ASSIGN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.CONVERSATION_REPLY));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.INTERNAL_NOTE_CREATE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.ATTACHMENT_UPLOAD));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.ATTACHMENT_RESCAN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.QUEUE_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.WORKLOAD_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.RETENTION_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.IDENTITY_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AUDITOR, SupportPermission.AUTHORIZATION_MANAGE));
    }

    @Test
    @DisplayName("Least Privilege: Strict Negative Authorization Boundaries Across Roles")
    void testNegativeAuthorizationBoundaries() {
        // 1. Frontline Agent CANNOT close, reassign, or escalate tickets
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.TICKET_CLOSE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.TICKET_ASSIGN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.TICKET_ESCALATE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.QUEUE_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.WORKLOAD_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.IDENTITY_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.AUTHORIZATION_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_AGENT, SupportPermission.AUDIT_READ));

        // 2. Technical Specialist CANNOT close, reassign, or reconfigure queues
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.TICKET_CLOSE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.TICKET_ASSIGN));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.QUEUE_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.WORKLOAD_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.IDENTITY_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_SPECIALIST, SupportPermission.AUTHORIZATION_MANAGE));

        // 3. Manager CANNOT manage queues, support identity grants, or authorization policies (Admin only)
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_MANAGER, SupportPermission.QUEUE_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_MANAGER, SupportPermission.IDENTITY_MANAGE));
        assertFalse(SupportRolePermissionRegistry.roleHasPermission(SupportRole.SUPPORT_MANAGER, SupportPermission.AUTHORIZATION_MANAGE));
    }

    @Test
    @DisplayName("Service Integration: Evaluates Both Canonical and Baseline Permissions with Type Safety")
    void testServiceIntegrationWithCanonicalPermissions() {
        SupportRoleAssignmentDto specialist = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-SPEC-01")
                .userId(201L)
                .userEmail("specialist201@hyrrapp.com")
                .supportRole("SUPPORT_SPECIALIST")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(specialist));

        // 1. Authorized via SupportPermission enum
        assertTrue(authorizationService.hasPermission(201L, SupportPermission.TICKET_ESCALATE));
        assertTrue(authorizationService.hasPermission(201L, SupportPermission.ATTACHMENT_RESCAN));
        assertTrue(authorizationService.hasPermission(201L, SupportPermission.EVIDENCE_READ));
        assertTrue(authorizationService.hasPermission(201L, SupportPermission.AUDIT_READ));

        // 2. Denied via SupportPermission enum
        assertFalse(authorizationService.hasPermission(201L, SupportPermission.TICKET_CLOSE));
        assertFalse(authorizationService.hasPermission(201L, SupportPermission.QUEUE_MANAGE));
        assertFalse(authorizationService.hasPermission(201L, SupportPermission.IDENTITY_MANAGE));

        // 3. String-based ID integration
        assertTrue(authorizationService.hasPermission(201L, "support.ticket.escalate"));
        assertFalse(authorizationService.hasPermission(201L, "support.ticket.close"));
    }

    @Test
    @DisplayName("Service Integration: Team Scope Type Authorization Enforcement")
    void testTeamScopeEnforcement() {
        SupportRoleAssignmentDto teamAgent = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-TEAM-01")
                .userId(301L)
                .userEmail("teamagent@hyrrapp.com")
                .supportRole("SUPPORT_AGENT")
                .scopeType("TEAM")
                .scopeId("TEAM-CORE-ENG")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments(null, null, null))
                .thenReturn(List.of(teamAgent));

        // Allowed on own team
        AuthorizationDecision decisionOwnTeam = authorizationService.evaluate(
                301L, SupportPermission.TICKET_READ, "TEAM", "TEAM-CORE-ENG", "TICKET", "TCK-55", "127.0.0.1");
        assertTrue(decisionOwnTeam.isAllowed());
        assertEquals("TEAM", decisionOwnTeam.getEvaluatedScopeType());
        assertEquals("TEAM-CORE-ENG", decisionOwnTeam.getEvaluatedScopeId());

        // Denied on foreign team
        AuthorizationDecision decisionForeignTeam = authorizationService.evaluate(
                301L, SupportPermission.TICKET_READ, "TEAM", "TEAM-BILLING-ENG", "TICKET", "TCK-56", "127.0.0.1");
        assertFalse(decisionForeignTeam.isAllowed());
    }

    @Test
    @DisplayName("Simulation: Evaluates Canonical Support Permissions for Various Roles")
    void testSimulationWithCanonicalPermissions() {
        // 1. Specialist simulating ticket escalate (Permitted)
        AuthorizationSimulationRequest specReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_SPECIALIST")
                .requestedPermission("support.ticket.escalate")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult specRes = authorizationService.simulate(specReq);
        assertTrue(specRes.isAllowed());
        assertEquals("PERMITTED", specRes.getDecision());

        // 2. Agent simulating ticket close (Denied)
        AuthorizationSimulationRequest agentCloseReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_AGENT")
                .requestedPermission("support.ticket.close")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult agentCloseRes = authorizationService.simulate(agentCloseReq);
        assertFalse(agentCloseRes.isAllowed());
        assertEquals("DENIED", agentCloseRes.getDecision());

        // 3. Auditor simulating conversation reply (Denied - Auditor read-only)
        AuthorizationSimulationRequest auditorReplyReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_AUDITOR")
                .requestedPermission("support.conversation.reply")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult auditorReplyRes = authorizationService.simulate(auditorReplyReq);
        assertFalse(auditorReplyRes.isAllowed());
        assertEquals("DENIED", auditorReplyRes.getDecision());

        // 4. Unknown permission (Fails closed)
        AuthorizationSimulationRequest hackReq = AuthorizationSimulationRequest.builder()
                .supportRole("SUPPORT_ADMIN")
                .requestedPermission("support.unknown.hack")
                .scopeType("GLOBAL")
                .build();

        AuthorizationSimulationResult hackRes = authorizationService.simulate(hackReq);
        assertFalse(hackRes.isAllowed());
        assertEquals("DENIED", hackRes.getDecision());
    }

    @Test
    @DisplayName("Effective Permissions: Aggregates Canonical and Mapped Permissions Correctly")
    void testEffectivePermissionsAggregation() {
        SupportRoleAssignmentDto activeManager = SupportRoleAssignmentDto.builder()
                .assignmentId("SRA-MGR-01")
                .userId(401L)
                .userEmail("mgr401@hyrrapp.com")
                .supportRole("SUPPORT_MANAGER")
                .scopeType("GLOBAL")
                .status("ACTIVE")
                .build();

        when(supportIdentityService.getAssignments("ACTIVE", null, null))
                .thenReturn(List.of(activeManager));

        List<String> effective = authorizationService.getEffectivePermissions(401L);
        assertNotNull(effective);
        // Effective permissions must contain all 26 canonical manager permissions
        assertTrue(effective.contains("support.ticket.close"));
        assertTrue(effective.contains("support.ticket.assign"));
        assertTrue(effective.contains("support.ticket.escalate"));
        assertTrue(effective.contains("support.workload.read"));
        assertTrue(effective.contains("support.workload.manage"));
        assertTrue(effective.contains("support.retention.manage"));

        // Must NOT contain Admin-only permissions
        assertFalse(effective.contains("support.queue.manage"));
        assertFalse(effective.contains("support.identity.manage"));
        assertFalse(effective.contains("support.authorization.manage"));
    }
}

