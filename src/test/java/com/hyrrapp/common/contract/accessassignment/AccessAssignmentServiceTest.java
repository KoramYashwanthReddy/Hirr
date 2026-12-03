package com.hyrrapp.common.contract.accessassignment;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.common.contract.grantboundary.GrantAuthorityService;
import com.hyrrapp.common.processing.repository.ProcessingOutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.time.Instant;

import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccessAssignmentServiceTest {
    @Mock private RoleAssignmentRepository roleAssignments;
    @Mock private PermissionGrantRepository permissionGrants;
    @Mock private AccessAssignmentAuditRepository audit;
    @Mock private UserRepository users;
    @Mock private CompanyMemberRepository companyMembers;
    @Mock private RoleRegistryService roles;
    @Mock private PermissionRegistryService permissions;
    @Mock private GrantAuthorityService grantAuthority;
    @Mock private ProcessingOutboxEventRepository outboxEvents;
    @Mock private TenantAuthorizationService tenantAuthorization;
    private AccessAssignmentService service;
    private UserPrincipal actor;

    @BeforeEach
    void setUp() {
        service = new AccessAssignmentService(roleAssignments, permissionGrants, audit, users, companyMembers, roles, permissions, grantAuthority, outboxEvents, tenantAuthorization);
        actor = UserPrincipal.builder().id(1L).email("admin@example.test").role(Role.ADMIN).enabled(true).build();
    }

    @Test
    void unverifiedRegistryCannotActivateCompanyRoleAssignment() {
        activeTarget(2L);
        activeMembership(42L, 2L);
        doNothing().when(grantAuthority).requireAuthorized(any(), eq(actor));
        when(roles.policy()).thenReturn(new RoleRegistryService().policy());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.createRole(new CreateRoleAssignmentRequest(2L, "COMPANY:RECRUITER", ScopeType.COMPANY, 42L, null, AssignmentSource.ADMINISTRATIVE, "Temporary recruiting coverage"), actor));
        verify(tenantAuthorization).requireTenantRole(eq(42L), eq(actor), any(com.hyrrapp.modules.company.entity.CompanyRole[].class));
        verifyNoInteractions(roleAssignments, audit);
    }

    @Test
    void ordinaryActorCannotAdministerPlatformAssignments() {
        UserPrincipal ordinary = UserPrincipal.builder().id(3L).role(Role.USER).enabled(true).build();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.createRole(new CreateRoleAssignmentRequest(2L, "CORE_SYSTEM:USER", ScopeType.PLATFORM,
                        null, null, AssignmentSource.ADMINISTRATIVE, "Coverage"), ordinary));
        verifyNoInteractions(roles, users, roleAssignments, audit);
    }

    @Test
    void staleVersionCannotRevokeRole() {
        RoleAssignmentEntity assignment = RoleAssignmentEntity.builder().id(3L).scopeType(ScopeType.PLATFORM)
                .status(AssignmentStatus.ACTIVE).version(4).build();
        when(roleAssignments.findById(3L)).thenReturn(Optional.of(assignment));
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.revokeRole(3L, new RevokeRequest("Revoke", 3L), actor));
        assertEquals(AssignmentStatus.ACTIVE, assignment.getStatus());
        verify(roleAssignments, never()).save(any());
    }

    @Test
    void rejectsDirectGrantWhenPermissionRegistryIsNotActivationReady() {
        activeTarget(2L);
        activeMembership(42L, 2L);
        doNothing().when(grantAuthority).requireAuthorized(any(), eq(actor));
        when(permissions.policy()).thenReturn(new com.hyrrapp.common.contract.permission.PermissionRegistryModels.Policy(
                "1.0", "READ_ONLY", false, false, List.of(), List.of()));

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.createPermission(new CreatePermissionGrantRequest(2L, "security.audit.read", ScopeType.COMPANY, 42L, null, AssignmentSource.ADMINISTRATIVE, GrantEffect.ALLOW, "Audit access"), actor));
        verify(permissionGrants, never()).save(any());
    }

    @Test
    void companyScopedAssignmentRequiresActiveTargetMembership() {
        activeTarget(2L);
        when(companyMembers.findByCompanyIdAndUserId(42L, 2L)).thenReturn(Optional.empty());

        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.createRole(new CreateRoleAssignmentRequest(2L, "COMPANY:RECRUITER", ScopeType.COMPANY,
                        42L, null, AssignmentSource.ADMINISTRATIVE, "Coverage"), actor));

        verifyNoInteractions(roles, roleAssignments, audit);
    }

    @Test
    void unavailableGrantAuthorityPreventsAnyActiveAssignmentWrite() {
        activeTarget(2L);
        activeMembership(42L, 2L);
        doThrow(new org.springframework.security.access.AccessDeniedException("not ready"))
                .when(grantAuthority).requireAuthorized(any(), eq(actor));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.createRole(new CreateRoleAssignmentRequest(2L, "COMPANY:RECRUITER", ScopeType.COMPANY,
                        42L, null, AssignmentSource.ADMINISTRATIVE, "Coverage"), actor));

        verifyNoInteractions(roles, roleAssignments);
        verify(audit).save(any(AccessAssignmentAuditEntity.class));
    }

    @Test
    void missingExpectedVersionCannotRevokeRole() {
        RoleAssignmentEntity assignment = RoleAssignmentEntity.builder().id(3L).scopeType(ScopeType.PLATFORM)
                .status(AssignmentStatus.ACTIVE).version(4).build();
        when(roleAssignments.findById(3L)).thenReturn(Optional.of(assignment));
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.revokeRole(3L, new RevokeRequest("Revoke", null), actor));
        assertEquals(AssignmentStatus.ACTIVE, assignment.getStatus());
        verify(roleAssignments, never()).save(any());
        verifyNoInteractions(audit);
    }

    @Test
    void roleRevocationAdvancesSecurityRevisionAndPersistsInvalidationEvent() {
        RoleAssignmentEntity assignment = RoleAssignmentEntity.builder().id(3L).principalId(2L).scopeType(ScopeType.PLATFORM)
                .status(AssignmentStatus.ACTIVE).version(4).securityRevision(8).build();
        when(roleAssignments.findById(3L)).thenReturn(Optional.of(assignment));
        when(roleAssignments.save(assignment)).thenReturn(assignment);

        AssignmentResponse response = service.revokeRole(3L, new RevokeRequest("Security revocation", 4L), actor);

        assertEquals(AssignmentStatus.REVOKED, response.status());
        assertEquals(9L, response.securityRevision());
        assertNotNull(assignment.getRevokedAt());
        verify(outboxEvents).save(any());
    }

    @Test
    void expirationTransitionsActiveAssignmentAndPublishesInvalidation() {
        RoleAssignmentEntity assignment = RoleAssignmentEntity.builder().id(3L).principalId(2L).scopeType(ScopeType.PLATFORM)
                .status(AssignmentStatus.ACTIVE).expiresAt(Instant.EPOCH).securityRevision(2).build();
        when(roleAssignments.findExpiringForUpdate(eq(AssignmentStatus.ACTIVE), any())).thenReturn(List.of(assignment));
        when(roleAssignments.findExpiringForUpdate(eq(AssignmentStatus.PENDING), any())).thenReturn(List.of());
        when(permissionGrants.findExpiringForUpdate(eq(AssignmentStatus.ACTIVE), any())).thenReturn(List.of());
        when(permissionGrants.findExpiringForUpdate(eq(AssignmentStatus.PENDING), any())).thenReturn(List.of());
        when(roleAssignments.save(assignment)).thenReturn(assignment);

        assertEquals(1, service.expireDueAssignments(Instant.now()));

        assertEquals(AssignmentStatus.EXPIRED, assignment.getStatus());
        assertEquals(3L, assignment.getSecurityRevision());
        assertNotNull(assignment.getExpiredAt());
        verify(outboxEvents).save(any());
    }

    @Test
    void activationPromotesOnlyDueScheduledAssignments() {
        RoleAssignmentEntity assignment = RoleAssignmentEntity.builder().id(7L).principalId(2L).scopeType(ScopeType.PLATFORM)
                .status(AssignmentStatus.PENDING).securityRevision(4).build();
        when(roleAssignments.findActivatingForUpdate(eq(AssignmentStatus.PENDING), any())).thenReturn(List.of(assignment));
        when(permissionGrants.findActivatingForUpdate(eq(AssignmentStatus.PENDING), any())).thenReturn(List.of());
        when(roleAssignments.save(assignment)).thenReturn(assignment);

        assertEquals(1, service.activateDueAssignments(Instant.now()));
        assertEquals(AssignmentStatus.ACTIVE, assignment.getStatus());
        assertEquals(5L, assignment.getSecurityRevision());
        assertNotNull(assignment.getActivatedAt());
        verify(outboxEvents).save(any());
    }

    @Test
    void lockedAdministratorCannotInspectTargetAccount() {
        UserPrincipal locked = UserPrincipal.builder().id(1L).role(Role.ADMIN).enabled(true).accountNonLocked(false).build();
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.inspect(2L, null, locked));
        verifyNoInteractions(users, roleAssignments, permissionGrants);
    }

    private void activeTarget(Long userId) {
        when(users.findById(userId)).thenReturn(Optional.of(User.builder().id(userId).enabled(true).active(true).deleted(false).build()));
    }

    private void activeMembership(Long companyId, Long userId) {
        when(companyMembers.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(
                com.hyrrapp.modules.company.entity.CompanyMember.builder().companyId(companyId).userId(userId)
                        .status(CompanyMemberStatus.ACTIVE).build()));
    }
}
