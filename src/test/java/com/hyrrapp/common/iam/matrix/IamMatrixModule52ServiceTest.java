package com.hyrrapp.common.iam.matrix;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceModels;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IamMatrixModule52ServiceTest {

    @Mock private PermissionRegistryService permissionRegistryService;
    @Mock private RolePermissionGovernanceService rolePermissionGovernanceService;
    @Mock private RoleRegistryService roleRegistryService;
    @Mock private UserRepository userRepository;
    @Mock private TenantAuthorizationService tenantAuthorizationService;
    @Mock private com.hyrrapp.common.iam.admin.IamAdminActivityHistoryRepository adminActivityRepo;
    @Mock private EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private IamM52PermissionMetadataRepository metadataRepository;
    @Mock private IamM52RolePermissionMappingRepository mappingRepository;
    @Mock private IamM52MappingChangeRequestRepository changeRequestRepository;
    @Mock private IamM52AuditHistoryRepository auditHistoryRepository;

    private IamPermissionCatalogService catalogService;
    private IamRoleHierarchyExplorerService hierarchyService;
    private IamRolePermissionMatrixService matrixService;

    private UserPrincipal sysAdmin;
    private UserPrincipal secAdmin;
    private UserPrincipal superAdmin;
    private UserPrincipal auditAdmin;
    private UserPrincipal candidate;

    @BeforeEach
    void setUp() {
        IamAdminSecurityService securityService = new IamAdminSecurityService(
                userRepository, tenantAuthorizationService, adminActivityRepo, enterpriseAuditIntegrityService, jdbcTemplate
        );
        catalogService = new IamPermissionCatalogService(
                permissionRegistryService, rolePermissionGovernanceService, securityService,
                metadataRepository, mappingRepository, changeRequestRepository, auditHistoryRepository,
                enterpriseAuditIntegrityService, jdbcTemplate
        );
        hierarchyService = new IamRoleHierarchyExplorerService(
                jdbcTemplate, roleRegistryService, securityService, catalogService, mappingRepository, changeRequestRepository
        );
        matrixService = new IamRolePermissionMatrixService(
                securityService, catalogService, hierarchyService, roleRegistryService, mappingRepository, changeRequestRepository
        );

        sysAdmin = UserPrincipal.builder().id(10L).email("sys@hyrrapp.test").role(Role.SYSTEM_ADMIN).enabled(true).build();
        secAdmin = UserPrincipal.builder().id(20L).email("sec@hyrrapp.test").role(Role.SECURITY_ADMIN).enabled(true).build();
        superAdmin = UserPrincipal.builder().id(30L).email("sup@hyrrapp.test").role(Role.SUPER_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(40L).email("aud@hyrrapp.test").role(Role.AUDIT_ADMIN).enabled(true).build();
        candidate = UserPrincipal.builder().id(50L).email("cand@hyrrapp.test").role(Role.CANDIDATE).enabled(true).build();
    }

    @Test
    void filtersCatalogAndIdentifiesProtectedPermissions() {
        when(permissionRegistryService.definitions()).thenReturn(List.of(
                new PermissionRegistryModels.PermissionDefinition(
                        "permission:iam.boundary.activate", "iam.boundary.activate", "iam", "boundary", "activate",
                        "IAM", "AR-12", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.PROTECTED, false, false,
                        PermissionRegistryModels.Status.REGISTERED, "docs"
                ),
                new PermissionRegistryModels.PermissionDefinition(
                        "permission:support.ticket.read", "support.ticket.read", "support", "ticket", "read",
                        "SUPPORT", "SUPPORT", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.STANDARD, true, true,
                        PermissionRegistryModels.Status.REGISTERED, "src"
                )
        ));
        when(rolePermissionGovernanceService.overview()).thenReturn(
                new RolePermissionGovernanceModels.RolePermissionOverview(
                        10, 2, 0, RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, List.of(), List.of()
                )
        );

        CatalogSummary summary = catalogService.getCatalogSummary(null, auditAdmin);
        assertEquals(2, summary.totalPermissions());
        assertEquals(1, summary.protectedPermissions());

        var protectedPage = catalogService.listPermissions(null, null, null, null, null, null, null, null, true, null, 0, 10, auditAdmin);
        assertEquals(1, protectedPage.getTotalElements());
        assertEquals("iam.boundary.activate", protectedPage.getContent().getFirst().permissionKey());
    }

    @Test
    void rejectsCircularHierarchyAndUnauthorizedCatalogAccess() {
        assertThrows(AccessDeniedException.class, () -> catalogService.getCatalogSummary(null, candidate));

        User u = new User();
        u.setId(10L);
        u.setRole(Role.SYSTEM_ADMIN);
        u.setActive(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(u));

        // Self-inheritance rejected
        assertThrows(BadRequestException.class, () -> hierarchyService.submitHierarchyChangeRequest(
                new HierarchyChangeRequest(null, "CORE_SYSTEM:RECRUITER", "CORE_SYSTEM:RECRUITER", "PERMISSION_INHERITANCE", "GLOBAL", "Test", "corr-1"),
                sysAdmin
        ));

        // Cycle A -> B when B -> A exists
        when(jdbcTemplate.queryForList(contains("FROM role_hierarchy_relationships"))).thenReturn(List.of(
                Map.of("inheriting_role", "COMPANY:ADMIN", "inherited_role", "COMPANY:RECRUITER", "relationship_type", "PERMISSION_INHERITANCE", "scope", "GLOBAL")
        ));
        assertThrows(BadRequestException.class, () -> hierarchyService.submitHierarchyChangeRequest(
                new HierarchyChangeRequest(null, "COMPANY:RECRUITER", "COMPANY:ADMIN", "PERMISSION_INHERITANCE", "GLOBAL", "Cycle", "corr-2"),
                sysAdmin
        ));
    }

    @Test
    void matrixEnforcesExplicitDenyPrecedenceAndProtectedRejection() {
        when(permissionRegistryService.definitions()).thenReturn(List.of(
                new PermissionRegistryModels.PermissionDefinition(
                        "permission:support.ticket.read", "support.ticket.read", "support", "ticket", "read",
                        "SUPPORT", "SUPPORT", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.STANDARD, true, true,
                        PermissionRegistryModels.Status.REGISTERED, "src"
                ),
                new PermissionRegistryModels.PermissionDefinition(
                        "permission:iam.boundary.activate", "iam.boundary.activate", "iam", "boundary", "activate",
                        "IAM", "AR-12", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.PROTECTED, false, false,
                        PermissionRegistryModels.Status.REGISTERED, "docs"
                )
        ));
        when(roleRegistryService.definitions()).thenReturn(List.of(
                new RoleRegistryDtos.RoleDefinition("CORE_SYSTEM:SUPPORT_AGENT", "SUPPORT_AGENT", "CORE_SYSTEM", "SUPPORT", "PLATFORM", "HUMAN", "IMPLEMENTED_UNVERIFIED", "src"),
                new RoleRegistryDtos.RoleDefinition("CORE_SYSTEM:SUPPORT_LEAD", "SUPPORT_LEAD", "CORE_SYSTEM", "SUPPORT", "PLATFORM", "HUMAN", "IMPLEMENTED_UNVERIFIED", "src")
        ));
        when(jdbcTemplate.queryForList(contains("FROM role_hierarchy_relationships"))).thenReturn(List.of(
                Map.of("inheriting_role", "CORE_SYSTEM:SUPPORT_LEAD", "inherited_role", "CORE_SYSTEM:SUPPORT_AGENT", "relationship_type", "PERMISSION_INHERITANCE", "scope", "GLOBAL")
        ));
        when(mappingRepository.findByTenantIdIsNull()).thenReturn(List.of(
                IamM52RolePermissionMappingEntity.builder()
                        .canonicalRoleId("CORE_SYSTEM:SUPPORT_AGENT")
                        .permissionKey("support.ticket.read")
                        .mappingEffect("ALLOW")
                        .build(),
                IamM52RolePermissionMappingEntity.builder()
                        .canonicalRoleId("CORE_SYSTEM:SUPPORT_LEAD")
                        .permissionKey("support.ticket.read")
                        .mappingEffect("EXPLICIT_DENY")
                        .build()
        ));

        RolePermissionMatrixResponse matrix = matrixService.getMatrix(null, null, null, null, 0, 20, auditAdmin);
        assertTrue(matrix.mutationsBlockedByNoGo());
        MatrixPermissionRow ticketRow = matrix.rows().stream()
                .filter(r -> r.permissionKey().equals("support.ticket.read"))
                .findFirst().orElseThrow();
        assertEquals(MatrixCellState.DIRECT_ALLOW, ticketRow.cellsByRole().get("CORE_SYSTEM:SUPPORT_AGENT").state());
        assertEquals(MatrixCellState.EXPLICIT_DENY, ticketRow.cellsByRole().get("CORE_SYSTEM:SUPPORT_LEAD").state());
        assertFalse(ticketRow.cellsByRole().get("CORE_SYSTEM:SUPPORT_AGENT").effective());

        String csv = matrixService.exportMatrixCsv(null, null, null, auditAdmin);
        assertTrue(csv.contains("support.ticket.read"));
        assertTrue(csv.contains("EXPLICIT_DENY"));

        // Protected permission bulk mapping rejected
        User u = new User();
        u.setId(10L);
        u.setRole(Role.SYSTEM_ADMIN);
        u.setActive(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(u));

        assertThrows(AccessDeniedException.class, () -> matrixService.submitBulkMappingRequest(
                new BulkMappingChangeRequest(null, List.of(
                        new MappingProposalItem("CORE_SYSTEM:SUPPORT_AGENT", "iam.boundary.activate", "ALLOW", null)
                ), "Try protected", "corr-prot"),
                sysAdmin
        ));
    }

    @Test
    void inheritedDenyOverridesDirectAllowInDisplayedMatrix() {
        when(permissionRegistryService.definitions()).thenReturn(List.of(new PermissionRegistryModels.PermissionDefinition(
                "permission:support.ticket.read", "support.ticket.read", "support", "ticket", "read",
                "SUPPORT", "SUPPORT", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                PermissionRegistryModels.Sensitivity.STANDARD, true, true,
                PermissionRegistryModels.Status.REGISTERED, "src")));
        when(jdbcTemplate.queryForList(contains("FROM role_hierarchy_relationships"))).thenReturn(List.of(
                Map.of("inheriting_role", "CORE_SYSTEM:SUPPORT_LEAD", "inherited_role", "CORE_SYSTEM:SUPPORT_AGENT",
                        "relationship_type", "PERMISSION_INHERITANCE", "scope", "GLOBAL")));
        when(mappingRepository.findByTenantIdIsNull()).thenReturn(List.of(
                IamM52RolePermissionMappingEntity.builder().canonicalRoleId("CORE_SYSTEM:SUPPORT_LEAD")
                        .permissionKey("support.ticket.read").mappingEffect("ALLOW").build(),
                IamM52RolePermissionMappingEntity.builder().canonicalRoleId("CORE_SYSTEM:SUPPORT_AGENT")
                        .permissionKey("support.ticket.read").mappingEffect("EXPLICIT_DENY").build()));

        var matrix = matrixService.getMatrix(null, null, null, List.of("CORE_SYSTEM:SUPPORT_LEAD"), 0, 20, auditAdmin);
        assertEquals(MatrixCellState.EXPLICIT_DENY,
                matrix.rows().getFirst().cellsByRole().get("CORE_SYSTEM:SUPPORT_LEAD").state());
    }

    @Test
    void unknownRoleAndPermissionCannotBeSubmittedAsGovernanceProposal() {
        User u = new User(); u.setId(10L); u.setRole(Role.SYSTEM_ADMIN); u.setActive(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(u));
        assertThrows(BadRequestException.class, () -> matrixService.submitBulkMappingRequest(
                new BulkMappingChangeRequest(null, List.of(
                        new MappingProposalItem("CORE_SYSTEM:NONEXISTENT", "unknown.permission", "ALLOW", null)),
                        "invalid proposal", "corr-invalid"), sysAdmin));
    }

    @Test
    void csvExportIncludesPermissionsBeyondFirstPage() {
        when(permissionRegistryService.definitions()).thenReturn(java.util.stream.IntStream.range(0, 51)
                .mapToObj(i -> new PermissionRegistryModels.PermissionDefinition(
                        "permission:support.ticket.action" + i, "support.ticket.action" + i,
                        "support", "ticket", "action" + i, "SUPPORT", "SUPPORT",
                        PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                        List.of(PermissionRegistryModels.ScopeType.PLATFORM),
                        List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                        PermissionRegistryModels.Sensitivity.STANDARD, true, true,
                        PermissionRegistryModels.Status.REGISTERED, "src"))
                .toList());

        String csv = matrixService.exportMatrixCsv(null, null, List.of("CORE_SYSTEM:SUPPORT_AGENT"), auditAdmin);
        assertEquals(52, csv.lines().count());
        assertTrue(csv.contains("support.ticket.action50"));
    }

    @Test
    void tenantMappingCannotOverridePlatformDeny() {
        when(permissionRegistryService.definitions()).thenReturn(List.of(new PermissionRegistryModels.PermissionDefinition(
                "permission:support.ticket.read", "support.ticket.read", "support", "ticket", "read",
                "SUPPORT", "SUPPORT", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                List.of(PermissionRegistryModels.ScopeType.PLATFORM), List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                PermissionRegistryModels.Sensitivity.STANDARD, true, true,
                PermissionRegistryModels.Status.REGISTERED, "src")));
        when(mappingRepository.findByTenantIdIsNull()).thenReturn(List.of(
                IamM52RolePermissionMappingEntity.builder().canonicalRoleId("CORE_SYSTEM:SUPPORT_AGENT")
                        .permissionKey("support.ticket.read").mappingEffect("EXPLICIT_DENY").build()));
        when(mappingRepository.findByTenantId(42L)).thenReturn(List.of(
                IamM52RolePermissionMappingEntity.builder().canonicalRoleId("CORE_SYSTEM:SUPPORT_AGENT")
                        .permissionKey("support.ticket.read").mappingEffect("ALLOW").build()));

        var matrix = matrixService.getMatrix(42L, null, null, List.of("CORE_SYSTEM:SUPPORT_AGENT"), 0, 20, auditAdmin);
        assertEquals(MatrixCellState.EXPLICIT_DENY,
                matrix.rows().getFirst().cellsByRole().get("CORE_SYSTEM:SUPPORT_AGENT").state());
    }

    @Test
    void enforcesApprovalSeparationStaleLockingAndFailClosedPublish() {
        User u10 = new User(); u10.setId(10L); u10.setRole(Role.SYSTEM_ADMIN); u10.setActive(true);
        User u20 = new User(); u20.setId(20L); u20.setRole(Role.SECURITY_ADMIN); u20.setActive(true);
        User u30 = new User(); u30.setId(30L); u30.setRole(Role.SUPER_ADMIN); u30.setActive(true);
        when(userRepository.findById(10L)).thenReturn(Optional.of(u10));
        when(userRepository.findById(20L)).thenReturn(Optional.of(u20));
        when(userRepository.findById(30L)).thenReturn(Optional.of(u30));

        IamM52MappingChangeRequestEntity pending = IamM52MappingChangeRequestEntity.builder()
                .id(5L)
                .requestCode("IAM-M52-M-5")
                .requestKind(ChangeRequestKind.BULK_MATRIX_MAPPING)
                .scopeType("PLATFORM")
                .targetIdentifier("BULK_1_MAPPINGS")
                .payloadJson("[]")
                .impactSummary("1 mapping")
                .justification("Needed")
                .requestedState("REQUESTED")
                .approvedState("PENDING")
                .publishedState("NOT_PUBLISHED")
                .effectiveState("NOT_EFFECTIVE")
                .status(ChangeRequestStatus.PENDING_APPROVAL)
                .requesterId(10L)
                .correlationId("corr-5")
                .version(0L)
                .build();

        when(changeRequestRepository.findById(5L)).thenReturn(Optional.of(pending));
        when(changeRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(AccessDeniedException.class, () -> matrixService.decideChangeRequest(
                5L, new MatrixDecisionRequest(0L, true, "Self", "corr-s"), sysAdmin
        ));
        assertThrows(BadRequestException.class, () -> matrixService.decideChangeRequest(
                5L, new MatrixDecisionRequest(99L, true, "Stale", "corr-st"), secAdmin
        ));

        var approved = matrixService.decideChangeRequest(
                5L, new MatrixDecisionRequest(0L, true, "Approved", "corr-ok"), secAdmin
        );
        assertEquals(ChangeRequestStatus.APPROVED, approved.status());

        assertThrows(AccessDeniedException.class, () -> matrixService.publishChangeRequest(
                5L, new MatrixPublishRequest(0L, "Publish", "corr-p"), superAdmin
        ));
        assertEquals(ChangeRequestStatus.EXECUTION_BLOCKED, pending.getStatus());
    }
}
