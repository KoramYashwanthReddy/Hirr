package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.impl.IntegrationAuthorizationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.entity.CompanyRolePermission;
import com.hyrrapp.modules.company.repository.CompanyRolePermissionRepository;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.permission.dto.RoleIntegrationPermissionsDto;
import com.hyrrapp.modules.integration.permission.dto.UpdateRoleIntegrationPermissionsRequest;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IntegrationAuthorizationServiceTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRolePermissionRepository rolePermissionRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @InjectMocks
    private IntegrationAuthorizationServiceImpl authorizationService;

    private UserPrincipal superAdminPrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal companyAdminPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal regularUserPrincipal;

    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        companyA = Company.builder().id(101L).name("Acme Corp").build();
        companyB = Company.builder().id(202L).name("Beta Corp").build();

        superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .enabled(true)
                .build();

        companyOwnerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("owner@acme.com")
                .role(Role.USER)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .enabled(true)
                .build();

        companyAdminPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("admin@acme.com")
                .role(Role.USER)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .enabled(true)
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(4L)
                .email("recruiter@acme.com")
                .role(Role.USER)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .enabled(true)
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(5L)
                .email("candidate@gmail.com")
                .role(Role.USER)
                .authorities(Set.of(new SimpleGrantedAuthority("ROLE_USER")))
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("SuperAdmin has all capabilities across PLATFORM, COMPANY, and SYSTEM scopes")
    void testSuperAdminAccess() {
        assertThat(authorizationService.canAccessScope(superAdminPrincipal, IntegrationScope.PLATFORM, null)).isTrue();
        assertThat(authorizationService.canAccessScope(superAdminPrincipal, IntegrationScope.SYSTEM, null)).isTrue();
        assertThat(authorizationService.canAccessScope(superAdminPrincipal, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasCapability(superAdminPrincipal, IntegrationCapability.MANAGE_PLATFORM_SETTINGS, IntegrationScope.PLATFORM, null)).isTrue();
        assertThat(authorizationService.canTriggerAudit(superAdminPrincipal)).isTrue();
    }

    @Test
    @DisplayName("Company Owner has full access to their company scope, but denied PLATFORM and SYSTEM scopes")
    void testCompanyOwnerAccess() {
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(2L).build()).company(companyA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()));

        assertThat(authorizationService.canAccessScope(companyOwnerPrincipal, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.MANAGE_COMPANY_SETTINGS, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.MANAGE_POLICIES, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.canTriggerAudit(companyOwnerPrincipal)).isTrue();

        // Must NOT access PLATFORM or SYSTEM scope
        assertThat(authorizationService.canAccessScope(companyOwnerPrincipal, IntegrationScope.PLATFORM, null)).isFalse();
        assertThat(authorizationService.canAccessScope(companyOwnerPrincipal, IntegrationScope.SYSTEM, null)).isFalse();
    }

    @Test
    @DisplayName("Cross-Company isolation: Company Owner of Acme cannot access Beta Corp integrations")
    void testCrossCompanyIsolation() {
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 202L)).thenReturn(Optional.empty());

        assertThat(authorizationService.canAccessScope(companyOwnerPrincipal, IntegrationScope.COMPANY, 202L)).isFalse();
        assertThat(authorizationService.hasCapability(companyOwnerPrincipal, IntegrationCapability.VIEW_DETAILS, IntegrationScope.COMPANY, 202L)).isFalse();
    }

    @Test
    @DisplayName("Recruiter can view catalog and test connection within company, but cannot modify company policies")
    void testRecruiterCapabilities() {
        when(companyMemberRepository.findByUserIdAndCompanyId(4L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(4L).build()).company(companyA).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));

        assertThat(authorizationService.hasCapability(recruiterPrincipal, IntegrationCapability.VIEW_CATALOG, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasCapability(recruiterPrincipal, IntegrationCapability.TEST_CONNECTION, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasCapability(recruiterPrincipal, IntegrationCapability.MANAGE_COMPANY_SETTINGS, IntegrationScope.COMPANY, 101L)).isFalse();
        assertThat(authorizationService.hasCapability(recruiterPrincipal, IntegrationCapability.MANAGE_POLICIES, IntegrationScope.COMPANY, 101L)).isFalse();
    }

    @Test
    @DisplayName("Individual User has access only to PERSONAL_USER scope")
    void testIndividualUserScope() {
        assertThat(authorizationService.canAccessScope(regularUserPrincipal, IntegrationScope.PERSONAL_USER, null)).isTrue();
        assertThat(authorizationService.canAccessScope(regularUserPrincipal, IntegrationScope.COMPANY, 101L)).isFalse();
        assertThat(authorizationService.canAccessScope(regularUserPrincipal, IntegrationScope.PLATFORM, null)).isFalse();
        assertThat(authorizationService.hasCapability(regularUserPrincipal, IntegrationCapability.CONNECT_ACCOUNT, IntegrationScope.PERSONAL_USER, null)).isTrue();
        assertThat(authorizationService.hasCapability(regularUserPrincipal, IntegrationCapability.MANAGE_PLATFORM_SETTINGS, IntegrationScope.PLATFORM, null)).isFalse();
        assertThat(authorizationService.canTriggerAudit(regularUserPrincipal)).isFalse();
    }

    @Test
    @DisplayName("Module 12: SuperAdmin has all canonical IntegrationPermissions across scopes")
    void testSuperAdminCanonicalPermissions() {
        assertThat(authorizationService.hasPermission(superAdminPrincipal, IntegrationPermission.INTEGRATION_PLATFORM_ADMIN, IntegrationScope.PLATFORM, null)).isTrue();
        assertThat(authorizationService.hasPermission(superAdminPrincipal, IntegrationPermission.INTEGRATION_CATALOG_MANAGE, IntegrationScope.PLATFORM, null)).isTrue();
        assertThat(authorizationService.hasPermission(superAdminPrincipal, IntegrationPermission.INTEGRATION_INSTANCE_READ, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasPermission(superAdminPrincipal, IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE, IntegrationScope.COMPANY, 101L)).isTrue();
    }

    @Test
    @DisplayName("Module 12: Company Owner has company permissions but strictly denied platform-restricted permissions")
    void testCompanyOwnerPermissionBoundaries() {
        when(companyMemberRepository.findByUserIdAndCompanyId(2L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(2L).build()).company(companyA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()));

        // Company Owner has all company-scope integration permissions
        assertThat(authorizationService.hasPermission(companyOwnerPrincipal, IntegrationPermission.INTEGRATION_INSTANCE_READ, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasPermission(companyOwnerPrincipal, IntegrationPermission.INTEGRATION_CONNECT, IntegrationScope.COMPANY, 101L)).isTrue();
        assertThat(authorizationService.hasPermission(companyOwnerPrincipal, IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE, IntegrationScope.COMPANY, 101L)).isTrue();

        // Platform-restricted permissions must be strictly denied
        assertThat(authorizationService.hasPermission(companyOwnerPrincipal, IntegrationPermission.INTEGRATION_PLATFORM_ADMIN, IntegrationScope.PLATFORM, null)).isFalse();
        assertThat(authorizationService.hasPermission(companyOwnerPrincipal, IntegrationPermission.INTEGRATION_CATALOG_MANAGE, IntegrationScope.PLATFORM, null)).isFalse();
    }

    @Test
    @DisplayName("Module 12: Custom role permissions override default permissions for Company Role")
    void testCustomRolePermissionOverride() {
        when(companyMemberRepository.findByUserIdAndCompanyId(4L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(4L).build()).company(companyA).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));

        // Initially recruiter does NOT have credential management
        assertThat(authorizationService.hasPermission(recruiterPrincipal, IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE, IntegrationScope.COMPANY, 101L)).isFalse();

        // When company has customized recruiter role with credential manage permission
        CompanyRolePermission customPerm = CompanyRolePermission.builder()
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .permissions("INTEGRATION_CATALOG_READ,INTEGRATION_INSTANCE_READ,INTEGRATION_CREDENTIAL_MANAGE")
                .active(true)
                .build();
        when(rolePermissionRepository.findByCompanyIdAndRole(101L, CompanyRole.RECRUITER))
                .thenReturn(Optional.of(customPerm));

        assertThat(authorizationService.hasPermission(recruiterPrincipal, IntegrationPermission.INTEGRATION_CREDENTIAL_MANAGE, IntegrationScope.COMPANY, 101L)).isTrue();
    }

    @Test
    @DisplayName("Module 12: getCompanyRolePermissions retrieves configured roles for Company Admin")
    void testGetCompanyRolePermissionsSuccess() {
        when(companyMemberRepository.findByUserIdAndCompanyId(3L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(3L).build()).company(companyA).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMemberRepository.findByCompanyId(101L))
                .thenReturn(List.of(
                        CompanyMember.builder().user(User.builder().id(2L).name("Owner Alice").build()).company(companyA).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build(),
                        CompanyMember.builder().user(User.builder().id(3L).name("Admin Bob").build()).company(companyA).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()
                ));

        List<RoleIntegrationPermissionsDto> dtos = authorizationService.getCompanyRolePermissions(companyAdminPrincipal, 101L);

        assertThat(dtos).isNotEmpty();
        assertThat(dtos.stream().anyMatch(d -> "SUPER_ADMIN".equals(d.getRole()))).isTrue();
        assertThat(dtos.stream().anyMatch(d -> "COMPANY_OWNER".equals(d.getRole()))).isTrue();
        assertThat(dtos.stream().anyMatch(d -> "RECRUITER".equals(d.getRole()))).isTrue();

        RoleIntegrationPermissionsDto ownerDto = dtos.stream().filter(d -> "COMPANY_OWNER".equals(d.getRole())).findFirst().orElseThrow();
        assertThat(ownerDto.isConfigurable()).isFalse(); // Owner permissions are immutable

        RoleIntegrationPermissionsDto recruiterDto = dtos.stream().filter(d -> "RECRUITER".equals(d.getRole())).findFirst().orElseThrow();
        assertThat(recruiterDto.isConfigurable()).isTrue();
    }

    @Test
    @DisplayName("Module 12: getCompanyRolePermissions throws AccessDeniedException when caller is not member of company")
    void testGetCompanyRolePermissionsDeniedForNonMember() {
        when(companyMemberRepository.findByUserIdAndCompanyId(5L, 101L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authorizationService.getCompanyRolePermissions(regularUserPrincipal, 101L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");
    }

    @Test
    @DisplayName("Module 12: updateCompanyRolePermissions rejects modifying COMPANY_OWNER role")
    void testUpdateCompanyOwnerRoleRejected() {
        when(companyMemberRepository.findByUserIdAndCompanyId(3L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(3L).build()).company(companyA).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));

        UpdateRoleIntegrationPermissionsRequest req = UpdateRoleIntegrationPermissionsRequest.builder()
                .role(CompanyRole.COMPANY_OWNER)
                .permissions(Set.of(IntegrationPermission.INTEGRATION_INSTANCE_READ))
                .reason("Attempting modification of owner")
                .build();

        assertThatThrownBy(() -> authorizationService.updateCompanyRolePermissions(companyAdminPrincipal, 101L, req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("immutable root policies");
    }

    @Test
    @DisplayName("Module 12: updateCompanyRolePermissions successfully updates RECRUITER permissions and strips platform-restricted permissions")
    void testUpdateRecruiterRoleSuccessWithEscalationPrevention() {
        when(companyMemberRepository.findByUserIdAndCompanyId(3L, 101L))
                .thenReturn(Optional.of(CompanyMember.builder().user(User.builder().id(3L).build()).company(companyA).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyRepository.findById(101L)).thenReturn(Optional.of(companyA));
        when(rolePermissionRepository.findByCompanyIdAndRole(101L, CompanyRole.RECRUITER)).thenReturn(Optional.empty());

        UpdateRoleIntegrationPermissionsRequest req = UpdateRoleIntegrationPermissionsRequest.builder()
                .role(CompanyRole.RECRUITER)
                .permissions(Set.of(
                        IntegrationPermission.INTEGRATION_INSTANCE_READ,
                        IntegrationPermission.INTEGRATION_CONNECT,
                        IntegrationPermission.INTEGRATION_PLATFORM_ADMIN, // Must be stripped!
                        IntegrationPermission.INTEGRATION_CATALOG_MANAGE  // Must be stripped!
                ))
                .reason("Enable recruiters to connect ATS")
                .build();

        RoleIntegrationPermissionsDto updated = authorizationService.updateCompanyRolePermissions(companyAdminPrincipal, 101L, req);

        assertThat(updated.getPermissions()).contains(IntegrationPermission.INTEGRATION_INSTANCE_READ, IntegrationPermission.INTEGRATION_CONNECT);
        // Ensure platform restricted permissions were stripped
        assertThat(updated.getPermissions()).doesNotContain(IntegrationPermission.INTEGRATION_PLATFORM_ADMIN, IntegrationPermission.INTEGRATION_CATALOG_MANAGE);

        verify(rolePermissionRepository).save(any(CompanyRolePermission.class));
        verify(activityLogRepository).save(any(IntegrationActivityLog.class));
    }
}
