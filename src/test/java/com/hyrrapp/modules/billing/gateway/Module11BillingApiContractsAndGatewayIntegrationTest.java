package com.hyrrapp.modules.billing.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.ErrorResponse;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.gateway.*;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.controller.*;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.CheckoutOrderRequest;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionResult;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 11 Specification & Integration Security Tests:
 * - Gateway route registry and path resolution for all canonical billing routes.
 * - Public ingress header sanitization, untrusted header stripping, and internal route isolation.
 * - Forwarded header preservation (cryptographic signatures, idempotency keys, correlation IDs).
 * - Standardized API contracts, request/response formats (ApiResponse), and error responses.
 * - GlobalExceptionHandler illegal state normalization (409 Conflict).
 * - Multi-tenant isolation and caller-supplied identity spoofing prevention.
 * - Webhook routing, raw-body processing, and cryptographic signature verification.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 11: Billing API Contracts & Gateway Integration Tests")
class Module11BillingApiContractsAndGatewayIntegrationTest {

    private GatewayProperties gatewayProperties;
    private GatewayRouteRegistry routeRegistry;
    private ObjectMapper objectMapper;
    private Validator validator;

    @Mock
    private WebhookIngestionService webhookIngestionService;

    @Mock
    private SuperAdminBillingService superAdminBillingService;

    @Mock
    private PlanCatalogService planCatalogService;

    @Mock
    private PricingEngineService pricingEngineService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private PaymentOrchestrationService paymentOrchestrationService;

