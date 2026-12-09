package com.hyrrapp.modules.company;

import com.hyrrapp.common.communication.InternalServiceRequestInterceptor;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.*;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = TenantContextAndCrossServiceAuthorizationTest.TenantTestApplication.class)
@ActiveProfiles("test")
public class TenantContextAndCrossServiceAuthorizationTest {

    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackages = "com.hyrrapp")
    @EnableJpaRepositories(basePackageClasses = {
            UserRepository.class, CompanyRepository.class, CompanyMemberRepository.class
    })
    @Import({TenantAuthorizationServiceImpl.class, TenantContextFilter.class,
            TenantDataIsolationGuard.class, TenantSecurityAuditLogger.class, RedisKeyService.class})
    static class TenantTestApplication {
        @Bean
        PasswordEncoder passwordEncoder() {
            return new BCryptPasswordEncoder();
        }
    }

    @Autowired
    private TenantAuthorizationService tenantAuthorizationService;

    @Autowired
    private TenantDataIsolationGuard tenantDataIsolationGuard;

    @Autowired
    private TenantContextFilter tenantContextFilter;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RedisKeyService redisKeyService;

    private Company companyA;
    private Company companyB;
    private User recruiterUser;
    private User outsiderUser;
    private User adminUser;

    @BeforeEach
    void setUp() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        // 1. Setup Companies
        companyA = companyRepository.save(Company.builder()
                .name("Alpha Corp")
                .domain("alpha.com")
                .status("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Corp")
                .domain("beta.com")
                .status("APPROVED")
                .build());

        // 2. Setup Recruiter in Company A
        recruiterUser = userRepository.save(User.builder()
                .name("Recruiter Alice")
                .firstName("Alice")
                .lastName("Recruiter")
                .email("alice.recruiter@alpha.com")
                .password(passwordEncoder.encode("SecretPass123!"))
                .role(Role.USER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 3. Setup Outsider (Only in Company B)
        outsiderUser = userRepository.save(User.builder()
                .name("Bob Outsider")
                .firstName("Bob")
                .lastName("Outsider")
                .email("bob.outsider@beta.com")
                .password(passwordEncoder.encode("SecretPass123!"))
                .role(Role.USER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(outsiderUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Setup Platform Admin
        adminUser = userRepository.save(User.builder()
                .name("Super Admin")
                .firstName("Super")
                .lastName("Admin")
                .email("super.admin@hyrrapp.internal")
                .password(passwordEncoder.encode("AdminPass123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Module 11.2 & 11.3: Active member resolves trusted tenant context and tenant-scoped role")
    void testActiveCompanyMemberResolvesTenantContext() {
        UserPrincipal principal = UserPrincipal.create(recruiterUser);

        TenantContextDescriptor descriptor = tenantAuthorizationService.resolveAndValidateTenant(principal, companyA.getId());

        assertThat(descriptor).isNotNull();
        assertThat(descriptor.getTenantId()).isEqualTo(companyA.getId());
        assertThat(descriptor.getTenantName()).isEqualTo("Alpha Corp");
        assertThat(descriptor.getTenantRole()).isEqualTo(CompanyRole.RECRUITER);
        assertThat(descriptor.isGlobalAdmin()).isFalse();
    }

    @Test
    @DisplayName("Module 11.2 & 11.5: User attempting access to unauthorized company is rejected")
    void testUnauthorizedUserAttemptingAccessToCompanyIsRejected() {
        // Recruiter Alice belongs to Company A, but attempts to access Company B
        UserPrincipal principal = UserPrincipal.create(recruiterUser);

        assertThatThrownBy(() -> tenantAuthorizationService.resolveAndValidateTenant(principal, companyB.getId()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("You do not have active membership in company ID " + companyB.getId());
    }

    @Test
    @DisplayName("Module 11.2 & 11.3: Inactive/suspended company membership is rejected")
    void testInactiveOrSuspendedMembershipIsRejected() {
        // Create suspended member in Company A
        User suspendedUser = userRepository.save(User.builder()
                .name("Suspended Sam")
                .firstName("Sam")
                .lastName("Suspended")
                .email("sam.suspended@alpha.com")
                .password(passwordEncoder.encode("SecretPass123!"))
                .role(Role.USER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(suspendedUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build());

        UserPrincipal principal = UserPrincipal.create(suspendedUser);

        assertThatThrownBy(() -> tenantAuthorizationService.resolveAndValidateTenant(principal, companyA.getId()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("You do not have active membership in company ID " + companyA.getId());
    }

    @Test
    @DisplayName("Module 11.7: Platform role cannot substitute for tenant membership")
    void testPlatformSuperAdminRequiresTenantMembership() {
        UserPrincipal adminPrincipal = UserPrincipal.create(adminUser);

        assertThatThrownBy(() -> tenantAuthorizationService.resolveAndValidateTenant(adminPrincipal, companyA.getId()))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Module 11.4: TenantContextHolder ThreadLocal isolation and guaranteed cleanup")
    void testTenantContextHolderThreadLocalIsolationAndCleanup() throws Exception {
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(companyA.getId())
                .tenantName("Alpha Corp")
                .userEmail("alice.recruiter@alpha.com")
                .tenantRole(CompanyRole.RECRUITER)
                .globalAdmin(false)
                .build();

        TenantContextHolder.setContext(descriptor);
        assertThat(TenantContextHolder.getTenantId()).isEqualTo(companyA.getId());
        assertThat(InternalTenantContext.getTenantId()).isEqualTo(String.valueOf(companyA.getId()));

        // Check concurrent thread isolation
        AtomicReference<Long> otherThreadTenant = new AtomicReference<>();
        Thread worker = new Thread(() -> otherThreadTenant.set(TenantContextHolder.getTenantId()));
        worker.start();
        worker.join();

        assertThat(otherThreadTenant.get()).isNull();

        // Verify cleanup
        TenantContextHolder.clear();
        assertThat(TenantContextHolder.getTenantId()).isNull();
        assertThat(InternalTenantContext.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Module 11.5: TenantDataIsolationGuard blocks cross-tenant data access")
    void testTenantDataIsolationGuardBlocksCrossTenantAccess() {
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(companyA.getId())
                .tenantName("Alpha Corp")
                .userEmail("alice.recruiter@alpha.com")
                .globalAdmin(false)
                .build();

        TenantContextHolder.setContext(descriptor);

        // Accessing resource belonging to Company B throws ResourceNotFoundException
        assertThatThrownBy(() -> tenantDataIsolationGuard.assertBelongsToTenant(companyB.getId(), "JobPosting", 88L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Module 11.5: TenantDataIsolationGuard permits matching tenant data access")
    void testTenantDataIsolationGuardPermitsMatchingTenantAccess() {
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(companyA.getId())
                .tenantName("Alpha Corp")
                .userEmail("alice.recruiter@alpha.com")
                .globalAdmin(false)
                .build();

        TenantContextHolder.setContext(descriptor);

        // Accessing resource belonging to Company A succeeds
        tenantDataIsolationGuard.assertBelongsToTenant(companyA.getId(), "JobPosting", 42L);
    }

    @Test
    @DisplayName("Module 11.6: Cross-service tenant context propagation via InternalTenantContext & Interceptor")
    void testCrossServiceTenantPropagationCoordination() throws Exception {
        TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                .tenantId(companyA.getId())
                .tenantName("Alpha Corp")
                .userEmail("alice.recruiter@alpha.com")
                .globalAdmin(false)
                .build();

        TenantContextHolder.setContext(descriptor);

        // Verify InternalTenantContext is synchronized
        assertThat(InternalTenantContext.getTenantId()).isEqualTo(String.valueOf(companyA.getId()));

        // Simulate internal request interceptor
        InternalServiceRequestInterceptor interceptor = new InternalServiceRequestInterceptor("recruitment-service", "secret-internal-key");
        MockClientHttpRequest request = new MockClientHttpRequest(org.springframework.http.HttpMethod.GET, URI.create("http://localhost:8080/internal/ping"));
        ClientHttpRequestExecution execution = (req, body) -> null;

        interceptor.intercept(request, new byte[0], execution);

        assertThat(request.getHeaders().getFirst(InternalTenantContext.HEADER_TENANT_ID)).isEqualTo(String.valueOf(companyA.getId()));
        assertThat(request.getHeaders().getFirst(InternalTenantContext.HEADER_CALLER_SERVICE)).isEqualTo("recruitment-service");
    }

    @Test
    @DisplayName("Module 11.9: Redis cache key tenant isolation")
    void testRedisCacheKeyTenantIsolation() {
        String keyA = redisKeyService.getCompanyJobKey(companyA.getId(), 50L);
        String keyB = redisKeyService.getCompanyJobKey(companyB.getId(), 50L);

        assertThat(keyA).isEqualTo("hirr:company:" + companyA.getId() + ":job:50");
        assertThat(keyB).isEqualTo("hirr:company:" + companyB.getId() + ":job:50");
        assertThat(keyA).isNotEqualTo(keyB);
    }

    @Test
    @DisplayName("Module 11.4: TenantContextFilter rejects unauthorized tenant-scoped endpoint requests")
    void testTenantContextFilterRejectsUnauthorizedTenantScopedPath() throws Exception {
        UserPrincipal principal = UserPrincipal.create(recruiterUser);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        // Recruiter Alice tries to call /api/recruiter/candidates with Company B header
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/recruiter/candidates");
        request.addHeader("X-Company-ID", String.valueOf(companyB.getId()));
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        tenantContextFilter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Access denied");

        // Verify context is clean after filter completion
        assertThat(TenantContextHolder.getTenantId()).isNull();
    }

    @Test
    @DisplayName("Tenant selectors must agree across headers, parameters, and path")
    void testConflictingTenantSelectorsAreRejected() {
        UserPrincipal principal = UserPrincipal.create(recruiterUser);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/company/" + companyA.getId() + "/profile");
        request.addHeader("X-Company-ID", String.valueOf(companyA.getId()));
        request.addParameter("tenantId", String.valueOf(companyB.getId()));

        assertThatThrownBy(() -> tenantAuthorizationService.resolveAndValidateTenant(principal, request))
                .isInstanceOf(com.hyrrapp.common.exception.BadRequestException.class)
                .hasMessageContaining("Conflicting tenant identifiers");
    }

}
