package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.controller.CreditCustomerController;
import com.hyrrapp.modules.billing.controller.CustomerQuotaController;
import com.hyrrapp.modules.billing.controller.SuperAdminAuthorizationAuditController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.ledger.CreditBalanceResponseDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.ledger.service.CreditBalanceService;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus;
import com.hyrrapp.modules.billing.permission.repository.BillingPermissionAssignmentRepository;
import com.hyrrapp.modules.billing.quota.QuotaEvaluationService;
import com.hyrrapp.modules.billing.quota.dto.QuotaReservationDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.InvoiceRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.security.*;
import com.hyrrapp.modules.billing.security.dto.BillingSecurityAuditMetricsDto;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 41: Subscription API Authorization & Ownership Enforcement Security Tests")
public class SubscriptionApiAuthorizationAndOwnershipSecurityTest {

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
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private BillingPermissionAssignmentRepository permissionAssignmentRepository;

    @Mock
    private BillingSecurityAuthorizationAuditRepository securityAuditRepository;

    @Mock
    private QuotaEvaluationService quotaEvaluationService;

    @Mock
    private CreditBalanceService creditBalanceService;

    @Mock
    private Authentication authUserA;

    @Mock
    private Authentication authUserB;

    @Mock
    private Authentication authAdmin;

    @Mock
    private Authentication authAnonymous;

    private BillingOwnershipGuard billingOwnershipGuard;
    private SubscriptionAuthorizationServiceImpl authorizationService;
    private CustomerQuotaController quotaController;
    private CreditCustomerController creditController;
    private SuperAdminAuthorizationAuditController superAdminAuditController;

    private User userA;
    private User userB;
    private User superAdmin;

    private SubscriptionEntity subUserA;
    private SubscriptionEntity subUserB;

    private BillingAccountEntity accountUserA;
    private BillingAccountEntity accountUserB;
    private BillingAccountEntity companyAccount;

    private InvoiceEntity invoiceUserA;
    private InvoiceEntity invoiceUserB;

    @BeforeEach
    void setUp() throws Exception {
        userA = User.builder().id(101L).email("userA@hyrrapp.com").role(Role.USER).build();
        userB = User.builder().id(102L).email("userB@hyrrapp.com").role(Role.USER).build();
        superAdmin = User.builder().id(999L).email("admin@hyrrapp.com").role(Role.SUPER_ADMIN).build();

        when(authUserA.getName()).thenReturn("userA@hyrrapp.com");
        when(authUserA.isAuthenticated()).thenReturn(true);
        when(userRepository.findByEmail("usera@hyrrapp.com")).thenReturn(Optional.of(userA));

        when(authUserB.getName()).thenReturn("userB@hyrrapp.com");
        when(authUserB.isAuthenticated()).thenReturn(true);
        when(userRepository.findByEmail("userb@hyrrapp.com")).thenReturn(Optional.of(userB));

        when(authAdmin.getName()).thenReturn("admin@hyrrapp.com");
        when(authAdmin.isAuthenticated()).thenReturn(true);
        when(userRepository.findByEmail("admin@hyrrapp.com")).thenReturn(Optional.of(superAdmin));

        when(authAnonymous.getName()).thenReturn("anonymousUser");
        when(authAnonymous.isAuthenticated()).thenReturn(false);

        // Guard initialization
        billingOwnershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        // Inject optional autowired repositories via reflection
        Field permField = BillingOwnershipGuard.class.getDeclaredField("permissionAssignmentRepository");
        permField.setAccessible(true);
        permField.set(billingOwnershipGuard, permissionAssignmentRepository);

        Field auditField = BillingOwnershipGuard.class.getDeclaredField("securityAuditRepository");
        auditField.setAccessible(true);
        auditField.set(billingOwnershipGuard, securityAuditRepository);

        // Authorization Service initialization
        authorizationService = new SubscriptionAuthorizationServiceImpl(billingOwnershipGuard);
        Field authSecAuditField = SubscriptionAuthorizationServiceImpl.class.getDeclaredField("securityAuditRepository");
        authSecAuditField.setAccessible(true);
        authSecAuditField.set(authorizationService, securityAuditRepository);

        // Controllers initialization
        quotaController = new CustomerQuotaController(quotaEvaluationService, authorizationService);
        creditController = new CreditCustomerController(creditBalanceService, billingOwnershipGuard, billingAccountRepository);
        superAdminAuditController = new SuperAdminAuthorizationAuditController(securityAuditRepository);

        // Mock entities
        subUserA = SubscriptionEntity.builder().id(501L).userId(101L).billingAccountId(201L).status(SubscriptionStatus.ACTIVE).build();
        subUserB = SubscriptionEntity.builder().id(502L).userId(102L).billingAccountId(202L).status(SubscriptionStatus.ACTIVE).build();
        when(subscriptionRepository.findById(501L)).thenReturn(Optional.of(subUserA));
        when(subscriptionRepository.findById(502L)).thenReturn(Optional.of(subUserB));

        accountUserA = BillingAccountEntity.builder().id(201L).userId(101L).accountType(BillingAccountType.INDIVIDUAL).build();
        accountUserB = BillingAccountEntity.builder().id(202L).userId(102L).accountType(BillingAccountType.INDIVIDUAL).build();
        companyAccount = BillingAccountEntity.builder().id(301L).companyId(888L).accountType(BillingAccountType.COMPANY).build();
        when(billingAccountRepository.findById(201L)).thenReturn(Optional.of(accountUserA));
        when(billingAccountRepository.findById(202L)).thenReturn(Optional.of(accountUserB));
        when(billingAccountRepository.findById(301L)).thenReturn(Optional.of(companyAccount));

        invoiceUserA = InvoiceEntity.builder().id(701L).userId(101L).invoiceNumber("INV-001").build();
        invoiceUserB = InvoiceEntity.builder().id(702L).userId(102L).invoiceNumber("INV-002").build();
        when(invoiceRepository.findById(701L)).thenReturn(Optional.of(invoiceUserA));
        when(invoiceRepository.findById(702L)).thenReturn(Optional.of(invoiceUserB));
    }