    @BeforeEach
    void setUp() {
        gatewayProperties = new GatewayProperties();
        routeRegistry = new GatewayRouteRegistry(gatewayProperties);
        routeRegistry.init();
        objectMapper = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    // =========================================================================
    // 1. GATEWAY ROUTING TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Gateway Route Registry & Path Matching")
    class GatewayRoutingTests {

        @Test
        @DisplayName("All canonical billing and webhook route definitions are registered in route registry")
        void testBillingRoutesRegistered() {
            List<GatewayRouteDefinition> allRoutes = routeRegistry.getAllRoutes();
            assertThat(allRoutes).isNotEmpty();

            List<String> routeIds = allRoutes.stream().map(GatewayRouteDefinition::getId).toList();
            assertThat(routeIds).contains(
                    "billing-v1",
                    "billing-v1-plans",
                    "billing-plans-legacy",
                    "billing-webhooks",
                    "billing-webhooks-legacy",
                    "billing-webhooks-canonical",
                    "billing-admin-v1",
                    "billing-superadmin",
                    "billing-v1-subscriptions",
                    "billing-v1-payments",
                    "billing-v1-invoices",
                    "billing-v1-refunds",
                    "billing-v1-entitlements"
            );
        }

        @Test
        @DisplayName("Public plan catalog routes correctly match unauthenticated public gateway definitions")
        void testPlanRouteResolution() {
            Optional<GatewayRouteDefinition> v1Match = routeRegistry.matchRoute("/api/v1/plans");
            assertThat(v1Match).isPresent();
            assertThat(v1Match.get().getId()).isEqualTo("billing-v1-plans");
            assertThat(v1Match.get().isAuthRequired()).isFalse();
            assertThat(v1Match.get().getTarget()).isEqualTo("local");

            Optional<GatewayRouteDefinition> legacyMatch = routeRegistry.matchRoute("/api/plans");
            assertThat(legacyMatch).isPresent();
            assertThat(legacyMatch.get().getId()).isEqualTo("billing-plans-legacy");
            assertThat(legacyMatch.get().isAuthRequired()).isFalse();
        }

        @Test
        @DisplayName("Provider webhook ingress routes correctly match unauthenticated webhook gateway definitions")
        void testWebhookRouteResolution() {
            Optional<GatewayRouteDefinition> whMatch = routeRegistry.matchRoute("/api/v1/webhooks/payments/razorpay");
            assertThat(whMatch).isPresent();
            assertThat(whMatch.get().getId()).isEqualTo("billing-webhooks");
            assertThat(whMatch.get().isAuthRequired()).isFalse();
            assertThat(whMatch.get().getRateLimitTier()).isEqualTo("webhook_ingress");

            Optional<GatewayRouteDefinition> canonicalMatch = routeRegistry.matchRoute("/api/v1/billing/webhooks/razorpay");
            assertThat(canonicalMatch).isPresent();
            assertThat(canonicalMatch.get().getId()).isEqualTo("billing-webhooks-canonical");
            assertThat(canonicalMatch.get().isAuthRequired()).isFalse();
            assertThat(canonicalMatch.get().getRateLimitTier()).isEqualTo("webhook_ingress");
        }

        @Test
        @DisplayName("Authenticated customer billing routes match protected gateway definitions with appropriate timeouts")
        void testProtectedCustomerBillingRouteResolution() {
            Optional<GatewayRouteDefinition> subMatch = routeRegistry.matchRoute("/api/v1/subscriptions/current");
            assertThat(subMatch).isPresent();
            assertThat(subMatch.get().getId()).isEqualTo("billing-v1-subscriptions");
            assertThat(subMatch.get().isAuthRequired()).isTrue();
            assertThat(subMatch.get().getRateLimitTier()).isEqualTo("subscription_lifecycle");

            Optional<GatewayRouteDefinition> payMatch = routeRegistry.matchRoute("/api/v1/payments/verify");
            assertThat(payMatch).isPresent();
            assertThat(payMatch.get().getId()).isEqualTo("billing-v1-payments");
            assertThat(payMatch.get().isAuthRequired()).isTrue();
            assertThat(payMatch.get().getTimeoutMs()).isEqualTo(10000);

            Optional<GatewayRouteDefinition> invMatch = routeRegistry.matchRoute("/api/v1/invoices");
            assertThat(invMatch).isPresent();
            assertThat(invMatch.get().getId()).isEqualTo("billing-v1-invoices");
            assertThat(invMatch.get().isAuthRequired()).isTrue();

            Optional<GatewayRouteDefinition> refMatch = routeRegistry.matchRoute("/api/v1/refunds/eligibility");
            assertThat(refMatch).isPresent();
            assertThat(refMatch.get().getId()).isEqualTo("billing-v1-refunds");
            assertThat(refMatch.get().isAuthRequired()).isTrue();

            Optional<GatewayRouteDefinition> entMatch = routeRegistry.matchRoute("/api/v1/entitlements/summary");
            assertThat(entMatch).isPresent();
            assertThat(entMatch.get().getId()).isEqualTo("billing-v1-entitlements");
            assertThat(entMatch.get().isAuthRequired()).isTrue();
        }

        @Test
        @DisplayName("Administrative billing routes require ADMIN or SUPER_ADMIN roles")
        void testAdminBillingRouteResolution() {
            Optional<GatewayRouteDefinition> adminMatch = routeRegistry.matchRoute("/api/v1/billing/admin/invoices/101/credit-note");
            assertThat(adminMatch).isPresent();
            assertThat(adminMatch.get().getId()).isEqualTo("billing-admin-v1");
            assertThat(adminMatch.get().isAuthRequired()).isTrue();
            assertThat(adminMatch.get().getRolesAllowed()).contains("ADMIN", "SUPER_ADMIN");

            Optional<GatewayRouteDefinition> superAdminMatch = routeRegistry.matchRoute("/api/super-admin/billing/reconciliation/scan");
            assertThat(superAdminMatch).isPresent();
            assertThat(superAdminMatch.get().getId()).isEqualTo("billing-superadmin");
            assertThat(superAdminMatch.get().isAuthRequired()).isTrue();
            assertThat(superAdminMatch.get().getRolesAllowed()).contains("ADMIN", "SUPER_ADMIN");
        }

        @Test
        @DisplayName("Unknown billing paths return empty optional in gateway matcher")
        void testUnknownPathRejection() {
            Optional<GatewayRouteDefinition> match = routeRegistry.matchRoute("/api/v1/unknown-billing-service/xyz");
            assertThat(match).isEmpty();
        }
    }

    // =========================================================================
    // 2. GATEWAY INGRESS SECURITY & HEADER SANITIZATION
    // =========================================================================
    @Nested
    @DisplayName("2. Ingress Header Sanitization & Security")
    class HeaderSanitizationTests {

        @Test
        @DisplayName("External requests have forged tenant and internal service headers stripped")
        void testUntrustedHeadersStripped() throws ServletException, IOException {
            GatewayHeaderSanitizationFilter filter = new GatewayHeaderSanitizationFilter(gatewayProperties, objectMapper);

            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/billing/checkout/payment-order");
            request.addHeader("X-Internal-Service-Key", "forged-internal-key-999");
            request.addHeader("X-Tenant-ID", "tenant-spoofed-attacker");
            request.addHeader("X-Caller-Service", "evil-client");
            request.addHeader("X-User-ID", "1");
            request.addHeader("Authorization", "Bearer valid.jwt.token");
            request.addHeader("X-Razorpay-Signature", "sig_rzp_valid_hash_123");
            request.addHeader("X-Idempotency-Key", "IDEMP-KEY-ABC");

            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain() {
                @Override
                public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                    HttpServletRequest httpReq = (HttpServletRequest) req;
                    // Forged internal & tenant context must be null
                    assertThat(httpReq.getHeader("X-Internal-Service-Key")).isNull();
                    assertThat(httpReq.getHeader("X-Tenant-ID")).isNull();
                    assertThat(httpReq.getHeader("X-Caller-Service")).isNull();
                    assertThat(httpReq.getHeader("X-User-ID")).isNull();

                    // Legitimate auth, signatures, and idempotency keys must be preserved intact
                    assertThat(httpReq.getHeader("Authorization")).isEqualTo("Bearer valid.jwt.token");
                    assertThat(httpReq.getHeader("X-Razorpay-Signature")).isEqualTo("sig_rzp_valid_hash_123");
                    assertThat(httpReq.getHeader("X-Idempotency-Key")).isEqualTo("IDEMP-KEY-ABC");
                }
            };

            filter.doFilter(request, response, filterChain);
            assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        }

        @Test
        @DisplayName("Direct external ingress to internal service routes is strictly rejected with 403 Forbidden")
        void testDirectInternalAccessBlocked() throws ServletException, IOException {
            GatewayProperties strictProps = new GatewayProperties();
            strictProps.setBlockDirectInternalAccess(true);
            GatewayHeaderSanitizationFilter strictFilter = new GatewayHeaderSanitizationFilter(strictProps, objectMapper);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/billing/reconcile");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain filterChain = new MockFilterChain();

            strictFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
            assertThat(response.getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);
            assertThat(response.getContentAsString()).contains("FORBIDDEN_INTERNAL_ROUTE");
        }
    }

