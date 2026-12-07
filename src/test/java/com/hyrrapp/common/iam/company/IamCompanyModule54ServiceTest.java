package com.hyrrapp.common.iam.company;

import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.common.iam.matrix.IamMatrixModels.PermissionCatalogItem;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

import java.util.List;
import java.util.Optional;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class IamCompanyModule54ServiceTest {

    @Mock private TenantAuthorizationService tenantAuthorizationService;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private com.hyrrapp.common.iam.admin.IamAdminActivityHistoryRepository adminActivityRepo;
    @Mock private EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private IamPermissionCatalogService catalogService;
    @Mock private IamM54OrgUnitRepository orgUnitRepository;
    @Mock private IamM54OrgUnitMemberRepository orgUnitMemberRepository;
    @Mock private IamM54CompanyCustomRoleRepository customRoleRepository;
    @Mock private IamM54CompanyGovernanceRequestRepository requestRepository;
    @Mock private IamM54AuditHistoryRepository auditHistoryRepository;

    private IamCompanyAccessService accessService;
    private IamCompanyCustomRoleService customRoleService;
    private IamCompanyOrgGovernanceService orgService;

    private UserPrincipal companyOwner;
    private UserPrincipal companyAdmin;
    private UserPrincipal auditAdmin;
    private UserPrincipal outsider;

    @BeforeEach
    void setUp() {
        IamAdminSecurityService adminSecurity = new IamAdminSecurityService(
                userRepository, tenantAuthorizationService, adminActivityRepo, enterpriseAuditIntegrityService, jdbcTemplate
        );
        IamCompanySecurityService companySecurity = new IamCompanySecurityService(
                tenantAuthorizationService, companyMemberRepository, userRepository, adminSecurity, auditHistoryRepository, enterpriseAuditIntegrityService
        );
        accessService = new IamCompanyAccessService(
                companySecurity, companyMemberRepository, customRoleRepository, orgUnitRepository, requestRepository, auditHistoryRepository, jdbcTemplate
        );
        customRoleService = new IamCompanyCustomRoleService(
                companySecurity, adminSecurity, catalogService, customRoleRepository, requestRepository
        );
        orgService = new IamCompanyOrgGovernanceService(
                companySecurity, orgUnitRepository, orgUnitMemberRepository, companyMemberRepository
        );

        companyOwner = UserPrincipal.builder().id(10L).email("owner@co.test").role(Role.COMPANY_OWNER).enabled(true).build();
        companyAdmin = UserPrincipal.builder().id(20L).email("admin@co.test").role(Role.COMPANY_ADMIN).enabled(true).build();
        auditAdmin = UserPrincipal.builder().id(40L).email("audit@hyrrapp.test").role(Role.AUDIT_ADMIN).enabled(true).build();
        outsider = UserPrincipal.builder().id(99L).email("outsider@co.test").role(Role.CANDIDATE).enabled(true).build();
    }

    @Test
    void enforcesCrossCompanyIsolationAndOwnerOnlyTransfer() {
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 99L)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> accessService.getDashboard(42L, outsider));

        User adminUser = new User(); adminUser.setId(20L); adminUser.setRole(Role.COMPANY_ADMIN); adminUser.setActive(true);
        CompanyMember adminMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(20L)).thenReturn(Optional.of(adminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 20L)).thenReturn(Optional.of(adminMember));

        // COMPANY_ADMIN cannot initiate ownership transfer
        assertThrows(AccessDeniedException.class, () -> accessService.submitOwnershipTransferRequest(
                42L, new OwnershipTransferPayload(30L, "Transfer", "corr-1"), companyAdmin
        ));

        // AUDIT_ADMIN is strictly read-only
        assertThrows(AccessDeniedException.class, () -> accessService.submitOwnershipTransferRequest(
                42L, new OwnershipTransferPayload(30L, "Transfer", "corr-2"), auditAdmin
        ));
    }

    @Test
    void enforcesCompanyPermissionCeilingAndReservedRoleRejection() {
        User ownerUser = new User(); ownerUser.setId(10L); ownerUser.setRole(Role.COMPANY_OWNER); ownerUser.setActive(true);
        CompanyMember ownerMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 10L)).thenReturn(Optional.of(ownerMember));

        // Reserved platform role code rejected
        assertThrows(AccessDeniedException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_CREATE,
                new CustomRoleRequestPayload("SUPER_ADMIN", "Fake Super", "COMPANY", "Desc", List.of(), null, "Just", "corr-1"),
                companyOwner
        ));

        // Protected platform permission rejected
        when(catalogService.buildCatalogItems()).thenReturn(List.of());
        assertThrows(AccessDeniedException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_CREATE,
                new CustomRoleRequestPayload("TALENT_LEAD", "Talent Lead", "COMPANY", "Desc", List.of("iam.boundary.activate"), null, "Just", "corr-2"),
                companyOwner
        ));
    }

    @Test
    void companyCustomRoleRequestsRequireCanonicalDelegablePermissions() {
        User ownerUser = new User(); ownerUser.setId(10L); ownerUser.setRole(Role.COMPANY_OWNER); ownerUser.setActive(true);
        CompanyMember ownerMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 10L)).thenReturn(Optional.of(ownerMember));
        PermissionCatalogItem permitted = new PermissionCatalogItem(
                "perm-1", "jobs.read", "jobs", "jobs", "read", "JOBS", "STANDARD", "REGISTERED",
                false, false, false, null, "Read jobs", "registry", 0L, 0L, 1L);
        when(catalogService.buildCatalogItems()).thenReturn(List.of(permitted));

        assertThrows(AccessDeniedException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_CREATE,
                new CustomRoleRequestPayload("TALENT_LEAD", "Talent Lead", "COMPANY", "Desc", List.of("unknown.permission"), null, "Just", "corr-3"),
                companyOwner));
        assertThrows(BadRequestException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_CREATE,
                new CustomRoleRequestPayload("TALENT_LEAD", "Talent Lead", "COMPANY", "Desc", List.of("jobs.read", "JOBS.READ"), null, "Just", "corr-4"),
                companyOwner));

        when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        customRoleService.submitCustomRoleRequest(42L, CompanyRequestKind.CUSTOM_ROLE_CREATE,
                new CustomRoleRequestPayload("talent_lead", "Talent Lead", "COMPANY", "Desc", List.of("JOBS.READ"), null, "Just", "corr-5"),
                companyOwner);
        var requestCaptor = org.mockito.ArgumentCaptor.forClass(IamM54CompanyGovernanceRequestEntity.class);
        verify(requestRepository).save(requestCaptor.capture());
        assertTrue(requestCaptor.getValue().getPayloadJson().contains("\"roleCode\":\"TALENT_LEAD\""));
        assertTrue(requestCaptor.getValue().getPayloadJson().contains("\"permissionKeys\":[\"jobs.read\"]"));
    }

    @Test
    void customRoleLifecycleRequestsRequireSameTenantSourceAndTarget() {
        User ownerUser = new User(); ownerUser.setId(10L); ownerUser.setRole(Role.COMPANY_OWNER); ownerUser.setActive(true);
        CompanyMember ownerMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 10L)).thenReturn(Optional.of(ownerMember));

        assertThrows(BadRequestException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_UPDATE,
                new CustomRoleRequestPayload("TALENT_LEAD", "Talent Lead", "COMPANY", "Desc", List.of(), null, "Just", "corr-6"),
                companyOwner));
        assertThrows(BadRequestException.class, () -> customRoleService.submitCustomRoleRequest(
                42L, CompanyRequestKind.CUSTOM_ROLE_CLONE,
                new CustomRoleRequestPayload("TALENT_LEAD", "Talent Lead", "COMPANY", "Desc", List.of(), "OTHER_COMPANY_ROLE", "Just", "corr-7"),
                companyOwner));
    }

    @Test
    void blockedExecutionDeclaresNoRollbackForForbiddenResponse() throws Exception {
        var method = IamCompanyAccessService.class.getMethod("executeGovernanceRequest",
                Long.class, long.class, CompanyExecutePayload.class, UserPrincipal.class);
        var attribute = new AnnotationTransactionAttributeSource()
                .getTransactionAttribute(method, IamCompanyAccessService.class);
        assertNotNull(attribute);
        assertFalse(attribute.rollbackOn(new AccessDeniedException("Execution blocked")));
    }

    @Test
    void rejectsCircularOrgHierarchyAndCrossCompanyParent() {
        User ownerUser = new User(); ownerUser.setId(10L); ownerUser.setRole(Role.COMPANY_OWNER); ownerUser.setActive(true);
        CompanyMember ownerMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 10L)).thenReturn(Optional.of(ownerMember));

        // Cross-company parent rejected
        IamM54OrgUnitEntity otherTenantParent = IamM54OrgUnitEntity.builder().id(500L).tenantId(99L).build();
        when(orgUnitRepository.findById(500L)).thenReturn(Optional.of(otherTenantParent));
        assertThrows(AccessDeniedException.class, () -> orgService.createOrgUnit(
                42L, new CreateOrgUnitPayload(500L, OrgUnitType.TEAM, "ENG_A", "Eng A", "Desc", "corr-1"), companyOwner
        ));

        // Circular reparenting rejected
        IamM54OrgUnitEntity u1 = IamM54OrgUnitEntity.builder().id(1L).tenantId(42L).parentUnitId(null).unitCode("ROOT").build();
        IamM54OrgUnitEntity u2 = IamM54OrgUnitEntity.builder().id(2L).tenantId(42L).parentUnitId(1L).unitCode("CHILD").build();
        when(orgUnitRepository.findById(1L)).thenReturn(Optional.of(u1));
        when(orgUnitRepository.findById(2L)).thenReturn(Optional.of(u2));
        when(orgUnitRepository.findByTenantIdOrderByIdAsc(42L)).thenReturn(List.of(u1, u2));

        assertThrows(BadRequestException.class, () -> orgService.reparentOrgUnit(42L, 1L, 2L, "corr-cyc", companyOwner));
    }

    @Test
    void enforcesApprovalSeparationAndFailClosedExecution() {
        User ownerUser = new User(); ownerUser.setId(10L); ownerUser.setRole(Role.COMPANY_OWNER); ownerUser.setActive(true);
        User adminUser = new User(); adminUser.setId(20L); adminUser.setRole(Role.COMPANY_ADMIN); adminUser.setActive(true);
        CompanyMember ownerMember = CompanyMember.builder().id(1L).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        CompanyMember adminMember = CompanyMember.builder().id(2L).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build();
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(userRepository.findById(20L)).thenReturn(Optional.of(adminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 10L)).thenReturn(Optional.of(ownerMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(42L, 20L)).thenReturn(Optional.of(adminMember));

        IamM54CompanyGovernanceRequestEntity pending = IamM54CompanyGovernanceRequestEntity.builder()
                .id(8L)
                .requestCode("IAM-M54-CR-8")
                .tenantId(42L)
                .requestKind(CompanyRequestKind.CUSTOM_ROLE_CREATE)
                .targetIdentifier("TALENT_LEAD")
                .payloadJson("{}")
                .impactSummary("Create custom role")
                .justification("Needed")
                .requestedState("REQUESTED")
                .approvedState("PENDING")
                .executionState("NOT_EXECUTED")
                .effectiveState("NOT_EFFECTIVE")
                .status(CompanyRequestStatus.PENDING_APPROVAL)
                .requesterId(10L)
                .correlationId("corr-8")
                .version(0L)
                .build();

        when(requestRepository.findById(8L)).thenReturn(Optional.of(pending));
        when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(AccessDeniedException.class, () -> accessService.decideGovernanceRequest(
                42L, 8L, new CompanyDecisionPayload(0L, true, "Self", "corr-s"), companyOwner
        ));
        assertThrows(BadRequestException.class, () -> accessService.decideGovernanceRequest(
                42L, 8L, new CompanyDecisionPayload(99L, true, "Stale", "corr-st"), companyAdmin
        ));

        var approved = accessService.decideGovernanceRequest(
                42L, 8L, new CompanyDecisionPayload(0L, true, "Approved", "corr-ok"), companyAdmin
        );
        assertEquals(CompanyRequestStatus.APPROVED, approved.status());

        User sysUser = new User(); sysUser.setId(30L); sysUser.setRole(Role.SYSTEM_ADMIN); sysUser.setActive(true);
        UserPrincipal sysPrincipal = UserPrincipal.builder().id(30L).email("sys@hyrrapp.test").role(Role.SYSTEM_ADMIN).enabled(true).build();
        when(userRepository.findById(30L)).thenReturn(Optional.of(sysUser));

        assertThrows(AccessDeniedException.class, () -> accessService.executeGovernanceRequest(
                42L, 8L, new CompanyExecutePayload(0L, "Execute", "corr-exec"), sysPrincipal
        ));
        assertEquals(CompanyRequestStatus.EXECUTION_BLOCKED, pending.getStatus());
    }
}
