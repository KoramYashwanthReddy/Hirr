package com.hyrrapp.common.tenant;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TenantAuthorityRemediationTest {
    @Mock private CompanyMemberRepository memberships;
    @Mock private CompanyRepository companies;
    @Mock private UserRepository users;
    @Mock private TenantSecurityAuditLogger audit;
    private TenantAuthorizationServiceImpl service;
    private UserPrincipal admin;

    @BeforeEach
    void setUp() {
        service = new TenantAuthorizationServiceImpl(memberships, companies, users, audit);
        admin = UserPrincipal.builder().id(7L).email("admin@example.test").role(Role.SUPER_ADMIN).enabled(true).build();
    }

    @AfterEach
    void cleanup() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void globalAdminWithoutMembershipCannotBecomeTenantAdmin() {
        when(companies.findById(42L)).thenReturn(Optional.of(Company.builder().id(42L).name("Example").status("ACTIVE").build()));
        assertThrows(UnauthorizedException.class, () -> service.requireTenantRole(42L, admin, CompanyRole.COMPANY_ADMIN));
        verify(memberships).findByCompanyIdAndUserId(42L, 7L);
    }

    @Test
    void globalAdminWithRecruiterMembershipCannotClaimOwner() {
        when(companies.findById(42L)).thenReturn(Optional.of(Company.builder().id(42L).name("Example").status("APPROVED").build()));
        when(memberships.findByCompanyIdAndUserId(42L, 7L)).thenReturn(Optional.of(CompanyMember.builder()
                .companyId(42L).userId(7L).status(CompanyMemberStatus.ACTIVE).role(CompanyRole.RECRUITER).build()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.requireTenantRole(42L, admin, CompanyRole.COMPANY_OWNER));
        assertDoesNotThrow(() -> service.requireTenantRole(42L, admin, CompanyRole.RECRUITER));
    }

    @Test
    void contextGlobalFlagDoesNotImplyAnyTenantRole() {
        TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(42L).globalAdmin(true).build());
        assertFalse(TenantContextHolder.hasTenantRole(CompanyRole.COMPANY_OWNER));
    }

    @Test
    void ambiguousMembershipsRequireSelection() {
        when(memberships.findByUserId(7L)).thenReturn(List.of(
                CompanyMember.builder().companyId(42L).status(CompanyMemberStatus.ACTIVE).build(),
                CompanyMember.builder().companyId(43L).status(CompanyMemberStatus.ACTIVE).build()));
        assertThrows(BadRequestException.class, () -> service.resolveAndValidateTenant(admin, new MockHttpServletRequest()));
        verifyNoInteractions(companies);
    }

    @Test
    void nonPositiveSelectorIsRejectedBeforeQueries() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/settings");
        request.addHeader("X-Company-ID", "0");
        assertThrows(BadRequestException.class, () -> service.resolveAndValidateTenant(admin, request));
        verifyNoInteractions(companies, memberships);
    }

    @Test
    void strictRouteWithoutContextNeverReachesController() throws Exception {
        TenantAuthorizationService resolver = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(resolver);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean called = new AtomicBoolean();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/company/settings"), response, (req, res) -> called.set(true));
        assertEquals(403, response.getStatus());
        assertFalse(called.get());
        assertNull(TenantContextHolder.getContext());
    }

    @Test
    void personalRouteDoesNotResolveUnrelatedCompanyPreference() throws Exception {
        TenantAuthorizationService resolver = mock(TenantAuthorizationService.class);
        TenantContextFilter filter = new TenantContextFilter(resolver);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        AtomicBoolean called = new AtomicBoolean();
        filter.doFilter(new MockHttpServletRequest("GET", "/api/auth/me"), new MockHttpServletResponse(), (req, res) -> called.set(true));
        assertTrue(called.get());
        verifyNoInteractions(resolver);
    }

    @Test
    void tenantResolutionFailureNeverFallsThroughAndClearsContext() throws Exception {
        TenantAuthorizationService resolver = mock(TenantAuthorizationService.class);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/me");
        request.addHeader("X-Company-ID", "42");
        when(resolver.resolveAndValidateTenant(admin, request)).thenAnswer(invocation -> {
            TenantContextHolder.setContext(TenantContextDescriptor.builder().tenantId(42L).build());
            throw new IllegalStateException("Synthetic dependency failure");
        });
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean called = new AtomicBoolean();
        new TenantContextFilter(resolver).doFilter(request, response, (req, res) -> called.set(true));
        assertFalse(called.get());
        assertEquals(403, response.getStatus());
        assertFalse(response.getContentAsString().contains("Synthetic"));
        assertNull(TenantContextHolder.getTenantId());
    }

    @Test
    void conflictingSelectorsFailBeforeDatabaseRead() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/42/settings");
        request.addHeader("X-Company-ID", "43");
        assertThrows(BadRequestException.class, () -> service.resolveAndValidateTenant(admin, request));
        verifyNoInteractions(companies, memberships);
    }

    @Test
    void repeatedOrEmptySelectorsFailBeforeDatabaseRead() {
        MockHttpServletRequest repeatedHeader = new MockHttpServletRequest("GET", "/api/company/42/settings");
        repeatedHeader.addHeader("X-Company-ID", "42");
        repeatedHeader.addHeader("X-Company-ID", "43");
        assertThrows(BadRequestException.class, () -> service.resolveAndValidateTenant(admin, repeatedHeader));

        MockHttpServletRequest repeatedParameter = new MockHttpServletRequest("GET", "/api/company/42/settings");
        repeatedParameter.addParameter("companyId", "42", "43");
        assertThrows(BadRequestException.class, () -> service.resolveAndValidateTenant(admin, repeatedParameter));

        MockHttpServletRequest emptyHeader = new MockHttpServletRequest("GET", "/api/auth/me");
        emptyHeader.addHeader("X-Company-ID", " ");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reachedApplication = new AtomicBoolean();
        assertDoesNotThrow(() -> new TenantContextFilter(service).doFilter(emptyHeader, response,
                (req, res) -> reachedApplication.set(true)));
        assertEquals(400, response.getStatus());
        assertFalse(reachedApplication.get());
        verifyNoInteractions(companies, memberships);
    }

    @Test
    void malformedSelectorIsRejectedWithoutReflectingClientInput() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/settings");
        request.addHeader("X-Company-ID", "malicious\r\nvalue");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reachedApplication = new AtomicBoolean();

        new TenantContextFilter(service).doFilter(request, response,
                (req, res) -> reachedApplication.set(true));

        assertEquals(400, response.getStatus());
        assertFalse(reachedApplication.get());
        assertFalse(response.getContentAsString().contains("malicious"));
        verifyNoInteractions(companies, memberships);
    }

    @Test
    void verifiedTenantRoleReplacesStaleRolesAcrossRequestsAndPathSelectors() throws Exception {
        UserPrincipal stalePrincipal = UserPrincipal.builder().id(7L).email("member@example.test")
                .role(Role.USER).enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"),
                        new SimpleGrantedAuthority("ROLE_COMPANY_OWNER"))).build();
        when(companies.findById(42L)).thenReturn(Optional.of(
                Company.builder().id(42L).name("Example").status("ACTIVE").build()));
        when(memberships.findByCompanyIdAndUserId(42L, 7L)).thenReturn(Optional.of(
                CompanyMember.builder().companyId(42L).userId(7L)
                        .status(CompanyMemberStatus.ACTIVE).role(CompanyRole.RECRUITER).build()));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                stalePrincipal, null, stalePrincipal.getAuthorities()));
        TenantContextFilter filter = new TenantContextFilter(service);
        MockHttpServletRequest allowed = new MockHttpServletRequest("GET", "/api/v1/billing/company/42/invoices");
        filter.doFilter(allowed, new MockHttpServletResponse(), (req, res) -> {
            assertEquals(42L, TenantContextHolder.getTenantId());
            assertEquals(List.of("ROLE_RECRUITER", "ROLE_USER"),
                    SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                            .map(a -> a.getAuthority()).sorted().toList());
        });
        assertNull(TenantContextHolder.getTenantId());

        MockHttpServletRequest mismatched = new MockHttpServletRequest("GET", "/api/v1/billing/company/42/invoices");
        mismatched.addHeader("X-Company-ID", "43");
        MockHttpServletResponse denied = new MockHttpServletResponse();
        AtomicBoolean reachedApplication = new AtomicBoolean();
        filter.doFilter(mismatched, denied, (req, res) -> reachedApplication.set(true));
        assertEquals(400, denied.getStatus());
        assertFalse(reachedApplication.get());
        assertNull(TenantContextHolder.getTenantId());
    }
}
