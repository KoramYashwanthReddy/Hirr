package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.role.*;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceModels;
import com.hyrrapp.common.contract.rolepermission.RolePermissionGovernanceService;
import com.hyrrapp.common.exception.BadRequestException;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.hyrrapp.common.iam.admin.IamAdminModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IamAdminModule51ServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private TenantAuthorizationService tenantAuthorizationService;
    @Mock private IamAdminActivityHistoryRepository activityHistoryRepository;
    @Mock private IamAdminRoleChangeRequestRepository changeRequestRepository;
    @Mock private EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private RoleRegistryService roleRegistryService;
    @Mock private PermissionRegistryService permissionRegistryService;
    @Mock private RolePermissionGovernanceService rolePermissionGovernanceService;
    @Mock private RoleRegistryGovernanceService roleRegistryGovernanceService;
    @Mock private RoleRegistryCommandService roleRegistryCommandService;

    private IamAdminSecurityService securityService;
    private IamAdminDashboardService dashboardService;
    private IamAdminRoleService roleService;

    private UserPrincipal systemAdmin;
    private UserPrincipal secondSecurityAdmin;
    private UserPrincipal thirdSuperAdmin;
    private UserPrincipal auditAdmin;
    private UserPrincipal candidateUser;

    @BeforeEach
    void setUp() {
        securityService = new IamAdminSecurityService(
                userRepository,
                tenantAuthorizationService,
                activityHistoryRepository,
                enterpriseAuditIntegrityService,
                jdbcTemplate
        );
        dashboardService = new IamAdminDashboardService(
                jdbcTemplate,
                securityService,
                changeRequestRepository,
                activityHistoryRepository,
                roleRegistryService,
                permissionRegistryService,
                rolePermissionGovernanceService
        );
        roleService = new IamAdminRoleService(
                jdbcTemplate,
                securityService,
                changeRequestRepository,
                activityHistoryRepository,
                roleRegistryService,
                roleRegistryGovernanceService,
                roleRegistryCommandService,
                permissionRegistryService,
                userRepository
        );

        systemAdmin = UserPrincipal.builder()
                .id(10L).email("sysadmin@hyrrapp.test").role(Role.SYSTEM_ADMIN)
                .enabled(true)
                .build();
        secondSecurityAdmin = UserPrincipal.builder()
                .id(20L).email("secadmin@hyrrapp.test").role(Role.SECURITY_ADMIN)
                .enabled(true)
                .build();
        thirdSuperAdmin = UserPrincipal.builder()
                .id(30L).email("superadmin@hyrrapp.test").role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();
        auditAdmin = UserPrincipal.builder()
                .id(40L).email("audit@hyrrapp.test").role(Role.AUDIT_ADMIN)
                .enabled(true)
                .build();
        candidateUser = UserPrincipal.builder()
                .id(50L).email("candidate@hyrrapp.test").role(Role.CANDIDATE)
                .enabled(true)
                .build();
    }

    @Test
    void dashboardAggregatesAndMarksUnavailableSourcesSafely() {
        when(roleRegistryService.readiness()).thenReturn(new RoleRegistryDtos.Readiness(
                "NO_GO", 33, 5, List.of("ok"), List.of("blocker-1"), List.of("unverified-1")
        ));
        when(rolePermissionGovernanceService.overview()).thenReturn(
                new RolePermissionGovernanceModels.RolePermissionOverview(
                        33, 10, 0, RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, List.of(), List.of()
                )
        );
        when(permissionRegistryService.definitions()).thenReturn(List.of());
        when(activityHistoryRepository.findFiltered(isNull(), isNull(), isNull(), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());
        when(jdbcTemplate.queryForObject(contains("FROM iam_role_assignments"), eq(Long.class)))
                .thenThrow(new RuntimeException("table unavailable"));

        IamAdminDashboardResponse response = dashboardService.getDashboard(null, auditAdmin);

        assertTrue(response.readOnlyActor());
        assertTrue(response.mutationsBlockedByNoGo());
        assertEquals(DataAvailability.UNAVAILABLE, response.executive().assignmentAvailability());
        assertEquals("NO_GO", response.operational().productionActivationDecision());
        assertFalse(response.operational().delegationEnabled());
        assertFalse(response.operational().redisEnabled());
        assertEquals(6, response.operational().iamRecoveryGates().size());
    }

    @Test
    void rejectsUnauthorizedAndReadOnlyMutations() {
        assertThrows(AccessDeniedException.class, () -> dashboardService.getDashboard(null, candidateUser));
        assertThrows(AccessDeniedException.class, () -> roleService.submitCreateRequest(
                new CreateRoleChangeRequest("SYSTEM", "CUSTOM_OPS", null, "SYSTEM", "IAM", "M51", "Desc", false, "Reason", "corr-1"),
                auditAdmin
        ));
    }

    @Test
    void rejectsProtectedAndReservedRoleMutations() {
        User persisted = new User();
        persisted.setId(10L);
        persisted.setRole(Role.SYSTEM_ADMIN);
        persisted.setActive(true);
        persisted.setDeleted(false);
        when(userRepository.findById(10L)).thenReturn(Optional.of(persisted));

        assertThrows(AccessDeniedException.class, () -> roleService.submitCreateRequest(
                new CreateRoleChangeRequest("CORE_SYSTEM", "SUPER_ADMIN", null, "PLATFORM", "IAM", "M51", "Desc", false, "Reason", "corr-1"),
                systemAdmin
        ));

        when(jdbcTemplate.queryForList("SELECT * FROM iam_canonical_roles WHERE id = ?", 1L))
                .thenReturn(List.of(Map.ofEntries(
                        Map.entry("id", 1L),
                        Map.entry("canonical_id", "CORE_SYSTEM:SYSTEM_ADMIN"),
                        Map.entry("namespace", "CORE_SYSTEM"),
                        Map.entry("role_code", "SYSTEM_ADMIN"),
                        Map.entry("scope_type", "PLATFORM"),
                        Map.entry("classification", "SYSTEM"),
                        Map.entry("owner", "PLATFORM"),
                        Map.entry("provenance", "CORE"),
                        Map.entry("description", "Reserved system admin"),
                        Map.entry("protected_role", true),
                        Map.entry("lifecycle", "ACTIVE"),
                        Map.entry("version", 1L)
                )));

        assertThrows(AccessDeniedException.class, () -> roleService.submitMetadataUpdateRequest(
                1L,
                new UpdateRoleMetadataChangeRequest(1L, "New desc", "M51", "Reason", "corr-2"),
                systemAdmin
        ));
    }

    @Test
    void enforcesNoSelfApprovalAndNoGoFailClosedPublish() {
        User reqUser = new User();
        reqUser.setId(10L);
        reqUser.setRole(Role.SYSTEM_ADMIN);
        reqUser.setActive(true);
        User appUser = new User();
        appUser.setId(20L);
        appUser.setRole(Role.SECURITY_ADMIN);
        appUser.setActive(true);
        User pubUser = new User();
        pubUser.setId(30L);
        pubUser.setRole(Role.SUPER_ADMIN);
        pubUser.setActive(true);

        when(userRepository.findById(10L)).thenReturn(Optional.of(reqUser));
        when(userRepository.findById(20L)).thenReturn(Optional.of(appUser));
        when(userRepository.findById(30L)).thenReturn(Optional.of(pubUser));

        IamAdminRoleChangeRequestEntity pending = IamAdminRoleChangeRequestEntity.builder()
                .id(100L)
                .requestCode("IAM-RCR-100")
                .requestType(RoleChangeRequestType.CREATE_ROLE)
                .scopeType("PLATFORM")
                .namespace("SYSTEM")
                .roleCode("OPS_ANALYST")
                .classification("SYSTEM")
                .owner("IAM")
                .provenance("M51")
                .description("Ops analyst")
                .protectedRole(false)
                .targetLifecycle("DRAFT")
                .justification("Needed")
                .impactSummary("Draft")
                .requestedState("REQUESTED")
                .approvedState("PENDING")
                .publishedState("NOT_PUBLISHED")
                .effectiveState("NOT_EFFECTIVE")
                .status(RoleChangeRequestStatus.PENDING_APPROVAL)
                .requesterId(10L)
                .correlationId("corr-100")
                .version(0L)
                .build();

        when(changeRequestRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(changeRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Self-approval blocked
        assertThrows(AccessDeniedException.class, () -> roleService.decideRequest(
                100L, new DecisionRequest(0L, true, "Self approve", "corr-self"), systemAdmin
        ));

        // Stale version blocked
        assertThrows(BadRequestException.class, () -> roleService.decideRequest(
                100L, new DecisionRequest(99L, true, "Stale", "corr-stale"), secondSecurityAdmin
        ));

        // Independent approval succeeds
        RoleChangeRequestResponse approved = roleService.decideRequest(
                100L, new DecisionRequest(0L, true, "Approved by secadmin", "corr-app"), secondSecurityAdmin
        );
        assertEquals(RoleChangeRequestStatus.APPROVED, approved.status());
        assertEquals("APPROVED", approved.approvedState());
        assertEquals("NOT_PUBLISHED", approved.publishedState());

        // Publish fails closed when RoleRegistryMutationAuthority blocks it
        when(roleRegistryGovernanceService.createDraft(any(), eq(thirdSuperAdmin)))
                .thenThrow(new AccessDeniedException("No active governed mutation authority for this scope"));

        assertThrows(AccessDeniedException.class, () -> roleService.publishRequest(
                100L, new PublishRequest(0L, "Publish attempt", "corr-pub"), thirdSuperAdmin
        ));
        assertEquals(RoleChangeRequestStatus.EXECUTION_BLOCKED, pending.getStatus());
        assertEquals("BLOCKED", pending.getPublishedState());
    }

    @Test
    void masksSensitiveEmailAndActorIdentifiers() {
        assertEquals("a***@hyrrapp.test", securityService.maskEmail("alice@hyrrapp.test"));
        assertEquals("USR-***42", securityService.maskActorId(1042L));
    }
}
