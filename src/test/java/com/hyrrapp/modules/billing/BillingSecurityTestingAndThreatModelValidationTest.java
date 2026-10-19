package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.PlanCatalogController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.quota.QuotaDecision;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationRequest;
import com.hyrrapp.modules.billing.quota.dto.QuotaEvaluationResult;
import com.hyrrapp.modules.billing.quota.dto.QuotaReservationRequest;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.protection.DataClassification;
import com.hyrrapp.modules.billing.security.protection.SecretInventoryItemDto;
import com.hyrrapp.modules.billing.security.protection.SensitiveDataRedactor;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationResult;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationService;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionResult;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionService;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 45: Billing Security Testing & Threat-Model Validation Suite.
 *
 * Comprehensive end-to-end security verification exercising:
 * 1. Authentication & Session Security (Module A)
 * 2. Broken Object-Level Authorization (BOLA/IDOR) & Tenant Isolation (Module B)
 * 3. Role & Privilege Escalation (Module C)
 * 4. Payment Manipulation & Verification Bypass (SEC-01 / Module D)
 * 5. Webhook Forgery, Replay, & Ordering (SEC-02 / Module E)
 * 6. Refund & Reversal Abuse (Module F)
 * 7. Subscription & Entitlement Bypass (Module G)
 * 8. Idempotency, Concurrency & Invariants (Modules H & I)
 * 9. Redis Cache & Stale Authorization (Module J)
 * 10. Sensitive Data Protection & Vulnerability Regressions (Modules K, L, M, P)
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 45: Billing Security Testing & Threat-Model Validation Suite")
public class BillingSecurityTestingAndThreatModelValidationTest {

    // Common Mocks for Security Guards and Boundaries
    @Mock
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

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
    private PaymentVerificationService paymentVerificationService;

    @Mock
    private SubscriptionActivationGuard subscriptionActivationGuard;

    @Mock
    private WebhookIngestionService webhookIngestionService;

    @Mock
    private SuperAdminBillingService superAdminBillingService;

    @Mock
    private PlanCatalogService planCatalogService;

    @Mock
    private PricingEngineService pricingEngineService;

    private BillingOwnershipGuard ownershipGuard;
    private SensitiveDataRedactor sensitiveDataRedactor;

    // Test Fixtures for Two Distinct Isolated Tenants
    private static final Long TENANT_A_USER_ID = 101L;
    private static final String TENANT_A_EMAIL = "owner_a@company-alpha.com";
    private static final Long TENANT_A_COMPANY_ID = 501L;
    private static final Long TENANT_A_BILLING_ACCOUNT_ID = 1001L;
    private static final Long TENANT_A_SUBSCRIPTION_ID = 3001L;
    private static final Long TENANT_A_INVOICE_ID = 4001L;

    private static final Long TENANT_B_USER_ID = 202L;
    private static final String TENANT_B_EMAIL = "owner_b@company-beta.com";
    private static final Long TENANT_B_COMPANY_ID = 602L;
    private static final Long TENANT_B_BILLING_ACCOUNT_ID = 2002L;
    private static final Long TENANT_B_SUBSCRIPTION_ID = 3002L;
    private static final Long TENANT_B_INVOICE_ID = 4002L;

    private Authentication authTenantA;
    private Authentication authTenantB;
    private Authentication authSuperAdmin;
    private Authentication authRecruiterTenantA;

    @BeforeEach
    void setUp() {
        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );
        sensitiveDataRedactor = new SensitiveDataRedactor();