    @Nested
    @DisplayName("1. Authentication Context & Fail-Closed Principal Resolution")
    class AuthenticationTests {

        @Test
        @DisplayName("Anonymous or null authentication throws TenantAccessViolationException")
        void anonymousAuthenticationFailsClosed() {
            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.resolvePrincipal(authAnonymous));

            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.resolvePrincipal(null));
        }

        @Test
        @DisplayName("Valid authenticated principal is resolved accurately")
        void validAuthenticationResolvesUser() {
            User resolved = authorizationService.resolvePrincipal(authUserA);
            assertNotNull(resolved);
            assertEquals(101L, resolved.getId());
            assertEquals("userA@hyrrapp.com", resolved.getEmail());
        }
    }

    @Nested
    @DisplayName("2. Subscription IDOR / BOLA Prevention")
    class SubscriptionOwnershipTests {

        @Test
        @DisplayName("User A cannot access User B's subscription (IDOR attempt rejected & audited)")
        void userCannotAccessOtherUserSubscription() {
            TenantAccessViolationException ex = assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanAccessSubscription(authUserA, 502L, "READ_SUBSCRIPTION"));

            assertTrue(ex.getMessage().contains("Access denied"));

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            BillingSecurityAuthorizationAuditEntity audit = captor.getValue();
            assertEquals("DENIED_IDOR_ATTEMPT", audit.getOutcome());
            assertEquals("userA@hyrrapp.com", audit.getActorEmail());
            assertEquals("502", audit.getResourceId());
        }

        @Test
        @DisplayName("User A can access their own subscription without violation")
        void userCanAccessOwnSubscription() {
            SubscriptionEntity sub = authorizationService.assertCanAccessSubscription(authUserA, 501L, "READ_SUBSCRIPTION");
            assertNotNull(sub);
            assertEquals(501L, sub.getId());
        }

        @Test
        @DisplayName("User A cannot manage (cancel/renew) User B's subscription")
        void userCannotManageOtherUserSubscription() {
            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanManageSubscription(authUserA, 502L, "CANCEL_SUBSCRIPTION"));
        }
    }

    @Nested
    @DisplayName("3. Billing Account & Invoice IDOR Protection")
    class AccountAndInvoiceOwnershipTests {

        @Test
        @DisplayName("User A cannot access User B's billing account")
        void userCannotAccessOtherUserBillingAccount() {
            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanAccessBillingAccount(authUserA, 202L, "VIEW_BILLING_ACCOUNT"));
        }

        @Test
        @DisplayName("User A cannot access or download User B's invoice PDF")
        void userCannotAccessOtherUserInvoice() {
            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanAccessInvoice(authUserA, 702L, "DOWNLOAD_INVOICE_PDF"));
        }

        @Test
        @DisplayName("User A can access their own invoice")
        void userCanAccessOwnInvoice() {
            InvoiceEntity inv = authorizationService.assertCanAccessInvoice(authUserA, 701L, "VIEW_INVOICE");
            assertNotNull(inv);
            assertEquals(701L, inv.getId());
        }
    }

    @Nested
    @DisplayName("4. Quota and Credit Wallet IDOR Protection (Vulnerability Remediation)")
    class QuotaAndCreditVulnerabilityTests {

        @Test
        @DisplayName("Remediated: User A cannot release User B's quota reservations")
        void userCannotReleaseOtherUserQuota() {
            // When User A calls releaseReservation for billing account 202 (owned by User B), it must be denied!
            assertThrows(TenantAccessViolationException.class, () ->
                    quotaController.releaseReservation("RES-KEY-123", 202L, "API_CALLS", "Test release", authUserA));

            verify(quotaEvaluationService, never()).releaseReservation(anyString(), anyLong(), anyString(), anyString());
        }

        @Test
        @DisplayName("User A can release their own quota reservation")
        void userCanReleaseOwnQuota() {
            when(quotaEvaluationService.releaseReservation(anyString(), eq(201L), anyString(), any()))
                    .thenReturn(QuotaReservationDto.builder()
                            .reservationKey("RES-KEY-123")
                            .status(com.hyrrapp.modules.billing.quota.QuotaReservationStatus.RELEASED)
                            .releasedAt(LocalDateTime.now())
                            .build());

            ResponseEntity<ApiResponse<QuotaReservationDto>> response =
                    quotaController.releaseReservation("RES-KEY-123", 201L, "API_CALLS", "Test release", authUserA);

            assertNotNull(response);
            assertEquals(com.hyrrapp.modules.billing.quota.QuotaReservationStatus.RELEASED, response.getBody().getData().getStatus());
        }

        @Test
        @DisplayName("Remediated: User A cannot query User B's credit balance via query param")
        void userCannotQueryOtherUserCreditBalance() {
            // Calling getBalance with billingAccountId=202 (owned by User B) must be denied!
            assertThrows(TenantAccessViolationException.class, () ->
                    creditController.getBalance(202L, null, "USD", authUserA));

            verify(creditBalanceService, never()).getBalance(eq(202L), anyString(), any());
        }

        @Test
        @DisplayName("Remediated: User A cannot query User B's credit history via query param")
        void userCannotQueryOtherUserCreditHistory() {
            // Calling getHistory with billingAccountId=202 (owned by User B) must be denied!
            assertThrows(TenantAccessViolationException.class, () ->
                    creditController.getHistory(202L, null, 0, 20, authUserA));

            verify(creditBalanceService, never()).getLedgerHistory(eq(202L), anyInt(), anyInt(), any());
        }
    }

    @Nested
    @DisplayName("5. Organization Billing & Tenant Role Isolation")
    class OrganizationTenantIsolationTests {

        @Test
        @DisplayName("Recruiter or Interviewer role cannot view or manage company billing")
        void nonAdminMemberCannotAccessCompanyBilling() {
            CompanyMember recruiter = CompanyMember.builder()
                    .id(1L)
                    .company(Company.builder().id(888L).build())
                    .user(userA)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(888L, 101L))
                    .thenReturn(Optional.of(recruiter));

            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanAccessCompanyBilling(authUserA, 888L, "VIEW_COMPANY_BILLING"));
        }

        @Test
        @DisplayName("Inactive or revoked member is rejected from company billing")
        void revokedMemberCannotAccessCompanyBilling() {
            CompanyMember revokedOwner = CompanyMember.builder()
                    .id(2L)
                    .company(Company.builder().id(888L).build())
                    .user(userA)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.SUSPENDED)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(888L, 101L))
                    .thenReturn(Optional.of(revokedOwner));

            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertCanAccessCompanyBilling(authUserA, 888L, "VIEW_COMPANY_BILLING"));
        }

        @Test
        @DisplayName("Company Owner has full access to company billing")
        void companyOwnerCanAccessCompanyBilling() {
            CompanyMember owner = CompanyMember.builder()
                    .id(3L)
                    .company(Company.builder().id(888L).build())
                    .user(userA)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(888L, 101L))
                    .thenReturn(Optional.of(owner));

            assertDoesNotThrow(() ->
                    authorizationService.assertCanAccessCompanyBilling(authUserA, 888L, "VIEW_COMPANY_BILLING"));
        }

        @Test
        @DisplayName("Delegated billing administrator with active permission is granted access")
        void delegatedBillingAdminCanAccess() {
            CompanyMember recruiter = CompanyMember.builder()
                    .id(4L)
                    .company(Company.builder().id(888L).build())
                    .user(userA)
                    .role(CompanyRole.RECRUITER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(888L, 101L))
                    .thenReturn(Optional.of(recruiter));

            when(permissionAssignmentRepository.findByCompanyIdAndUserIdAndStatus(888L, 101L, BillingPermissionAssignmentStatus.ACTIVE))
                    .thenReturn(List.of(mock(com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentEntity.class)));

            when(permissionAssignmentRepository.existsByCompanyIdAndUserIdAndPermissionAndStatus(
                    eq(888L), eq(101L), eq(BillingPermission.BILLING_INVOICE_VIEW), eq(BillingPermissionAssignmentStatus.ACTIVE)))
                    .thenReturn(true);

            assertDoesNotThrow(() ->
                    authorizationService.assertBillingPermission(authUserA, 888L, BillingPermission.BILLING_INVOICE_VIEW, "VIEW_DELEGATED_INVOICES"));
        }
    }

    @Nested
    @DisplayName("6. Super Admin Privileged Operations & Audit Recording")
    class SuperAdminPrivilegedOperationsTests {

        @Test
        @DisplayName("Super Admin can read cross-tenant subscription with privileged audit recorded")
        void superAdminCanReadCrossTenantSubscriptionWithAudit() {
            SubscriptionEntity sub = authorizationService.assertCanAccessSubscription(authAdmin, 501L, "CROSS_TENANT_INSPECT");
            assertNotNull(sub);

            ArgumentCaptor<BillingSecurityAuthorizationAuditEntity> captor =
                    ArgumentCaptor.forClass(BillingSecurityAuthorizationAuditEntity.class);
            verify(securityAuditRepository, atLeastOnce()).save(captor.capture());

            List<BillingSecurityAuthorizationAuditEntity> audits = captor.getAllValues();
            boolean foundPrivileged = audits.stream()
                    .anyMatch(a -> "ALLOWED_PRIVILEGED_ADMIN".equals(a.getOutcome()));
            assertTrue(foundPrivileged);
        }

        @Test
        @DisplayName("Non-admin user cannot assert Super Admin privileges")
        void regularUserCannotAssertSuperAdmin() {
            assertThrows(TenantAccessViolationException.class, () ->
                    authorizationService.assertSuperAdmin(authUserA, "SUPER_ADMIN_CONFIG_CHANGE"));
        }
    }

    @Nested
    @DisplayName("7. Super Admin Security Diagnostics API & Metrics")
    class SuperAdminDiagnosticsApiTests {

        @Test
        @DisplayName("Super Admin can query security authorization metrics and recent audits")
        void superAdminCanQuerySecurityMetrics() {
            when(securityAuditRepository.count()).thenReturn(45L);
            when(securityAuditRepository.countByOutcome("DENIED_IDOR_ATTEMPT")).thenReturn(12L);
            when(securityAuditRepository.countByOutcome("DENIED_UNAUTHORIZED_TENANT")).thenReturn(5L);
            when(securityAuditRepository.countByOutcome("DENIED_INSUFFICIENT_ROLE")).thenReturn(8L);
            when(securityAuditRepository.countByOutcome("DENIED_INSUFFICIENT_PERMISSION")).thenReturn(4L);
            when(securityAuditRepository.countByOutcome("ALLOWED_PRIVILEGED_ADMIN")).thenReturn(16L);
            when(securityAuditRepository.countBySeverity("HIGH")).thenReturn(29L);

            ResponseEntity<ApiResponse<BillingSecurityAuditMetricsDto>> response =
                    superAdminAuditController.getMetrics();

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            BillingSecurityAuditMetricsDto metrics = response.getBody().getData();
            assertEquals(45L, metrics.getTotalEvents());
            assertEquals(12L, metrics.getDeniedIdorAttempts());
            assertEquals(5L, metrics.getDeniedUnauthorizedTenants());
            assertEquals(29L, metrics.getHighSeverityIncidents());
        }

        @Test
        @DisplayName("Super Admin can query filtered security audits")
        void superAdminCanFilterSecurityAudits() {
            BillingSecurityAuthorizationAuditEntity sample = BillingSecurityAuthorizationAuditEntity.builder()
                    .id(1L)
                    .auditId("SEC-AUD-001")
                    .actorEmail("attacker@evil.com")
                    .action("ACCESS_SUBSCRIPTION")
                    .resourceType("SUBSCRIPTION")
                    .resourceId("502")
                    .outcome("DENIED_IDOR_ATTEMPT")
                    .severity("HIGH")
                    .denialReason("IDOR Attempt")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(securityAuditRepository.filterAudits(any(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(new PageImpl<>(List.of(sample), PageRequest.of(0, 20), 1));

            ResponseEntity<ApiResponse<Page<BillingSecurityAuthorizationAuditEntity>>> response =
                    superAdminAuditController.getAudits("DENIED_IDOR_ATTEMPT", null, null, null, null, null, PageRequest.of(0, 20));

            assertNotNull(response);
            assertEquals(1, response.getBody().getData().getTotalElements());
            assertEquals("DENIED_IDOR_ATTEMPT", response.getBody().getData().getContent().get(0).getOutcome());
        }
    }
}
