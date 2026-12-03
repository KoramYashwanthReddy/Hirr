package com.hyrrapp.common.iam.explorer;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contract.accessassignment.RoleAssignmentRepository;
import com.hyrrapp.common.contract.effectivepermission.EffectivePermissionModels;
import com.hyrrapp.common.contract.effectivepermission.EffectivePermissionService;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamMatrixModels;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.common.iam.matrix.IamRoleHierarchyExplorerService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IamExplorerModule53ServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private RoleAssignmentRepository roleAssignmentRepository;
    @Mock private EffectivePermissionService effectivePermissionService;
    @Mock private IamPermissionCatalogService catalogService;
    @Mock private IamRoleHierarchyExplorerService hierarchyService;
    @Mock private IamM53AssignmentRequestRepository requestRepository;
    @Mock private IamM53AuditHistoryRepository auditRepository;
    @Mock private TenantAuthorizationService tenantAuthorizationService;
    @Mock private com.hyrrapp.common.iam.admin.IamAdminActivityHistoryRepository adminActivityRepo;
    @Mock private EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    @Mock private JdbcTemplate jdbcTemplate;

    private IamIdentityExplorerService identityService;
    private IamEffectiveAccessService effectiveAccessService;
    private IamAccessAssignmentGovernanceService assignmentService;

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
        identityService = new IamIdentityExplorerService(
                userRepository, companyMemberRepository, roleAssignmentRepository, securityService,
                hierarchyService, requestRepository, auditRepository, jdbcTemplate
        );
        effectiveAccessService = new IamEffectiveAccessService(
                effectivePermissionService, catalogService, securityService, userRepository
        );
        assignmentService = new IamAccessAssignmentGovernanceService(
                securityService, catalogService, userRepository, companyMemberRepository,
                requestRepository, auditRepository, enterpriseAuditIntegrityService, jdbcTemplate
        );

        sysAdmin = UserPrincipal.builder().id(10L).email("sys@hyrrapp.test").role(Role.SYSTEM_ADMIN).enabled(true).build();
        secAdmin = UserPrincipal.builder().id(20L).email("sec@hyrrapp.test").role(Role.SECURITY_ADMIN).enabled(true).build();
        superAdmin = UserPrincipal.builder().id(30L).email("sup@hyrrapp.test").role(Role.SUPER_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(40L).email("aud@hyrrapp.test").role(Role.AUDIT_ADMIN).enabled(true).build();
        candidate = UserPrincipal.builder().id(50L).email("cand@hyrrapp.test").role(Role.CANDIDATE).enabled(true).build();
    }

    @Test
    void masksPiiAndEnforcesTenantBoundaryOnIdentityDetail() {
        User target = new User();
        target.setId(99L);
        target.setEmail("alice.smith@company.com");
        target.setName("Alice Smith");
        target.setRole(Role.RECRUITER);
        target.setActive(true);

        when(userRepository.findById(99L)).thenReturn(Optional.of(target));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 99L)).thenReturn(Optional.empty());

        // Cross-tenant non-member rejected
        assertThrows(AccessDeniedException.class, () -> identityService.getIdentityDetail(99L, 42L, sysAdmin));

        // Platform read masks email
        var detail = identityService.getIdentityDetail(99L, null, auditAdmin);
        assertEquals("a***@company.com", detail.summary().maskedEmail());
        assertThrows(AccessDeniedException.class, () -> identityService.listIdentities(null, null, null, null, 0, 10, candidate));
    }

    @Test
    void partialResolutionNeverProducesAllowAndRespectsExplicitDeny() {
        User target = new User();
        target.setId(99L);
        target.setEmail("alice@hyrrapp.test");
        target.setActive(true);
        when(userRepository.findById(99L)).thenReturn(Optional.of(target));

        when(catalogService.buildCatalogItems()).thenReturn(List.of(
                new IamMatrixModels.PermissionCatalogItem(
                        "permission:support.ticket.read", "support.ticket.read", "support", "ticket", "read",
                        "SUPPORT", "STANDARD", "REGISTERED", false, true, false, null, "Read tickets", "src", 0, 0, 0
                ),
                new IamMatrixModels.PermissionCatalogItem(
                        "permission:billing.invoice.refund", "billing.invoice.refund", "billing", "invoice", "refund",
                        "BILLING", "HIGH_RISK", "REGISTERED", false, true, false, null, "Refund", "src", 0, 0, 0
                )
        ));

        // Partial engine status -> UNRESOLVED (never ALLOW), while explicit DENY stays DENY
        when(effectivePermissionService.resolve(any(), any())).thenReturn(
                new EffectivePermissionModels.Resolution(
                        99L, null, EffectivePermissionModels.ScopeType.PLATFORM,
                        List.of("CORE_SYSTEM:SUPPORT_AGENT"), List.of(),
                        List.of(new EffectivePermissionModels.Contribution(
                                "c1", "ROLE", "SUPPORT_AGENT", "support.ticket.read",
                                EffectivePermissionModels.ContributionEffect.ALLOW,
                                EffectivePermissionModels.ScopeType.PLATFORM, null, null,
                                List.of("CORE_SYSTEM:SUPPORT_AGENT"), "ACTIVE", "Allow"
                        )),
                        List.of(new EffectivePermissionModels.Contribution(
                                "c2", "DIRECT_GRANT", "GRANT-1", "billing.invoice.refund",
                                EffectivePermissionModels.ContributionEffect.DENY,
                                EffectivePermissionModels.ScopeType.PLATFORM, null, null,
                                List.of(), "ACTIVE", "Explicit deny"
                        )),
                        List.of(), List.of("Partial"), EffectivePermissionModels.ResolutionStatus.PARTIAL, "v1", List.of()
                )
        );

        EffectiveAccessAnalysisResponse analysis = effectiveAccessService.analyzeEffectiveAccess(99L, null, auditAdmin);
        assertEquals("PARTIAL", analysis.resolutionStatus());
        assertEquals(EffectiveDecisionState.UNRESOLVED, analysis.entries().stream()
                .filter(e -> e.permissionKey().equals("support.ticket.read")).findFirst().orElseThrow().decisionState());
        assertEquals(EffectiveDecisionState.DENY, analysis.entries().stream()
                .filter(e -> e.permissionKey().equals("billing.invoice.refund")).findFirst().orElseThrow().decisionState());
    }

    @Test
    void enforcesSelfAssignmentProtectedRejectionApprovalSeparationAndFailClosedProvisioning() {
        User actorUser = new User(); actorUser.setId(10L); actorUser.setRole(Role.SYSTEM_ADMIN); actorUser.setActive(true);
        User secUser = new User(); secUser.setId(20L); secUser.setRole(Role.SECURITY_ADMIN); secUser.setActive(true);
        User supUser = new User(); supUser.setId(30L); supUser.setRole(Role.SUPER_ADMIN); supUser.setActive(true);
        User targetUser = new User(); targetUser.setId(99L); targetUser.setRole(Role.USER); targetUser.setActive(true);

        when(userRepository.findById(10L)).thenReturn(Optional.of(actorUser));
        when(userRepository.findById(20L)).thenReturn(Optional.of(secUser));
        when(userRepository.findById(30L)).thenReturn(Optional.of(supUser));
        when(userRepository.findById(99L)).thenReturn(Optional.of(targetUser));

        // Self-assignment rejected
        assertThrows(AccessDeniedException.class, () -> assignmentService.submitAssignmentRequest(
                new CreateAssignmentRequest(10L, null, "PLATFORM", null, AssignmentRequestKind.ROLE_ASSIGNMENT, "COMPANY:RECRUITER", null, "Self", "corr-1"),
                sysAdmin
        ));

        // Protected permission rejected
        when(catalogService.isProtectedPermissionKey("iam.boundary.activate")).thenReturn(true);
        assertThrows(AccessDeniedException.class, () -> assignmentService.submitAssignmentRequest(
                new CreateAssignmentRequest(99L, null, "PLATFORM", null, AssignmentRequestKind.PERMISSION_GRANT, "iam.boundary.activate", null, "Protected", "corr-2"),
                sysAdmin
        ));

        IamM53AssignmentRequestEntity pending = IamM53AssignmentRequestEntity.builder()
                .id(7L)
                .requestCode("IAM-M53-7")
                .requestKind(AssignmentRequestKind.ROLE_ASSIGNMENT)
                .targetPrincipalId(99L)
                .scopeType("PLATFORM")
                .targetRoleOrPermission("COMPANY:RECRUITER")
                .payloadJson("{}")
                .impactSummary("Assign recruiter")
                .sodWarningsJson("[]")
                .grantBoundaryStatus("UNVERIFIED_NO_GO")
                .justification("Needed")
                .requestedState("REQUESTED")
                .approvedState("PENDING")
                .provisioningState("NOT_PROVISIONED")
                .effectiveState("NOT_EFFECTIVE")
                .status(AssignmentRequestStatus.PENDING_APPROVAL)
                .requesterId(10L)
                .correlationId("corr-7")
                .version(0L)
                .build();

        when(requestRepository.findById(7L)).thenReturn(Optional.of(pending));
        when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Self-approval & stale version rejected
        assertThrows(AccessDeniedException.class, () -> assignmentService.decideRequest(
                7L, new AssignmentDecisionRequest(0L, true, "Self", "corr-s"), sysAdmin
        ));
        assertThrows(BadRequestException.class, () -> assignmentService.decideRequest(
                7L, new AssignmentDecisionRequest(99L, true, "Stale", "corr-st"), secAdmin
        ));

        var approved = assignmentService.decideRequest(
                7L, new AssignmentDecisionRequest(0L, true, "Approved", "corr-ok"), secAdmin
        );
        assertEquals(AssignmentRequestStatus.APPROVED, approved.status());

        // Provisioning fails closed under NO-GO
        assertThrows(AccessDeniedException.class, () -> assignmentService.executeRequest(
                7L, new AssignmentExecuteRequest(0L, "Provision", "corr-exec"), superAdmin
        ));
        assertEquals(AssignmentRequestStatus.PROVISIONING_BLOCKED, pending.getStatus());
    }
}
