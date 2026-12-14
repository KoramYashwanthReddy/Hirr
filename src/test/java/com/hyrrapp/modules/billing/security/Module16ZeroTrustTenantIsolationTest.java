package com.hyrrapp.modules.billing.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.*;
import com.hyrrapp.config.redis.CacheAsideService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.gateway.SanitizedHeaderHttpServletRequestWrapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.controller.RefundCustomerController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 16 Test Suite: Zero-Trust Billing Access Control & Tenant Isolation.
 * Validates:
 * 1. Zero-trust identity and fail-closed authentication.
 * 2. Fail-closed tenant context resolution in TenantAuthorizationService & TenantContextFilter.
 * 3. Prevention of ThreadLocal context leakage across threads and filter invocations.
 * 4. API Gateway identity/header stripping while treating X-Company-ID only as an untrusted tenant selector.
 * 5. Strict resource ownership and anti-IDOR checks (invoices, subscriptions, transactions, billing accounts).
 * 6. Administrative privilege separation (Company Owner vs Admin vs Recruiter / Interviewer vs Platform Super Admin).
 * 7. Redis cache tenant isolation barrier.
 * 8. Customer refund isolation.
 * 9. Security audit telemetry recording for denials and privileged operations.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 16: Zero-Trust Billing Access Control & Tenant Isolation")
public class Module16ZeroTrustTenantIsolationTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private BillingSecurityAuthorizationAuditRepository securityAuditRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private TenantSecurityAuditLogger tenantSecurityAuditLogger;

    @Mock
    private TenantAuthorizationService tenantAuthorizationService;

    @Mock
    private CacheService cacheService;

    @Mock
    private RefundOrchestrationService refundOrchestrationService;

    private BillingOwnershipGuard billingOwnershipGuard;
    private TenantDataIsolationGuard tenantDataIsolationGuard;
    private TenantContextFilter tenantContextFilter;

    private User companyOwnerUser;
    private User companyAdminUser;
    private User recruiterUser;
    private User otherTenantUser;
    private User individualUser;
    private User platformAdminUser;
    private User superAdminUser;

    private Company companyA;
    private Company companyB;

    private Authentication companyOwnerAuth;
    private Authentication companyAdminAuth;
    private Authentication recruiterAuth;
    private Authentication otherTenantAuth;
    private Authentication individualAuth;
    private Authentication platformAdminAuth;

    @BeforeEach
    void setUp() throws Exception {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
        MDC.clear();

        // Instantiate BillingOwnershipGuard and inject security audit repository
        billingOwnershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        Field secAuditField = BillingOwnershipGuard.class.getDeclaredField("securityAuditRepository");
        secAuditField.setAccessible(true);
        secAuditField.set(billingOwnershipGuard, securityAuditRepository);

        tenantDataIsolationGuard = new TenantDataIsolationGuard(tenantSecurityAuditLogger);
        tenantContextFilter = new TenantContextFilter(tenantAuthorizationService);

        // Setup Entities
        companyA = Company.builder().id(100L).name("Acme Corp").status("ACTIVE").build();
        companyB = Company.builder().id(200L).name("Beta Industries").status("ACTIVE").build();

        companyOwnerUser = User.builder().id(1L).email("owner@acme.com").role(Role.USER).build();
        companyAdminUser = User.builder().id(2L).email("admin@acme.com").role(Role.USER).build();
        recruiterUser = User.builder().id(3L).email("recruiter@acme.com").role(Role.USER).build();
        otherTenantUser = User.builder().id(4L).email("user@beta.com").role(Role.USER).build();
        individualUser = User.builder().id(5L).email("indiv@example.com").role(Role.USER).build();
        platformAdminUser = User.builder().id(99L).email("admin@hyrrapp.com").role(Role.ADMIN).build();
        superAdminUser = User.builder().id(100L).email("super@hyrrapp.com").role(Role.SUPER_ADMIN).build();

        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(companyOwnerUser));
        when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(companyAdminUser));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("user@beta.com")).thenReturn(Optional.of(otherTenantUser));
        when(userRepository.findByEmail("indiv@example.com")).thenReturn(Optional.of(individualUser));
        when(userRepository.findByEmail("admin@hyrrapp.com")).thenReturn(Optional.of(platformAdminUser));
        when(userRepository.findByEmail("super@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));

        companyOwnerAuth = createAuth(companyOwnerUser);
        companyAdminAuth = createAuth(companyAdminUser);
        recruiterAuth = createAuth(recruiterUser);
        otherTenantAuth = createAuth(otherTenantUser);
        individualAuth = createAuth(individualUser);
        platformAdminAuth = createAuth(platformAdminUser);

        // Configure company memberships
        CompanyMember ownerMember = CompanyMember.builder()
                .id(1L).company(companyA).user(companyOwnerUser).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
        CompanyMember adminMember = CompanyMember.builder()
                .id(2L).company(companyA).user(companyAdminUser).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build();
        CompanyMember recruiterMember = CompanyMember.builder()
                .id(3L).company(companyA).user(recruiterUser).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
        CompanyMember otherMember = CompanyMember.builder()
                .id(4L).company(companyB).user(otherTenantUser).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();

        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 1L)).thenReturn(Optional.of(ownerMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 2L)).thenReturn(Optional.of(adminMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 3L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, 4L)).thenReturn(Optional.of(otherMember));

        // Cross-tenant attempts return empty
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, 1L)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, 2L)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 4L)).thenReturn(Optional.empty());
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    private Authentication createAuth(User user) {
        String roleStr = "ROLE_" + user.getRole().name();
        return new UsernamePasswordAuthenticationToken(
                user.getEmail(),
                "credentials",
                List.of(new SimpleGrantedAuthority(roleStr))
        );
    }

    // =========================================================================
    // 1. ZERO-TRUST IDENTITY & AUTHENTICATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Zero-Trust Identity & Authentication")
    class IdentityAndAuthenticationTests {

        @Test
        @DisplayName("Unauthenticated requests to billing guard throw TenantAccessViolationException")
        void unauthenticatedBillingRequestsRejected() {
            assertThatThrownBy(() -> billingOwnershipGuard.resolvePrincipal(null))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Authentication is required");

            Authentication unauthenticated = new UsernamePasswordAuthenticationToken("anonymousUser", null);
            assertThatThrownBy(() -> billingOwnershipGuard.resolvePrincipal(unauthenticated))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Authentication is required");
        }

        @Test
        @DisplayName("Valid authentication resolves authoritative user from database")
        void authenticatedIdentityResolvedFromDatabase() {
            User resolved = billingOwnershipGuard.resolvePrincipal(companyOwnerAuth);
            assertThat(resolved).isNotNull();
            assertThat(resolved.getId()).isEqualTo(1L);
            assertThat(resolved.getEmail()).isEqualTo("owner@acme.com");
        }
    }

    // =========================================================================
    // 2. FAIL-CLOSED TENANT RESOLUTION & FILTER TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Fail-Closed Tenant Resolution & Filter Security")
    class TenantResolutionAndFilterTests {

        @Test
        @DisplayName("TenantAuthorizationServiceImpl fails closed when user does not belong to requested tenant")
        void tenantResolutionFailsClosedForUnauthorizedUser() {
            TenantAuthorizationServiceImpl impl = new TenantAuthorizationServiceImpl(
                    companyMemberRepository, companyRepository, userRepository, tenantSecurityAuditLogger
            );

            when(companyRepository.findById(100L)).thenReturn(Optional.of(companyA));
            UserPrincipal otherPrincipal = UserPrincipal.create(otherTenantUser);

            assertThatThrownBy(() -> impl.resolveAndValidateTenant(otherPrincipal, 100L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("do not have active membership");

            verify(tenantSecurityAuditLogger).logTenantEvent(
                    eq(TenantSecurityAuditLogger.EventType.TENANT_ACCESS_DENIED),
                    eq(100L),
                    eq("user@beta.com"),
                    eq(TenantSecurityAuditLogger.Outcome.DENIED),
                    anyString(),
                    any()
            );
        }

        @Test
        @DisplayName("TenantAuthorizationServiceImpl fails closed for inactive or suspended company")
        void tenantResolutionFailsClosedForInactiveCompany() {
            Company suspended = Company.builder().id(300L).name("Suspended Corp").status("SUSPENDED").build();
            when(companyRepository.findById(300L)).thenReturn(Optional.of(suspended));

            TenantAuthorizationServiceImpl impl = new TenantAuthorizationServiceImpl(
                    companyMemberRepository, companyRepository, userRepository, tenantSecurityAuditLogger
            );
            UserPrincipal principal = UserPrincipal.create(companyOwnerUser);

            assertThatThrownBy(() -> impl.resolveAndValidateTenant(principal, 300L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("inactive or suspended");
        }

        @Test
        @DisplayName("TenantContextFilter returns 403 Forbidden when unauthorized explicit tenant is requested")
        void tenantContextFilterBlocksUnauthorizedExplicitTenant() throws ServletException, IOException {
            UserPrincipal principal = UserPrincipal.create(otherTenantUser);
            Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(auth);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/billing/customer/invoices");
            request.setParameter("companyId", "100"); // otherTenantUser tries to request company 100
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            when(tenantAuthorizationService.resolveAndValidateTenant(eq(principal), any(jakarta.servlet.http.HttpServletRequest.class)))
                    .thenThrow(new UnauthorizedException("You do not belong to company 100"));

            tenantContextFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(response.getContentAsString()).contains("Access denied: Unauthorized tenant access");
        }

        @Test
        @DisplayName("TenantContextFilter returns 400 Bad Request on invalid non-numeric tenant ID")
        void tenantContextFilterBlocksMalformedTenantId() throws ServletException, IOException {
            UserPrincipal principal = UserPrincipal.create(companyOwnerUser);
            Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(auth);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/billing/customer/invoices");
            request.setParameter("companyId", "malicious-string-id");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            when(tenantAuthorizationService.resolveAndValidateTenant(eq(principal), any(jakarta.servlet.http.HttpServletRequest.class)))
                    .thenThrow(new BadRequestException("Invalid tenant identifier format: malicious-string-id"));

            tenantContextFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(400);
            assertThat(response.getContentAsString()).contains("Invalid tenant selection");
        }
    }

    // =========================================================================
    // 3. THREADLOCAL CONTEXT ISOLATION & CLEANUP TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. ThreadLocal Context Cleanup & Leak Prevention")
    class ThreadLocalContextCleanupTests {

        @Test
        @DisplayName("TenantContextFilter clears TenantContextHolder and MDC even when filter chain throws")
        void tenantContextHolderAlwaysClearedInFinally() throws Exception {
            UserPrincipal principal = UserPrincipal.create(companyOwnerUser);
            Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
            SecurityContextHolder.getContext().setAuthentication(auth);

            TenantContextDescriptor descriptor = TenantContextDescriptor.builder()
                    .tenantId(100L)
                    .tenantName("Acme Corp")
                    .userId(1L)
                    .userEmail("owner@acme.com")
                    .tenantRole(CompanyRole.COMPANY_OWNER)
                    .build();

            when(tenantAuthorizationService.resolveAndValidateTenant(eq(principal), any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(descriptor);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/billing/account/100");
            request.addHeader("X-Company-ID", "100");
            MockHttpServletResponse response = new MockHttpServletResponse();

            FilterChain failingChain = (req, res) -> {
                // Verify context was present inside chain
                assertThat(TenantContextHolder.getTenantId()).isEqualTo(100L);
                assertThat(MDC.get("tenantId")).isEqualTo("100");
                throw new RuntimeException("Simulated controller error");
            };

            assertThatThrownBy(() -> tenantContextFilter.doFilter(request, response, failingChain))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessage("Simulated controller error");

            // Guarantee context is completely cleared after filter exit
            assertThat(TenantContextHolder.getContext()).isNull();
            assertThat(TenantContextHolder.getTenantId()).isNull();
            assertThat(MDC.get("tenantId")).isNull();
        }
    }

    // =========================================================================
    // 4. API GATEWAY HEADER SANITIZATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. API Gateway Untrusted Header Sanitization")
    class GatewayHeaderSanitizationTests {

        @Test
        @DisplayName("SanitizedHeaderHttpServletRequestWrapper strips forged identity and tenant headers")
        void gatewayWrapperStripsUntrustedHeaders() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("X-Tenant-ID", "999");
            request.addHeader("X-Company-ID", "999");
            request.addHeader("X-User-ID", "666");
            request.addHeader("X-User-Roles", "SUPER_ADMIN");
            request.addHeader("X-Company-Roles", "COMPANY_OWNER");
            request.addHeader("X-Tenant-Roles", "COMPANY_OWNER");
            request.addHeader("X-Organization-ID", "999");
            request.addHeader("X-Internal-Service-Key", "forged-secret");
            request.addHeader("X-Caller-Service", "internal-gateway");
            request.addHeader("Authorization", "Bearer valid-token");
            request.addHeader("Content-Type", "application/json");

            SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);

            // Untrusted external headers must be stripped
            assertThat(wrapper.getHeader("X-Tenant-ID")).isNull();
            assertThat(wrapper.getHeader("X-Company-ID")).isEqualTo("999");
            assertThat(wrapper.getHeader("X-User-ID")).isNull();
            assertThat(wrapper.getHeader("X-User-Roles")).isNull();
            assertThat(wrapper.getHeader("X-Company-Roles")).isNull();
            assertThat(wrapper.getHeader("X-Tenant-Roles")).isNull();
            assertThat(wrapper.getHeader("X-Organization-ID")).isNull();
            assertThat(wrapper.getHeader("X-Internal-Service-Key")).isNull();
            assertThat(wrapper.getHeader("X-Caller-Service")).isNull();

            // Legitimate headers must be preserved
            assertThat(wrapper.getHeader("Authorization")).isEqualTo("Bearer valid-token");
            assertThat(wrapper.getHeader("Content-Type")).isEqualTo("application/json");
        }

        @Test
        @DisplayName("SanitizedHeaderHttpServletRequestWrapper strips CRLF control characters from header values")
        void gatewayWrapperStripsCrlfInjection() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Custom-Tracking-Header", "Value1\r\nInjected-Header: evil\nValue2");

            SanitizedHeaderHttpServletRequestWrapper wrapper = new SanitizedHeaderHttpServletRequestWrapper(request);
            String sanitized = wrapper.getHeader("Custom-Tracking-Header");

            assertThat(sanitized).doesNotContain("\r");
            assertThat(sanitized).doesNotContain("\n");
            assertThat(sanitized).isEqualTo("Value1Injected-Header: evilValue2");
        }
    }

    // =========================================================================
    // 5. RESOURCE OWNERSHIP & ANTI-IDOR TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Resource Ownership & Anti-IDOR Enforcement")
    class ResourceOwnershipAndAntiIdorTests {

        @Test
        @DisplayName("Tenant A cannot access Tenant B company invoice")
        void tenantACannotAccessTenantBInvoice() {
            InvoiceEntity invoiceB = InvoiceEntity.builder()
                    .id(501L)
                    .companyId(200L) // Tenant B
                    .invoiceNumber("INV-2026-0001")
                    .totalAmount(new BigDecimal("500.00"))
                    .build();

            when(invoiceRepository.findById(501L)).thenReturn(Optional.of(invoiceB));

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessInvoice(companyAdminAuth, 501L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You are not an active member of this company");

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertThat(audit.getOutcome()).isEqualTo("DENIED_UNAUTHORIZED_TENANT");
            assertThat(audit.getResourceType()).isEqualTo("COMPANY");
            assertThat(audit.getTenantId()).isEqualTo("200");
        }

        @Test
        @DisplayName("Tenant A cannot access Tenant B company subscription")
        void tenantACannotAccessTenantBSubscription() {
            SubscriptionEntity subB = SubscriptionEntity.builder()
                    .id(801L)
                    .companyId(200L) // Tenant B
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            when(subscriptionRepository.findById(801L)).thenReturn(Optional.of(subB));

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessSubscription(companyOwnerAuth, 801L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You are not an active member of this company");
        }

        @Test
        @DisplayName("Tenant A cannot access Tenant B payment transaction")
        void tenantACannotAccessTenantBTransaction() {
            PaymentTransactionEntity txB = PaymentTransactionEntity.builder()
                    .id(901L)
                    .customerId(200L) // Tenant B
                    .customerType(PlanAudience.COMPANY)
                    .transactionNo("TXN-2026-0099")
                    .amount(new BigDecimal("1000.00"))
                    .build();

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessTransaction(companyOwnerAuth, txB))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You are not an active member of this company");
        }

        @Test
        @DisplayName("Individual user cannot access another individual user's billing account (IDOR defense)")
        void individualCannotAccessAnotherUserBillingAccount() {
            BillingAccountEntity accountOther = BillingAccountEntity.builder()
                    .id(77L)
                    .userId(999L) // Another individual
                    .accountType(BillingAccountType.INDIVIDUAL)
                    .billingEmail("stranger@example.com")
                    .build();

            when(billingAccountRepository.findById(77L)).thenReturn(Optional.of(accountOther));

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessBillingAccount(individualAuth, 77L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You do not own this billing account");

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertThat(audit.getOutcome()).isEqualTo("DENIED_IDOR_ATTEMPT");
        }

        @Test
        @DisplayName("Individual user cannot access another individual user's invoice")
        void individualCannotAccessAnotherUserInvoice() {
            InvoiceEntity indivInvoice = InvoiceEntity.builder()
                    .id(301L)
                    .userId(999L) // Another user
                    .invoiceNumber("INV-INDIV-001")
                    .build();

            when(invoiceRepository.findById(301L)).thenReturn(Optional.of(indivInvoice));

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessInvoice(individualAuth, 301L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You do not own this invoice");
        }
    }

    // =========================================================================
    // 6. ROLE-BASED ADMINISTRATIVE PRIVILEGE SEPARATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("6. Role-Based Privilege Separation")
    class PrivilegeSeparationTests {

        @Test
        @DisplayName("Recruiter role is strictly forbidden from accessing company billing account")
        void recruiterForbiddenFromCompanyBillingAccount() {
            BillingAccountEntity accountA = BillingAccountEntity.builder()
                    .id(10L)
                    .companyId(100L)
                    .accountType(BillingAccountType.COMPANY)
                    .build();

            when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(accountA));

            assertThatThrownBy(() -> billingOwnershipGuard.assertCanAccessBillingAccount(recruiterAuth, 10L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Your company role is not authorized to view billing details");

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertThat(audit.getOutcome()).isEqualTo("DENIED_INSUFFICIENT_ROLE");
        }

        @Test
        @DisplayName("Company Admin cannot perform owner-restricted billing operations")
        void companyAdminCannotPerformOwnerRestrictedOperations() {
            assertThatThrownBy(() -> billingOwnershipGuard.assertCompanyOwner(companyAdminAuth, 100L))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("Only the Company Owner can perform this billing action");

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertThat(audit.getOutcome()).isEqualTo("DENIED_INSUFFICIENT_ROLE");
            assertThat(audit.getDenialReason()).contains("not COMPANY_OWNER");
        }

        @Test
        @DisplayName("Company Owner succeeds for billing access and management")
        void companyOwnerAllowedToAccessAndManage() {
            BillingAccountEntity accountA = BillingAccountEntity.builder()
                    .id(10L)
                    .companyId(100L)
                    .accountType(BillingAccountType.COMPANY)
                    .build();

            when(billingAccountRepository.findById(10L)).thenReturn(Optional.of(accountA));

            BillingAccountEntity result = billingOwnershipGuard.assertCanManageBillingAccount(companyOwnerAuth, 10L);
            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(10L);

            // Owner can also execute owner-restricted operations
            billingOwnershipGuard.assertCompanyOwner(companyOwnerAuth, 100L);
        }

        @Test
        @DisplayName("Platform Admin has authorized privileged cross-tenant access with audit logging")
        void platformAdminHasAuditedPrivilegedAccess() {
            BillingAccountEntity accountB = BillingAccountEntity.builder()
                    .id(20L)
                    .companyId(200L)
                    .accountType(BillingAccountType.COMPANY)
                    .build();

            when(billingAccountRepository.findById(20L)).thenReturn(Optional.of(accountB));

            BillingAccountEntity result = billingOwnershipGuard.assertCanAccessBillingAccount(platformAdminAuth, 20L);
            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(20L);

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertThat(audit.getOutcome()).isEqualTo("ALLOWED_PRIVILEGED_ADMIN");
        }
    }

    // =========================================================================
    // 7. REDIS CACHE TENANT ISOLATION BARRIER TESTS
    // =========================================================================
    @Nested
    @DisplayName("7. Redis Cache Tenant Isolation Barrier")
    class RedisCacheIsolationTests {

        @Test
        @DisplayName("TenantDataIsolationGuard throws ResourceNotFoundException on cross-tenant data access")
        void tenantDataIsolationGuardThrowsNotFoundOnMismatch() {
            TenantContextDescriptor descriptorA = TenantContextDescriptor.builder()
                    .tenantId(100L)
                    .tenantName("Acme Corp")
                    .userEmail("admin@acme.com")
                    .tenantRole(CompanyRole.COMPANY_ADMIN)
                    .build();
            TenantContextHolder.setContext(descriptorA);

            // Resource belongs to Company 200, but caller is in Company 100
            assertThatThrownBy(() -> tenantDataIsolationGuard.assertBelongsToTenant(200L, "Invoice", 501L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Invoice")
                    .hasMessageContaining("501");

            verify(tenantSecurityAuditLogger).logTenantEvent(
                    eq(TenantSecurityAuditLogger.EventType.TENANT_DATA_ACCESS_DENIED),
                    eq(100L),
                    eq("admin@acme.com"),
                    eq(TenantSecurityAuditLogger.Outcome.SECURITY_ALERT),
                    contains("Cross-tenant access blocked"),
                    isNull()
            );
        }

        @Test
        @DisplayName("CacheAsideService blocks cached items belonging to different tenant")
        void cacheAsideServiceBlocksCrossTenantCachedData() {
            TenantContextDescriptor descriptorA = TenantContextDescriptor.builder()
                    .tenantId(100L)
                    .tenantName("Acme Corp")
                    .userEmail("admin@acme.com")
                    .tenantRole(CompanyRole.COMPANY_ADMIN)
                    .build();
            TenantContextHolder.setContext(descriptorA);

            when(cacheService.isAvailable()).thenReturn(true);
            when(cacheService.get("invoice:501", String.class)).thenReturn(Optional.of("cached-invoice-data"));

            CacheAsideService cacheAsideService = new CacheAsideService(cacheService, null, tenantDataIsolationGuard);

            // Cached item belongs to tenant 200, caller is tenant 100
            assertThatThrownBy(() -> cacheAsideService.getOrLoadWithTenantGuard(
                    "invoices",
                    "invoice:501",
                    Duration.ofMinutes(10),
                    String.class,
                    200L, // Belongs to Tenant B
                    "Invoice",
                    501L,
                    () -> Optional.of("db-invoice-data")
            )).isInstanceOf(ResourceNotFoundException.class);
        }
    }

    // =========================================================================
    // 8. CUSTOMER REFUND CONTROLLER ISOLATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("8. Customer Refund Isolation")
    class CustomerRefundIsolationTests {

        @Test
        @DisplayName("RefundCustomerController denies access when user does not belong to specified company")
        void refundHistoryDeniesUnauthorizedCompany() {
            RefundCustomerController controller = new RefundCustomerController(
                    refundOrchestrationService,
                    billingOwnershipGuard,
                    billingAccountRepository,
                    paymentTransactionRepository
            );

            // User from Acme attempts to query Beta Industries (company 200) refund history
            assertThatThrownBy(() -> controller.getRefundHistory(null, 200L, companyOwnerAuth))
                    .isInstanceOf(TenantAccessViolationException.class)
                    .hasMessageContaining("You are not an active member of this company");
        }

        @Test
        @DisplayName("RefundCustomerController safely returns empty list when user has no billing account")
        void refundHistoryReturnsEmptyListWhenNoAccountExists() {
            RefundCustomerController controller = new RefundCustomerController(
                    refundOrchestrationService,
                    billingOwnershipGuard,
                    billingAccountRepository,
                    paymentTransactionRepository
            );

            when(billingAccountRepository.findByUserIdAndAccountType(5L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.empty());

            var response = controller.getRefundHistory(null, null, individualAuth);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).isEmpty();
            verifyNoInteractions(refundOrchestrationService);
        }
    }
}