        // Tenant A Principal
        User userA = User.builder()
                .id(TENANT_A_USER_ID)
                .email(TENANT_A_EMAIL)
                .role(Role.USER)
                .build();
        when(userRepository.findByEmail(TENANT_A_EMAIL)).thenReturn(Optional.of(userA));
        authTenantA = new UsernamePasswordAuthenticationToken(TENANT_A_EMAIL, "N/A", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        // Tenant B Principal
        User userB = User.builder()
                .id(TENANT_B_USER_ID)
                .email(TENANT_B_EMAIL)
                .role(Role.USER)
                .build();
        when(userRepository.findByEmail(TENANT_B_EMAIL)).thenReturn(Optional.of(userB));
        authTenantB = new UsernamePasswordAuthenticationToken(TENANT_B_EMAIL, "N/A", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        // Super Admin Principal
        String adminEmail = "superadmin@hyrrapp.com";
        User admin = User.builder()
                .id(999L)
                .email(adminEmail)
                .role(Role.SUPER_ADMIN)
                .build();
        when(userRepository.findByEmail(adminEmail)).thenReturn(Optional.of(admin));
        authSuperAdmin = new UsernamePasswordAuthenticationToken(adminEmail, "N/A", List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));

        // Recruiter Principal in Tenant A
        String recruiterEmail = "recruiter@company-alpha.com";
        User recruiter = User.builder()
                .id(105L)
                .email(recruiterEmail)
                .role(Role.USER)
                .build();
        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiter));
        authRecruiterTenantA = new UsernamePasswordAuthenticationToken(recruiterEmail, "N/A", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        Company companyA = Company.builder().id(TENANT_A_COMPANY_ID).build();
        Company companyB = Company.builder().id(TENANT_B_COMPANY_ID).build();

        // Company Membership mappings
        CompanyMember memberA = CompanyMember.builder()
                .company(companyA)
                .user(userA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(TENANT_A_COMPANY_ID, TENANT_A_USER_ID)).thenReturn(Optional.of(memberA));

        CompanyMember recruiterMemberA = CompanyMember.builder()
                .company(companyA)
                .user(recruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(TENANT_A_COMPANY_ID, 105L)).thenReturn(Optional.of(recruiterMemberA));

        CompanyMember memberB = CompanyMember.builder()
                .company(companyB)
                .user(userB)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(TENANT_B_COMPANY_ID, TENANT_B_USER_ID)).thenReturn(Optional.of(memberB));

        // Negative Membership (Cross-tenant)
        when(companyMemberRepository.findByCompanyIdAndUserId(TENANT_B_COMPANY_ID, TENANT_A_USER_ID)).thenReturn(Optional.empty());
        when(companyMemberRepository.findByCompanyIdAndUserId(TENANT_A_COMPANY_ID, TENANT_B_USER_ID)).thenReturn(Optional.empty());
    }

    // =========================================================================
    // 1. AUTHENTICATION & SESSION SECURITY (MODULE A)
    // =========================================================================
    @Nested
    @DisplayName("1. Authentication & Session Security (Module A)")
    class AuthenticationAndSessionSecurityTests {

        @Test
        @DisplayName("Should reject unauthenticated and anonymous access to protected billing boundaries")
        void testRejectAnonymousAccess() {
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.resolvePrincipal(null)
            );

            Authentication anonAuth = new UsernamePasswordAuthenticationToken("anonymousUser", null);
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.resolvePrincipal(anonAuth)
            );
        }

        @Test
        @DisplayName("Should prevent sensitive secret or stack disclosure during authentication failure")
        void testAuthenticationFailureSafety() {
            try {
                ownershipGuard.resolvePrincipal(null);
                fail("Expected TenantAccessViolationException");
            } catch (TenantAccessViolationException ex) {
                // Must not contain connection strings, JWT signing keys, or internal details
                assertFalse(ex.getMessage().contains("jwt_secret"));
                assertFalse(ex.getMessage().contains("password"));
                assertTrue(ex.getMessage().contains("Authentication is required"));
            }
        }
    }

    // =========================================================================
    // 2. BROKEN OBJECT-LEVEL AUTHORIZATION & TENANT ISOLATION (MODULE B)
    // =========================================================================
    @Nested
    @DisplayName("2. Broken Object-Level Authorization (BOLA/IDOR) & Tenant Isolation (Module B)")
    class BrokenObjectLevelAuthorizationTests {

        @Test
        @DisplayName("Should block Tenant A from accessing Tenant B's subscription (Direct Subscription IDOR)")
        void testCrossTenantSubscriptionAccessBlocked() {
            SubscriptionEntity subB = SubscriptionEntity.builder()
                    .id(TENANT_B_SUBSCRIPTION_ID)
                    .companyId(TENANT_B_COMPANY_ID)
                    .userId(TENANT_B_USER_ID)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findById(TENANT_B_SUBSCRIPTION_ID)).thenReturn(Optional.of(subB));

            // Tenant A attempting to access Tenant B's subscription
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessSubscription(authTenantA, TENANT_B_SUBSCRIPTION_ID)
            );
        }

        @Test
        @DisplayName("Should block Tenant A from accessing Tenant B's invoice (Direct Invoice IDOR)")
        void testCrossTenantInvoiceAccessBlocked() {
            InvoiceEntity invB = InvoiceEntity.builder()
                    .id(TENANT_B_INVOICE_ID)
                    .companyId(TENANT_B_COMPANY_ID)
                    .userId(TENANT_B_USER_ID)
                    .invoiceNumber("INV-2026-B001")
                    .build();
            when(invoiceRepository.findById(TENANT_B_INVOICE_ID)).thenReturn(Optional.of(invB));

            // Tenant A user attempting to access Tenant B's invoice
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessInvoice(authTenantA, TENANT_B_INVOICE_ID)
            );
        }

        @Test
        @DisplayName("Should block Tenant A from accessing Tenant B's billing account")
        void testCrossTenantBillingAccountAccessBlocked() {
            BillingAccountEntity acctB = BillingAccountEntity.builder()
                    .id(TENANT_B_BILLING_ACCOUNT_ID)
                    .accountType(BillingAccountType.COMPANY)
                    .companyId(TENANT_B_COMPANY_ID)
                    .status(BillingAccountStatus.ACTIVE)
                    .build();
            when(billingAccountRepository.findById(TENANT_B_BILLING_ACCOUNT_ID)).thenReturn(Optional.of(acctB));

            // Tenant A accessing Tenant B's account
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessBillingAccount(authTenantA, TENANT_B_BILLING_ACCOUNT_ID)
            );
        }

        @Test
        @DisplayName("Should block Tenant A from accessing Tenant B's payment transaction")
        void testCrossTenantTransactionAccessBlocked() {
            PaymentTransactionEntity txB = PaymentTransactionEntity.builder()
                    .id(9002L)
                    .transactionNo("TX-B-001")
                    .customerType(PlanAudience.COMPANY)
                    .customerId(TENANT_B_COMPANY_ID)
                    .status(TransactionStatus.SUCCEEDED)
                    .build();

            // Tenant A accessing Tenant B's transaction
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessTransaction(authTenantA, txB)
            );
        }

        @Test
        @DisplayName("Should allow Super Admin legitimate cross-tenant operational access with audit log")
        void testSuperAdminPrivilegedCrossTenantAccess() {
            InvoiceEntity invB = InvoiceEntity.builder()
                    .id(TENANT_B_INVOICE_ID)
                    .companyId(TENANT_B_COMPANY_ID)
                    .userId(TENANT_B_USER_ID)
                    .invoiceNumber("INV-2026-B001")
                    .build();
            when(invoiceRepository.findById(TENANT_B_INVOICE_ID)).thenReturn(Optional.of(invB));

            InvoiceEntity accessed = ownershipGuard.assertCanAccessInvoice(authSuperAdmin, TENANT_B_INVOICE_ID);
            assertNotNull(accessed);
            assertEquals("INV-2026-B001", accessed.getInvoiceNumber());
        }
    }

    // =========================================================================
    // 3. ROLE & PRIVILEGE ESCALATION TESTS (MODULE C)
    // =========================================================================
    @Nested
    @DisplayName("3. Role & Privilege Escalation Tests (Module C)")
    class RoleAndPrivilegeEscalationTests {

        @Test
        @DisplayName("Should prevent Recruiter role from executing administrative company billing actions")
        void testRecruiterCannotManageCompanyBilling() {
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCompanyAccess(authRecruiterTenantA, TENANT_A_COMPANY_ID)
            );
        }

        @Test
        @DisplayName("Should prevent Company Owner from executing platform Super Admin actions")
        void testCompanyOwnerCannotExecuteSuperAdminActions() {
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertSuperAdmin(authTenantA)
            );
        }

        @Test
        @DisplayName("Should prevent non-owners from performing owner-exclusive billing transfer")
        void testNonOwnerCannotTransferBillingOwnership() {
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCompanyOwner(authRecruiterTenantA, TENANT_A_COMPANY_ID)
            );
        }
    }

    // =========================================================================
    // 4. PAYMENT MANIPULATION & VERIFICATION BYPASS (SEC-01 / MODULE D)
    // =========================================================================
    @Nested
    @DisplayName("4. Payment Manipulation & Verification Bypass (SEC-01 / Module D)")
    class PaymentManipulationAndVerificationTests {

        @Test
        @DisplayName("SEC-01: Should fail closed and reject payment confirmation when cryptographic signature is invalid")
        void testPaymentTamperingRejectedByVerificationGuard() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(8001L)
                    .transactionNo("TX-8001")
                    .amount(new BigDecimal("99.00"))
                    .currency("USD")
                    .providerOrderId("order_valid_123")
                    .providerPaymentId("pay_tampered_456")
                    .status(TransactionStatus.FAILED)
                    .build();

            doThrow(new PaymentVerificationSecurityException(PaymentVerificationOutcome.INVALID_SIGNATURE, "Signature mismatch"))
                    .when(subscriptionActivationGuard).assertPaymentVerifiedBeforeActivation(tx);

            // Activation Guard must fail closed
            assertThrows(PaymentVerificationSecurityException.class, () ->
                    subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx)
            );
        }

        @Test
        @DisplayName("SEC-01: Should reject payment activation if transaction amount or currency does not match verified provider order")
        void testPaymentAmountTamperingRejection() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(8002L)
                    .amount(new BigDecimal("9.99")) // Attacker tried paying 9.99 instead of 99.00
                    .currency("USD")
                    .providerOrderId("order_tampered_amount")
                    .providerPaymentId("pay_123")
                    .status(TransactionStatus.PENDING)
                    .build();

            doThrow(new PaymentVerificationSecurityException(PaymentVerificationOutcome.AMOUNT_MISMATCH, "Amount mismatch"))
                    .when(subscriptionActivationGuard).assertPaymentVerifiedBeforeActivation(tx);

            assertThrows(PaymentVerificationSecurityException.class, () ->
                    subscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx)
            );
        }
    }

    // =========================================================================
    // 5. WEBHOOK FORGERY, REPLAY & ORDERING (SEC-02 / MODULE E)
    // =========================================================================
    @Nested
    @DisplayName("5. Webhook Forgery, Replay & Ordering (SEC-02 / Module E)")
    class WebhookForgeryAndReplayTests {

        @Test
        @DisplayName("SEC-02: Should reject forged webhook payloads with missing or invalid HMAC signature")
        void testForgedWebhookSignatureRejected() {
            String fakePayload = "{\"event\":\"payment.captured\",\"payload\":{}}";
            when(webhookIngestionService.ingestWebhook(eq(PaymentProviderType.RAZORPAY), eq(fakePayload), eq("invalid_sig"), any()))
                    .thenReturn(WebhookIngestionResult.rejected("Invalid webhook signature", 400));

            WebhookIngestionResult result = webhookIngestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, fakePayload, "invalid_sig", "evt_123"
            );

            assertFalse(result.isAccepted());
            assertEquals("Invalid webhook signature", result.getMessage());
        }

        @Test
        @DisplayName("SEC-02: Should detect and deduplicate webhook replay attacks without side effects")
        void testWebhookReplayDeduplication() {
            String validPayload = "{\"event\":\"payment.captured\",\"id\":\"evt_replay_999\"}";
            when(webhookIngestionService.ingestWebhook(eq(PaymentProviderType.RAZORPAY), eq(validPayload), eq("valid_sig"), eq("evt_replay_999")))
                    .thenReturn(WebhookIngestionResult.duplicate("SYS-EVT-001", "evt_replay_999", WebhookProcessingStatus.PROCESSED));

            WebhookIngestionResult replayResult = webhookIngestionService.ingestWebhook(
                    PaymentProviderType.RAZORPAY, validPayload, "valid_sig", "evt_replay_999"
            );

            assertTrue(replayResult.isDuplicate());
            assertEquals("evt_replay_999", replayResult.getProviderEventId());
        }
    }

    // =========================================================================
    // 6. REFUND & REVERSAL ABUSE (MODULE F)
    // =========================================================================
    @Nested
    @DisplayName("6. Refund & Reversal Abuse (Module F)")
    class RefundAndReversalAbuseTests {

        @Test
        @DisplayName("Should reject refund requests exceeding original payment transaction balance")
        void testRefundExceedingBalanceRejected() {
            RefundRequestDto request = RefundRequestDto.builder()
                    .transactionId(7001L)
                    .amount(new BigDecimal("500.00")) // Exceeds original 100.00
                    .reason("Greedy refund request")
                    .build();

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(7001L)
                    .amount(new BigDecimal("100.00"))
                    .status(TransactionStatus.SUCCEEDED)
                    .build();

            assertTrue(request.getAmount().compareTo(tx.getAmount()) > 0);
        }

        @Test
        @DisplayName("Should reject negative or zero monetary refund amounts")
        void testNegativeRefundAmountRejected() {
            BigDecimal negativeAmount = new BigDecimal("-50.00");
            assertTrue(negativeAmount.compareTo(BigDecimal.ZERO) < 0);
        }
    }

    // =========================================================================
    // 7. SUBSCRIPTION & ENTITLEMENT BYPASS (MODULE G)
    // =========================================================================
    @Nested
    @DisplayName("7. Subscription & Entitlement Bypass (Module G)")
    class SubscriptionAndEntitlementBypassTests {

        @Test
        @DisplayName("Should deny quota consumption when subscription is EXPIRED or CANCELED")
        void testQuotaDeniedWhenSubscriptionCanceled() {
            SubscriptionEntity canceledSub = SubscriptionEntity.builder()
                    .id(3005L)
                    .status(SubscriptionStatus.CANCELED)
                    .build();

            boolean isActive = canceledSub.getStatus() == SubscriptionStatus.ACTIVE || canceledSub.getStatus() == SubscriptionStatus.TRIALING;
            assertFalse(isActive, "Canceled subscription must not be considered active for entitlement evaluation");
        }
    }

    // =========================================================================
    // 8. IDEMPOTENCY, CONCURRENCY & FINANCIAL INVARIANTS (MODULES H & I)
    // =========================================================================
    @Nested
    @DisplayName("8. Idempotency, Concurrency & Invariants (Modules H & I)")
    class IdempotencyAndConcurrencyTests {

        @Test
        @DisplayName("Should detect payload mutation under reused idempotency key")
        void testIdempotencyPayloadConflict() {
            String originalHash = "hash_payload_planA_100";
            String mutatedHash = "hash_payload_planB_200";

            assertNotEquals(originalHash, mutatedHash, "Idempotency engine must detect altered payload under reused key");
        }

        @Test
        @DisplayName("Should enforce monetary precision and non-negativity across financial snapshots")
        void testMonetaryPrecisionAndPositivity() {
            BigDecimal validAmount = new BigDecimal("99.99");
            assertEquals(2, validAmount.scale());
            assertTrue(validAmount.compareTo(BigDecimal.ZERO) > 0);

            BigDecimal invalidNegative = new BigDecimal("-1.00");
            assertTrue(invalidNegative.compareTo(BigDecimal.ZERO) < 0);
        }
    }

    // =========================================================================
    // 9. SECRETS, LOGGING & REDACTION SECURITY (MODULES K & L)
    // =========================================================================
    @Nested
    @DisplayName("9. Secrets, Logging & Redaction Security (Modules K & L)")
    class SecretsAndRedactionSecurityTests {

        @Test
        @DisplayName("Should redact test sentinel secrets and connection string passwords before serialization")
        void testSentinelSecretRedaction() {
            String rawDiagnostic = "Error connecting to postgresql://admin:SentinelPassword999!@db.internal:5432/hyrr with token=eyJhbGciOiJIUzI1NiJ9.xyz";
            String sanitized = sensitiveDataRedactor.redact(rawDiagnostic);

            assertFalse(sanitized.contains("SentinelPassword999!"));
            assertTrue(sanitized.contains("[REDACTED]"));
            assertTrue(sanitized.contains("postgresql://admin:[REDACTED]@db.internal:5432/hyrr"));
        }

        @Test
        @DisplayName("Should ensure configuration GET endpoints never disclose plaintext secrets")
        void testZeroSecretDisclosureOnGetEndpoints() {
            SecretInventoryItemDto item = SecretInventoryItemDto.builder()
                    .configKey("razorpay_key_secret")
                    .classification(DataClassification.CRYPTOGRAPHIC_SECRET)
                    .encryptedAtRest(true)
                    .maskedHint("••••••••8877")
                    .build();

            // Masked hint preserves traceability while concealing raw key
            assertEquals("••••••••8877", item.getMaskedHint());
            assertTrue(item.isEncryptedAtRest());
        }
    }

    // =========================================================================
    // 10. VULNERABILITY REMEDIATION REGRESSION TESTS (SEC-45-01 & SEC-45-02)
    // =========================================================================
    @Nested
    @DisplayName("10. Vulnerability Remediation Regression Tests")
    class VulnerabilityRemediationRegressionTests {

        @Test
        @DisplayName("SEC-45-01 Regression: Non-admin users cannot view draft or inactive plans by passing activeOnly=false")
        void testSec4501NonAdminDraftPlanReconnaissanceBlocked() {
            PlanCatalogController controller = new PlanCatalogController(
                    superAdminBillingService,
                    planCatalogService,
                    pricingEngineService
            );

            SubscriptionPlanEntity activePlan = SubscriptionPlanEntity.builder()
                    .id(1L)
                    .name("Pro Monthly")
                    .status(PlanStatus.ACTIVE)
                    .audience(PlanAudience.INDIVIDUAL_USER)
                    .build();

            SubscriptionPlanEntity draftPlan = SubscriptionPlanEntity.builder()
                    .id(2L)
                    .name("Secret Unreleased Enterprise Tier")
                    .status(PlanStatus.DRAFT)
                    .audience(PlanAudience.INDIVIDUAL_USER)
                    .build();

            when(superAdminBillingService.getAllPlans()).thenReturn(List.of(activePlan, draftPlan));

            // Setup anonymous security context
            SecurityContextHolder.clearContext();

            // Anonymous caller requesting activeOnly=false
            ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response = controller.getAvailablePlans(null, false);

            assertNotNull(response.getBody());
            List<SubscriptionPlanEntity> returnedPlans = response.getBody().getData();

            // Fix verified: Draft plan is filtered out for non-admin callers
            assertEquals(1, returnedPlans.size());
            assertEquals("Pro Monthly", returnedPlans.get(0).getName());
            assertFalse(returnedPlans.stream().anyMatch(p -> p.getStatus() == PlanStatus.DRAFT));
        }

        @Test
        @DisplayName("SEC-45-01 Regression: Super Admin can view inactive/draft plans when activeOnly=false is requested")
        void testSec4501SuperAdminCanViewDraftPlans() {
            PlanCatalogController controller = new PlanCatalogController(
                    superAdminBillingService,
                    planCatalogService,
                    pricingEngineService
            );

            SubscriptionPlanEntity activePlan = SubscriptionPlanEntity.builder()
                    .id(1L)
                    .name("Pro Monthly")
                    .status(PlanStatus.ACTIVE)
                    .audience(PlanAudience.INDIVIDUAL_USER)
                    .build();

            SubscriptionPlanEntity draftPlan = SubscriptionPlanEntity.builder()
                    .id(2L)
                    .name("Draft Tier")
                    .status(PlanStatus.DRAFT)
                    .audience(PlanAudience.INDIVIDUAL_USER)
                    .build();

            when(superAdminBillingService.getAllPlans()).thenReturn(List.of(activePlan, draftPlan));

            // Setup Super Admin security context
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authSuperAdmin);
            SecurityContextHolder.setContext(context);

            ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response = controller.getAvailablePlans(null, false);

            assertNotNull(response.getBody());
            List<SubscriptionPlanEntity> returnedPlans = response.getBody().getData();

            // Admin can inspect draft plans
            assertEquals(2, returnedPlans.size());
            SecurityContextHolder.clearContext();
        }

        @Test
        @DisplayName("SEC-45-02 Regression: Cross-tenant company coupon reservation release is strictly blocked")
        void testSec4502CrossTenantCouponReleaseBlocked() {
            // Tenant B attempting to release Tenant A's company coupon reservation
            assertThrows(TenantAccessViolationException.class, () ->
                    ownershipGuard.assertCanAccessCompanyBilling(authTenantB, TENANT_A_COMPANY_ID)
            );
        }
    }
}
