package com.hyrrapp.common.tenant;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantScopedAuthoritiesTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
        TenantContextHolder.clear();
    }

    @Test
    void usesOnlyTheVerifiedCompanyRoleDuringTheRequest() throws Exception {
        TenantAuthorizationService tenantService = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(tenantService);
        UserPrincipal principal = principalWithRoles("ROLE_USER", "ROLE_COMPANY_OWNER", "ROLE_INTERVIEWER");
        Authentication original = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(original);
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/company/22/tenant/profile");
        request.addHeader("X-Company-ID", "22");
        when(tenantService.resolveAndValidateTenant(eq(principal), eq(request)))
                .thenReturn(tenant(22L, CompanyRole.INTERVIEWER));
        AtomicBoolean invoked = new AtomicBoolean();
        FilterChain chain = (req, res) -> {
            invoked.set(true);
            Authentication scoped = SecurityContextHolder.getContext().getAuthentication();
            assertThat(scoped.getAuthorities()).extracting("authority")
                    .containsExactlyInAnyOrder("ROLE_USER", "ROLE_INTERVIEWER");
            assertThat(((UserPrincipal) scoped.getPrincipal()).getAuthorities())
                    .extracting("authority").containsExactlyInAnyOrder("ROLE_USER", "ROLE_INTERVIEWER");
            assertThat(TenantContextHolder.getTenantId()).isEqualTo(22L);
        };

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(invoked).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(original);
        assertThat(TenantContextHolder.getTenantId()).isNull();
        verify(tenantService).resolveAndValidateTenant(principal, request);
    }

    @Test
    void doesNotCarryTheOtherCompanyRoleWhenSwitchingCompanies() throws Exception {
        TenantAuthorizationService tenantService = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(tenantService);
        UserPrincipal principal = principalWithRoles("ROLE_USER", "ROLE_COMPANY_OWNER", "ROLE_INTERVIEWER");
        Authentication original = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(original);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/11/tenant");
        when(tenantService.resolveAndValidateTenant(eq(principal), eq(request)))
                .thenReturn(tenant(11L, CompanyRole.COMPANY_OWNER));

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) ->
                assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                        .extracting("authority").containsExactlyInAnyOrder("ROLE_USER", "ROLE_COMPANY_OWNER"));

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(original);
    }

    @Test
    void rejectsAnUnverifiedTenantBeforeTheApplicationRuns() throws Exception {
        TenantAuthorizationService tenantService = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(tenantService);
        UserPrincipal principal = principalWithRoles("ROLE_COMPANY_OWNER");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/22/tenant");
        when(tenantService.resolveAndValidateTenant(eq(principal), eq(request)))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("not a member"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean invoked = new AtomicBoolean();

        filter.doFilter(request, response, (req, res) -> invoked.set(true));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(invoked).isFalse();
        assertThat(TenantContextHolder.getTenantId()).isNull();
    }

    @Test
    void removesEveryCompanyRoleWhenTheRequestHasNoVerifiedTenant() throws Exception {
        TenantAuthorizationService tenantService = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(tenantService);
        UserPrincipal principal = principalWithRoles("ROLE_USER", "ROLE_COMPANY_OWNER", "ROLE_RECRUITER");
        Authentication original = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(original);

        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/profile/me"),
                new MockHttpServletResponse(), (req, res) -> {
                    Authentication scoped = SecurityContextHolder.getContext().getAuthentication();
                    assertThat(scoped.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
                    assertThat(((UserPrincipal) scoped.getPrincipal()).getAuthorities())
                            .extracting("authority").containsExactly("ROLE_USER");
                });

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(original);
    }

    @Test
    void doesNotRestoreAuthenticationClearedByTheApplication() throws Exception {
        TenantAuthorizationService tenantService = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(tenantService);
        UserPrincipal principal = principalWithRoles("ROLE_USER", "ROLE_COMPANY_OWNER");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        filter.doFilter(new MockHttpServletRequest("POST", "/api/auth/logout"),
                new MockHttpServletResponse(), (req, res) -> SecurityContextHolder.clearContext());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private UserPrincipal principalWithRoles(String... roles) {
        return UserPrincipal.builder().id(7L).email("member@example.test").role(Role.USER)
                .enabled(true).accountNonLocked(true).accountNonExpired(true)
                .authorities(List.of(roles).stream().map(SimpleGrantedAuthority::new).toList()).build();
    }

    private TenantContextDescriptor tenant(long id, CompanyRole role) {
        return TenantContextDescriptor.builder().tenantId(id).userId(7L)
                .tenantRole(role).build();
    }
}
