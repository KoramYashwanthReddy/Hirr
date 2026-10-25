package com.hyrrapp.modules.auth;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.common.tenant.TenantDataIsolationGuard;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;

import java.util.Collections;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 35 — Automated Role & Tenant Isolation Security Verification Test
 */
@SpringBootTest
@ActiveProfiles("test")
public class Module35RoleVerificationAndTenantSecurityTest {

    @Autowired
    private TenantDataIsolationGuard tenantDataIsolationGuard;

    @AfterEach
    public void cleanupTenantContext() {
        TenantContextHolder.clear();
    }

    @Test
    @DisplayName("Module 35: All 9 System Roles and 5 Company Roles are defined and distinct")
    public void testRoleTaxonomyCompleteness() {
        assertThat(Role.values()).contains(
                Role.USER,
                Role.ADMIN,
                Role.SUPER_ADMIN,
                Role.MODERATOR,
                Role.COMPANY_OWNER,
                Role.COMPANY_ADMIN,
                Role.RECRUITER,
                Role.HIRING_MANAGER,
                Role.INTERVIEWER
        );

        assertThat(CompanyRole.values()).contains(
                CompanyRole.COMPANY_OWNER,
                CompanyRole.COMPANY_ADMIN,
                CompanyRole.RECRUITER,
                CompanyRole.HIRING_MANAGER,
                CompanyRole.INTERVIEWER
        );
    }

    @Test
    @DisplayName("Module 35: UserPrincipal maps correct Spring Security Authorities for RBAC")
    public void testUserPrincipalAuthorityMapping() {
        User user = new User();
        user.setId(101L);
        user.setEmail("recruiter@example.com");
        user.setPassword("secret");
        user.setRole(Role.RECRUITER);

        UserPrincipal principal = UserPrincipal.create(user);
        assertThat(principal.getAuthorities())
                .extracting("authority")
                .contains("ROLE_RECRUITER");
    }

    @Test
    @DisplayName("Module 35: TenantDataIsolationGuard permits matching tenant and blocks cross-tenant access")
    public void testTenantIsolationGuardEnforcement() {
        // Given tenant context is set to Company 1
        TenantContextDescriptor tenant1Context = TenantContextDescriptor.builder()
                .tenantId(1L)
                .tenantName("Acme Corp")
                .userEmail("recruiter@tenant1.com")
                .globalAdmin(false)
                .tenantRole(CompanyRole.RECRUITER)
                .build();
        TenantContextHolder.setContext(tenant1Context);

        // Accessing resource owned by Company 1 should succeed without throwing
        tenantDataIsolationGuard.assertBelongsToTenant(1L, "JobPosting", 501L);

        // Accessing resource owned by Company 2 must throw ResourceNotFoundException to prevent enumeration
        assertThatThrownBy(() -> tenantDataIsolationGuard.assertBelongsToTenant(2L, "JobPosting", 502L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("JobPosting");
    }

    @Test
    @DisplayName("Module 35: Global Platform Administrators have explicit cross-tenant visibility")
    public void testGlobalAdminCrossTenantAccessPermitted() {
        // Given tenant context belongs to SuperAdmin (globalAdmin = true)
        TenantContextDescriptor adminContext = TenantContextDescriptor.builder()
                .tenantId(null)
                .tenantName("superadmin")
                .userEmail("superadmin@hyrrapp.com")
                .globalAdmin(true)
                .build();
        TenantContextHolder.setContext(adminContext);

        // Global admin can inspect resources across both Company 1 and Company 2
        tenantDataIsolationGuard.assertBelongsToTenant(1L, "CompanyVerificationCase", 101L);
        tenantDataIsolationGuard.assertBelongsToTenant(2L, "CompanyVerificationCase", 202L);
    }
}
