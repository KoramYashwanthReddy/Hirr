package com.hyrrapp.common.iam.governance;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminModels;
import com.hyrrapp.common.iam.admin.IamAdminRoleChangeRequestEntity;
import com.hyrrapp.common.iam.admin.IamAdminRoleChangeRequestRepository;
import com.hyrrapp.common.iam.admin.IamAdminRoleService;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.company.IamCompanyAccessService;
import com.hyrrapp.common.iam.explorer.IamAccessAssignmentGovernanceService;
import com.hyrrapp.common.iam.explorer.IamExplorerModels;
import com.hyrrapp.common.iam.explorer.IamM53AssignmentRequestEntity;
import com.hyrrapp.common.iam.explorer.IamM53AssignmentRequestRepository;
import com.hyrrapp.common.iam.matrix.IamM52MappingChangeRequestEntity;
import com.hyrrapp.common.iam.matrix.IamM52MappingChangeRequestRepository;
import com.hyrrapp.common.iam.matrix.IamMatrixModels;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.common.iam.matrix.IamRolePermissionMatrixService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IamGovernanceModule55ServiceTest {

    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private IamAdminSecurityService securityService;
    @Mock private IamPermissionCatalogService catalogService;
    @Mock private IamM55PolicyChangeRequestRepository m55Repo;
    @Mock private IamM55AuditHistoryRepository auditRepo;
    @Mock private EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;

    @Mock private IamAdminRoleService m51RoleService;
    @Mock private IamRolePermissionMatrixService m52MatrixService;
    @Mock private IamAccessAssignmentGovernanceService m53AssignmentService;
    @Mock private IamCompanyAccessService m54CompanyService;
    @Mock private IamAdminRoleChangeRequestRepository m51Repo;
    @Mock private IamM52MappingChangeRequestRepository m52Repo;
    @Mock private IamM53AssignmentRequestRepository m53Repo;

    private IamPolicyGovernanceService policyService;
    private IamGovernanceHubService hubService;

    private final UserPrincipal requester = UserPrincipal.builder().id(101L).email("sys@hyrr.test").role(Role.SYSTEM_ADMIN).enabled(true).build();
    private final UserPrincipal approver = UserPrincipal.builder().id(102L).email("sec@hyrr.test").role(Role.SECURITY_ADMIN).enabled(true).build();
    private final UserPrincipal operator = UserPrincipal.builder().id(103L).email("sup@hyrr.test").role(Role.SUPER_ADMIN).enabled(true).build();

    @BeforeEach
    void setUp() {
        policyService = new IamPolicyGovernanceService(
                jdbcTemplate,
                securityService,
                catalogService,
                m55Repo,
                auditRepo,
                enterpriseAuditIntegrityService
        );
        hubService = new IamGovernanceHubService(
                jdbcTemplate,
                securityService,
                policyService,
                m51RoleService,
                m52MatrixService,
                m53AssignmentService,
                m54CompanyService,
                m51Repo,
                m52Repo,
                m53Repo,
                m55Repo
        );
    }

    @Test
    void simulatesPolicyIsolatedFromLiveRuntimeAndFlagsProtectedPermissions() {
        when(catalogService.isProtectedPermissionKey("iam:policy:publish")).thenReturn(true);
        PolicySimulationResponse protectedSim = policyService.simulatePolicy(
                new PolicySimulationRequest(null, "HIR_IAM_BASELINE_POLICY", "V1.1.0", "SYSTEM_ADMIN", "iam:policy:publish"),
                requester
        );
        assertTrue(protectedSim.isolatedFromLiveRuntime());
        assertEquals("DENY_PROTECTED", protectedSim.simulatedOutcome());
        assertFalse(protectedSim.conflictWarnings().isEmpty());

        when(catalogService.isProtectedPermissionKey("jobs:read")).thenReturn(false);
        PolicySimulationResponse standardSim = policyService.simulatePolicy(
                new PolicySimulationRequest(null, "HIR_IAM_BASELINE_POLICY", "V1.1.0", "RECRUITER", "jobs:read"),
                requester
        );
        assertTrue(standardSim.isolatedFromLiveRuntime());
        assertEquals("SIMULATED_SHADOW_ONLY", standardSim.simulatedOutcome());
        assertTrue(standardSim.conflictWarnings().isEmpty());
    }

    @Test
    void enforcesNoSelfApprovalStaleVersionAndFailClosedPublish() {
        IamM55PolicyChangeRequestEntity entity = IamM55PolicyChangeRequestEntity.builder()
                .id(55L)
                .requestCode("POL-M55-TEST01")
                .scopeType("PLATFORM")
                .requestKind(PolicyRequestKind.POLICY_PUBLISH)
                .policyKey("HIR_IAM_BASELINE_POLICY")
                .targetVersion("V1.1.0")
                .conditionsJson("{}")
                .impactSummary("Impact")
                .justification("Justification")
                .requestedState("PENDING")
                .approvedState("PENDING")
                .publishedState("NOT_PUBLISHED")
                .effectiveState("NOT_EFFECTIVE")
                .status(PolicyRequestStatus.PENDING_APPROVAL)
                .requesterId(requester.getId())
                .correlationId("corr-55")
                .requestedAt(Instant.now())
                .version(1L)
                .build();

        when(m55Repo.findById(55L)).thenReturn(Optional.of(entity));
        when(m55Repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(BadRequestException.class, () -> policyService.decidePolicyRequest(
                55L, new PolicyDecisionRequest(99L, true, "Stale", "corr-1"), approver
        ));

        assertThrows(AccessDeniedException.class, () -> policyService.decidePolicyRequest(
                55L, new PolicyDecisionRequest(1L, true, "Self approve", "corr-2"), requester
        ));

        PolicyChangeRequestResponse approved = policyService.decidePolicyRequest(
                55L, new PolicyDecisionRequest(1L, true, "Independent review OK", "corr-3"), approver
        );
        assertEquals(PolicyRequestStatus.APPROVED, approved.status());
        assertEquals(approver.getId(), approved.approverId());

        assertThrows(AccessDeniedException.class, () -> policyService.publishPolicyRequest(
                55L, new PolicyPublishRequest(1L, "Same approver cannot publish", "corr-4"), approver
        ));

        AccessDeniedException blocker = assertThrows(AccessDeniedException.class, () -> policyService.publishPolicyRequest(
                55L, new PolicyPublishRequest(1L, "Attempt live publish", "corr-5"), operator
        ));
        assertTrue(blocker.getMessage().contains("NO-GO"));
        assertEquals(PolicyRequestStatus.EXECUTION_BLOCKED, entity.getStatus());
        assertEquals("NOT_EFFECTIVE", entity.getEffectiveState());
    }

    @Test
    void aggregatesUnifiedInboxAndProcessesBulkDecisionPerItem() {
        Instant now = Instant.now();
        when(m51Repo.findFiltered(any(), eq(IamAdminModels.RoleChangeRequestStatus.PENDING_APPROVAL), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(IamAdminRoleChangeRequestEntity.builder()
                        .id(1L).requestCode("M51-1").requestType(IamAdminModels.RoleChangeRequestType.CREATE_ROLE)
                        .namespace("PLATFORM").roleCode("OPS_VIEWER").requesterId(101L)
                        .status(IamAdminModels.RoleChangeRequestStatus.PENDING_APPROVAL).version(0L)
                        .requestedAt(now.minusSeconds(30)).build())));
        when(m52Repo.findFiltered(any(), eq(IamMatrixModels.ChangeRequestStatus.PENDING_APPROVAL), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(IamM52MappingChangeRequestEntity.builder()
                        .id(2L).requestCode("M52-1").requestKind(IamMatrixModels.ChangeRequestKind.BULK_MATRIX_MAPPING)
                        .targetIdentifier("ROLE:OPS_VIEWER").requesterId(101L)
                        .status(IamMatrixModels.ChangeRequestStatus.PENDING_APPROVAL).version(0L)
                        .requestedAt(now.minusSeconds(20)).build())));
        when(m53Repo.findFiltered(any(), any(), eq(IamExplorerModels.AssignmentRequestStatus.PENDING_APPROVAL), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(IamM53AssignmentRequestEntity.builder()
                        .id(3L).requestCode("M53-1").requestKind(IamExplorerModels.AssignmentRequestKind.ROLE_ASSIGNMENT)
                        .targetPrincipalId(77L).targetRoleOrPermission("OPS_VIEWER").requesterId(101L)
                        .status(IamExplorerModels.AssignmentRequestStatus.PENDING_APPROVAL).version(0L)
                        .requestedAt(now.minusSeconds(10)).build())));
        when(m55Repo.findFiltered(any(), eq(PolicyRequestStatus.PENDING_APPROVAL), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(IamM55PolicyChangeRequestEntity.builder()
                        .id(4L).requestCode("M55-1").requestKind(PolicyRequestKind.POLICY_UPDATE)
                        .policyKey("HIR_IAM_BASELINE_POLICY").targetVersion("V1.1.0").requesterId(101L)
                        .status(PolicyRequestStatus.PENDING_APPROVAL).version(0L)
                        .requestedAt(now).build())));

        List<UnifiedApprovalItem> inbox = hubService.listUnifiedInbox(null, approver);
        assertEquals(4, inbox.size());
        assertEquals("M55_POLICY", inbox.get(0).sourceModule());

        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenReturn(1L);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any())).thenReturn(2L);
        when(m55Repo.countByStatus(PolicyRequestStatus.PENDING_APPROVAL)).thenReturn(1L);

        GovernanceHubDashboard dashboard = hubService.getDashboard(null, approver);
        assertEquals("READY", dashboard.phase11ImplementationReadiness());
        assertEquals("NO_GO", dashboard.phase11ProductionReadiness());
        assertTrue(dashboard.activationBlockedByNoGo());

        IamM55PolicyChangeRequestEntity pendingPolicy = IamM55PolicyChangeRequestEntity.builder()
                .id(4L).requestCode("M55-1").scopeType("PLATFORM").requestKind(PolicyRequestKind.POLICY_UPDATE)
                .policyKey("HIR_IAM_BASELINE_POLICY").targetVersion("V1.1.0").conditionsJson("{}")
                .impactSummary("Impact").justification("Just").requestedState("PENDING").approvedState("PENDING")
                .publishedState("NOT_PUBLISHED").effectiveState("NOT_EFFECTIVE")
                .status(PolicyRequestStatus.PENDING_APPROVAL).requesterId(101L).correlationId("c1")
                .requestedAt(now).version(0L).build();
        when(m55Repo.findById(4L)).thenReturn(Optional.of(pendingPolicy));
        when(m55Repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BulkApprovalResult result = hubService.bulkDecide(
                new BulkApprovalRequest(
                        List.of(
                                new BulkApprovalDecisionItem("M55_POLICY", 4L, 0L),
                                new BulkApprovalDecisionItem("UNKNOWN_MOD", 99L, 0L)
                        ),
                        true,
                        "Bulk review",
                        "corr-bulk"
                ),
                approver
        );
        assertEquals(2, result.totalRequested());
        assertEquals(1, result.succeeded());
        assertEquals(1, result.failed());
    }
}
