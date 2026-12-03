package com.hyrrapp.common.contract.effectivepermission;

import com.hyrrapp.common.contract.accessassignment.PermissionGrantEntity;
import com.hyrrapp.common.contract.accessassignment.PermissionGrantRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentEntity;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.rolehierarchy.RoleHierarchyService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyRolePermissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;

import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentSource;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.AssignmentStatus;
import com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.GrantEffect;
import static com.hyrrapp.common.contract.effectivepermission.EffectivePermissionModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EffectivePermissionServiceTest {
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository members;
    @Mock private CompanyRolePermissionRepository companyRolePermissions;
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private PermissionRegistryService permissionRegistry;
    @Mock private PermissionIdentifierNormalizer normalizer;
    @Mock private RoleHierarchyService hierarchy;
    @Mock private TenantAuthorizationService tenantAuthorization;
    private EffectivePermissionService service;
    private UserPrincipal actor;
    private PermissionRegistryModels.PermissionDefinition permission;

    @BeforeEach
    void setUp() {
        service = new EffectivePermissionService(users, members, companyRolePermissions, roleAssignments, permissionGrants,
                permissionRegistry, normalizer, hierarchy, tenantAuthorization);
        actor = UserPrincipal.builder().id(7L).email("admin@example.test").role(Role.ADMIN).enabled(true).build();
    }

    private void eligibleSubject() {
        when(users.findById(7L)).thenReturn(Optional.of(User.builder().id(7L).email("admin@example.test").enabled(true).active(true).deleted(false).role(Role.ADMIN).build()));
        when(permissionRegistry.validate(anyString())).thenReturn(new PermissionRegistryModels.ValidationResult(true, "security.audit.read", List.of(), List.of()));
        when(normalizer.normalize(anyString())).thenAnswer(invocation -> invocation.getArgument(0, String.class).toLowerCase());
        permission = new PermissionRegistryModels.PermissionDefinition("permission:security.audit.read", "security.audit.read", "security", "audit", "read", "SECURITY", "test",
                PermissionRegistryModels.SourceType.VERIFIED_PERMISSION, List.of(PermissionRegistryModels.ScopeType.PLATFORM),
                List.of(PermissionRegistryModels.PrincipalType.HUMAN), PermissionRegistryModels.Sensitivity.PROTECTED,
                false, false, PermissionRegistryModels.Status.DISCOVERED_UNVERIFIED, "test");
        when(permissionRegistry.definitions()).thenReturn(List.of(permission));
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of());
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of());
    }

    @Test
    void unverifiedPermissionCannotBecomeProductionAllow() {
        eligibleSubject();
        Decision decision = service.evaluate(request(false), actor);

        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.outcome());
        assertEquals("PERMISSION_NOT_ACTIVE", decision.reasonCode());
    }

    @Test
    void existingExplicitDenyWinsOverCandidateAllow() {
        eligibleSubject();
        PermissionGrantEntity deny = PermissionGrantEntity.builder().id(44L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(java.time.Instant.EPOCH)
                .source(AssignmentSource.ADMINISTRATIVE).effect(GrantEffect.DENY).status(AssignmentStatus.ACTIVE).build();
        PermissionGrantEntity allow = PermissionGrantEntity.builder().id(45L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(java.time.Instant.EPOCH).effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(allow, deny));

        Decision decision = service.evaluate(request(false), actor);

        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.outcome());
        assertEquals("EXPLICIT_DENY", decision.reasonCode());
        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.candidateOutcome());
    }

    @Test
    void clientDecisionIsNotTrustedComparisonEvidence() {
        eligibleSubject();
        Decision decision = service.evaluate(request(true), actor);

        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.outcome());
        assertNull(decision.discrepancyDetected());
    }

    @Test
    void unauthorizedSubjectCannotDiscoverWhetherPrincipalExists() {
        UserPrincipal stranger = UserPrincipal.builder().id(8L).role(Role.USER).enabled(true).build();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.resolve(request(null), stranger));
        verifyNoInteractions(users, members, permissionRegistry, roleAssignments, permissionGrants);
    }

    @Test
    void lockedActorCannotResolveOwnPermissions() {
        UserPrincipal locked = UserPrincipal.builder().id(7L).role(Role.ADMIN).enabled(true).accountNonLocked(false).build();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.resolve(request(null), locked));
        verifyNoInteractions(users, members, permissionRegistry, roleAssignments, permissionGrants);
    }

    @Test
    void registeredPermissionAndAllowRemainDiagnosticInEveryMode() {
        eligibleSubject();
        when(permissionRegistry.definitions()).thenReturn(List.of(new PermissionRegistryModels.PermissionDefinition(
                permission.canonicalId(), permission.key(), permission.namespace(), permission.resource(), permission.action(),
                permission.owningDomain(), permission.source(), permission.sourceType(), permission.scopes(), permission.principals(),
                permission.sensitivity(), true, true, PermissionRegistryModels.Status.REGISTERED, permission.provenance())));
        PermissionGrantEntity allow = PermissionGrantEntity.builder().id(45L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(java.time.Instant.EPOCH).source(AssignmentSource.ADMINISTRATIVE)
                .effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(allow));
        for (EvaluationMode mode : EvaluationMode.values()) {
            AuthorizationRequest input = new AuthorizationRequest("req-1", 7L, null, "security.audit.read", ScopeType.PLATFORM,
                    null, "audit", "audit-1", "corr-1", mode, true, CanonicalSecurityContracts.CURRENT_VERSION);
            Decision decision = service.evaluate(input, actor);
            assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.outcome());
            assertEquals(CanonicalSecurityContracts.DecisionOutcome.ALLOW, decision.candidateOutcome());
            assertEquals("DIAGNOSTIC_ONLY", decision.reasonCode());
            assertNull(decision.discrepancyDetected());
        }
    }

    @Test
    void malformedAssignmentMakesResolutionIncompleteEvenWithValidAllow() {
        eligibleSubject();
        PermissionGrantEntity allow = PermissionGrantEntity.builder().id(45L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(java.time.Instant.EPOCH).effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        PermissionGrantEntity malformedDeny = PermissionGrantEntity.builder().id(46L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effect(GrantEffect.DENY).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(allow, malformedDeny));
        Decision decision = service.evaluate(request(null), actor);
        assertEquals(ResolutionStatus.PARTIAL, decision.resolutionStatus());
        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.outcome());
        assertEquals(CanonicalSecurityContracts.DecisionOutcome.DENY, decision.candidateOutcome());
        assertEquals("RESOLUTION_INCOMPLETE", decision.reasonCode());
    }

    @Test
    void expiredDirectGrantDoesNotContributeToResolution() {
        eligibleSubject();
        PermissionGrantEntity expired = PermissionGrantEntity.builder().id(45L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(Instant.EPOCH).expiresAt(Instant.now().minusSeconds(1))
                .effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(expired));

        Resolution resolution = service.resolve(request(null), actor);

        assertTrue(resolution.allows().isEmpty());
        assertEquals(ResolutionStatus.RESOLVED, resolution.status());
    }

    @Test
    void malformedGrantIntervalCannotProduceAnAllow() {
        eligibleSubject();
        PermissionGrantEntity malformed = PermissionGrantEntity.builder().id(46L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(Instant.EPOCH).expiresAt(Instant.EPOCH)
                .effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(malformed));

        Resolution resolution = service.resolve(request(null), actor);

        assertTrue(resolution.allows().isEmpty());
        assertEquals(ResolutionStatus.PARTIAL, resolution.status());
    }

    @Test
    void malformedRoleIntervalMakesResolutionIncomplete() {
        eligibleSubject();
        RoleAssignmentEntity malformed = RoleAssignmentEntity.builder().id(50L).principalId(7L)
                .canonicalRole("CORE_SYSTEM:ADMIN")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(Instant.EPOCH).expiresAt(Instant.EPOCH).status(AssignmentStatus.ACTIVE).build();
        when(roleAssignments.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(malformed));

        Resolution resolution = service.resolve(request(null), actor);

        assertEquals(ResolutionStatus.PARTIAL, resolution.status());
        assertTrue(resolution.failures().contains("INVALID_ASSIGNMENT_STATE"));
    }

    @Test
    void activeProjectionStopsContributingAtExactExpirationWithoutScheduler() {
        eligibleSubject();
        Instant end = Instant.parse("2026-01-01T00:00:00Z");
        PermissionGrantEntity grant = PermissionGrantEntity.builder().id(51L).principalId(7L)
                .canonicalPermission("permission:security.audit.read")
                .scopeType(com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.ScopeType.PLATFORM)
                .effectiveAt(end.minusSeconds(60)).expiresAt(end)
                .effect(GrantEffect.ALLOW).status(AssignmentStatus.ACTIVE).build();
        when(permissionGrants.findByPrincipalIdOrderByIdAsc(7L)).thenReturn(List.of(grant));
        service = new EffectivePermissionService(users, members, companyRolePermissions, roleAssignments,
                permissionGrants, permissionRegistry, normalizer, hierarchy, tenantAuthorization,
                Clock.fixed(end.minusNanos(1), ZoneOffset.UTC));
        assertEquals(1, service.resolve(request(null), actor).allows().size());
        service = new EffectivePermissionService(users, members, companyRolePermissions, roleAssignments,
                permissionGrants, permissionRegistry, normalizer, hierarchy, tenantAuthorization,
                Clock.fixed(end, ZoneOffset.UTC));
        assertTrue(service.resolve(request(null), actor).allows().isEmpty());
    }

    private AuthorizationRequest request(Boolean existingDecision) {
        return new AuthorizationRequest("req-1", 7L, null, "security.audit.read", ScopeType.PLATFORM, null,
                "audit", "audit-1", "corr-1", EvaluationMode.SHADOW_EVALUATION, existingDecision, CanonicalSecurityContracts.CURRENT_VERSION);
    }
}