    // =========================================================================
    // 3. API CONTRACTS & CANONICAL CONTROLLERS
    // =========================================================================
    @Nested
    @DisplayName("3. API Contracts & Controller Mappings")
    class ApiContractTests {

        @Test
        @DisplayName("PlanCatalogController: Serves canonical FREE, PREMIUM, PRO plans under standard ApiResponse")
        void testPlanCatalogContracts() {
            SubscriptionPlanEntity freePlan = SubscriptionPlanEntity.builder()
                    .id(1L).code("FREE").name("Free Plan").price(BigDecimal.ZERO).currency("INR")
                    .billingInterval(BillingInterval.MONTHLY).audience(PlanAudience.INDIVIDUAL_USER)
                    .status(PlanStatus.ACTIVE).build();
            SubscriptionPlanEntity premPlan = SubscriptionPlanEntity.builder()
                    .id(2L).code("PREMIUM").name("Premium Plan").price(new BigDecimal("499.00")).currency("INR")
                    .billingInterval(BillingInterval.MONTHLY).audience(PlanAudience.INDIVIDUAL_USER)
                    .status(PlanStatus.ACTIVE).build();
            SubscriptionPlanEntity proPlan = SubscriptionPlanEntity.builder()
                    .id(3L).code("PRO").name("Pro Plan").price(new BigDecimal("1499.00")).currency("INR")
                    .billingInterval(BillingInterval.MONTHLY).audience(PlanAudience.COMPANY)
                    .status(PlanStatus.ACTIVE).build();

            when(superAdminBillingService.getAllPlans()).thenReturn(List.of(freePlan, premPlan, proPlan));

            PlanCatalogController controller = new PlanCatalogController(superAdminBillingService, planCatalogService, pricingEngineService);

            ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response = controller.getAvailablePlans(null, true);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();

            List<SubscriptionPlanEntity> plans = response.getBody().getData();
            assertThat(plans).hasSize(3);
            assertThat(plans.stream().map(SubscriptionPlanEntity::getCode)).containsExactlyInAnyOrder("FREE", "PREMIUM", "PRO");
        }

        @Test
        @DisplayName("CanonicalSubscriptionController: Delegates /api/v1/subscriptions/plans to canonical plan catalog")
        void testSubscriptionControllerPlansDelegation() throws Exception {
            SubscriptionPlanEntity premPlan = SubscriptionPlanEntity.builder()
                    .id(2L).code("PREMIUM").name("Premium Plan").price(new BigDecimal("499.00")).currency("INR")
                    .status(PlanStatus.ACTIVE).build();

            when(superAdminBillingService.getAllPlans()).thenReturn(List.of(premPlan));

            CanonicalSubscriptionController controller = new CanonicalSubscriptionController(
                    null, null, null, null, billingOwnershipGuard
            );
            var billingServiceField = CanonicalSubscriptionController.class.getDeclaredField("superAdminBillingService");
            billingServiceField.setAccessible(true);
            billingServiceField.set(controller, superAdminBillingService);

            ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response = controller.getAvailablePlans(null, true);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData()).hasSize(1);
            assertThat(response.getBody().getData().get(0).getCode()).isEqualTo("PREMIUM");
        }

        @Test
        @DisplayName("PaymentWebhookController: Accepts valid Razorpay webhook and returns accepted status")
        void testWebhookAccepted() {
            PaymentWebhookController controller = new PaymentWebhookController(webhookIngestionService);

            when(webhookIngestionService.ingestWebhook(eq(com.hyrrapp.modules.billing.entity.PaymentProviderType.RAZORPAY), anyString(), anyString(), anyString()))
                    .thenReturn(WebhookIngestionResult.accepted("evt_101", "evt_rzp_999", "payment.captured"));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.handleRazorpayWebhook(
                    "{\"event\":\"payment.captured\"}", "valid_sig_hash", "evt_rzp_999", "payment.captured"
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().get("status")).isEqualTo("accepted");
            assertThat(response.getBody().getData().get("providerEventId")).isEqualTo("evt_rzp_999");
        }

        @Test
        @DisplayName("PaymentWebhookController: Rejects invalid or missing signature with HTTP 400 Bad Request")
        void testWebhookRejectedOnSignatureFailure() {
            PaymentWebhookController controller = new PaymentWebhookController(webhookIngestionService);

            when(webhookIngestionService.ingestWebhook(eq(com.hyrrapp.modules.billing.entity.PaymentProviderType.RAZORPAY), any(), any(), any()))
                    .thenReturn(WebhookIngestionResult.rejected("Invalid cryptographic signature", 400));

            ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.handleRazorpayWebhook(
                    "{\"event\":\"payment.captured\"}", "forged_sig", "evt_bad_001", "payment.captured"
            );

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getMessage()).contains("Invalid cryptographic signature");
        }

        @Test
        @DisplayName("CheckoutOrderRequest: Fails validation on null planId (Phase D request contract)")
        void testCheckoutRequestValidation() {
            CheckoutOrderRequest invalidRequest = new CheckoutOrderRequest();
            invalidRequest.setPlanId(null); // Missing mandatory planId

            var violations = validator.validate(invalidRequest);
            assertThat(violations).isNotEmpty();
            assertThat(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("planId"))).isTrue();
        }

        @Test
        @DisplayName("GlobalExceptionHandler: Normalizes IllegalStateException to HTTP 409 CONFLICT with ErrorResponse")
        void testIllegalStateExceptionHandling() {
            GlobalExceptionHandler handler = new GlobalExceptionHandler();
            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/billing/admin/invoices/99/credit-note");

            IllegalStateException ex = new IllegalStateException("Cannot issue credit note against voided invoice INV-202611-00099");

            ResponseEntity<ErrorResponse> response = handler.handleIllegalStateException(ex, request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
            assertThat(response.getBody().getCode()).isEqualTo("CONFLICT");
            assertThat(response.getBody().getMessage()).contains("Cannot issue credit note against voided invoice");
            assertThat(response.getBody().getPath()).isEqualTo("/api/v1/billing/admin/invoices/99/credit-note");
        }
    }

    // =========================================================================
    // 4. TENANT ISOLATION & ROLE SECURITY TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Tenant Isolation & Role Security")
    class TenantIsolationTests {

        @Test
        @DisplayName("Tenant Isolation: Caller cannot access or mutate cross-tenant billing entity")
        void testCrossTenantAccessDenied() {
            Authentication companyAUser = new UsernamePasswordAuthenticationToken(
                    "owner@company-a.com", "pass", List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER"))
            );

            doThrow(new TenantAccessViolationException("User does not have access to company 999"))
                    .when(billingOwnershipGuard).assertCompanyAccess(any(Authentication.class), eq(999L));

            CanonicalSubscriptionController controller = new CanonicalSubscriptionController(
                    null, null, null, null, billingOwnershipGuard
            );

            when(billingOwnershipGuard.resolvePrincipal(companyAUser))
                    .thenReturn(User.builder().id(10L).email("owner@company-a.com").build());

            assertThrows(TenantAccessViolationException.class, () ->
                    controller.getCurrentSubscription(999L, companyAUser)
            );

            verify(billingOwnershipGuard).assertCompanyAccess(companyAUser, 999L);
        }

        @Test
        @DisplayName("Cross-tenant invoice access is rejected by BillingOwnershipGuard")
        void testCrossTenantInvoiceAccessDenied() {
            Authentication companyAUser = new UsernamePasswordAuthenticationToken(
                    "billing@company-a.com", "pass", List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
            );

            doThrow(new AccessDeniedException("Access denied to company 888"))
                    .when(billingOwnershipGuard).assertCompanyBillingPermission(eq(companyAUser), eq(888L), any());

            when(billingOwnershipGuard.resolvePrincipal(companyAUser))
                    .thenReturn(User.builder().id(20L).email("billing@company-a.com").build());

            InvoiceCustomerController controller = new InvoiceCustomerController(
                    null, null, null, billingOwnershipGuard, null
            );

            assertThrows(AccessDeniedException.class, () ->
                    controller.getCustomerInvoices(888L, companyAUser)
            );
        }
    }
}

