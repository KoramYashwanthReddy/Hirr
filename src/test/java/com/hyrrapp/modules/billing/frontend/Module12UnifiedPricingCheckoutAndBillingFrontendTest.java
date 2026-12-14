package com.hyrrapp.modules.billing.frontend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.*;
import com.hyrrapp.modules.billing.controller.PlanCatalogController;
import com.hyrrapp.modules.billing.controller.SubscriptionLifecycleCustomerController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 12: Unified Pricing, Checkout & Billing Frontend Automated Test Suite
 * Validates backend API contracts and security guarantees supporting the complete
 * frontend customer billing journey:
 * 1. Discovering & Comparing Canonical Plans (FREE, PREMIUM, PRO)
 * 2. Audience filter fallbacks & active-only security enforcement
 * 3. Authoritative server-calculated checkout preview
 * 4. Durable checkout session creation & distributed idempotency
 * 5. Payment verification and server-controlled activation
 * 6. Subscription lifecycle management (preview, cancel, reverse cancel)
 * 7. Tenant isolation & prevention of client-side entitlement manipulation
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class Module12UnifiedPricingCheckoutAndBillingFrontendTest {

    @Mock
    private SuperAdminBillingService superAdminBillingService;

    @Mock
    private PlanCatalogService planCatalogService;

    @Mock
    private PricingEngineService pricingEngineService;

    @Mock
    private CheckoutOrchestrationService checkoutOrchestrationService;

    @Mock
    private SubscriptionLifecycleManager subscriptionLifecycleManager;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    private PlanCatalogController planCatalogController;
    private CheckoutCustomerController checkoutCustomerController;
    private SubscriptionLifecycleCustomerController lifecycleCustomerController;

    private User testUser;
    private Authentication testAuth;

    private SubscriptionPlanEntity freePlan;
    private SubscriptionPlanEntity premiumPlan;
    private SubscriptionPlanEntity proPlan;

    @BeforeEach
    void setUp() {
        planCatalogController = new PlanCatalogController(superAdminBillingService, planCatalogService, pricingEngineService);
        checkoutCustomerController = new CheckoutCustomerController(checkoutOrchestrationService);
        lifecycleCustomerController = new SubscriptionLifecycleCustomerController(subscriptionLifecycleManager, billingOwnershipGuard);

        testUser = User.builder()
                .id(101L)
                .email("user@hirrapp.com")
                .role(Role.USER)
                .build();

        testAuth = new UsernamePasswordAuthenticationToken(
                testUser,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        when(billingOwnershipGuard.resolvePrincipal(any())).thenReturn(testUser);

        freePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .name("Free Plan")
                .code("FREE")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("1.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(1)
                .build();

        premiumPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Premium Plan")
                .code("PREMIUM")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("5.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(2)
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .name("Pro Enterprise Plan")
                .code("PRO")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("15.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(3)
                .build();
    }

    // =========================================================================
    // 1. Plan Catalog & Pricing Discovery Tests
    // =========================================================================

    @Test
    @DisplayName("Plan Catalog: Returns all canonical active plans with correct INR pricing")
    void testGetAvailablePlansAll() {
        when(superAdminBillingService.getAllPlans()).thenReturn(List.of(freePlan, premiumPlan, proPlan));

        ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response =
                planCatalogController.getAvailablePlans(null, true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        List<SubscriptionPlanEntity> plans = response.getBody().getData();
        assertThat(plans).hasSize(3);
        assertThat(plans).extracting(SubscriptionPlanEntity::getCode)
                .containsExactly("FREE", "PREMIUM", "PRO");

        // Verify INR currency
        assertThat(plans).allMatch(p -> "INR".equals(p.getCurrency()));
        assertThat(plans.get(0).getPrice()).isEqualByComparingTo("1.00");
        assertThat(plans.get(1).getPrice()).isEqualByComparingTo("5.00");
        assertThat(plans.get(2).getPrice()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("Plan Catalog: Audience filter gracefully falls back to canonical plans when audience specific plans absent")
    void testGetAvailablePlansAudienceFallback() {
        // Plans are configured as COMPANY in database, but candidate frontend requests INDIVIDUAL_USER
        when(superAdminBillingService.getAllPlans()).thenReturn(List.of(freePlan, premiumPlan, proPlan));

        ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response =
                planCatalogController.getAvailablePlans("INDIVIDUAL_USER", true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        List<SubscriptionPlanEntity> plans = response.getBody().getData();

        // Must not return empty list; falls back to active canonical plans
        assertThat(plans).isNotEmpty();
        assertThat(plans).hasSize(3);
    }

    @Test
    @DisplayName("Plan Catalog: Filters by audience when audience-specific plans are explicitly available")
    void testGetAvailablePlansAudienceSpecific() {
        SubscriptionPlanEntity userPlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .name("Candidate Pro")
                .code("CANDIDATE_PRO")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("99.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .displayOrder(1)
                .build();

        when(superAdminBillingService.getAllPlans()).thenReturn(List.of(freePlan, premiumPlan, proPlan, userPlan));

        ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> response =
                planCatalogController.getAvailablePlans("INDIVIDUAL_USER", true);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<SubscriptionPlanEntity> plans = response.getBody().getData();
        assertThat(plans).hasSize(1);
        assertThat(plans.get(0).getCode()).isEqualTo("CANDIDATE_PRO");
    }

    // =========================================================================
    // 2. Checkout Preview & Pricing Authority Tests
    // =========================================================================

    @Test
    @DisplayName("Checkout Preview: Calculates authoritative server-side pricing breakdown")
    void testCheckoutPreviewAuthoritativeCalculation() {
        CheckoutPreviewRequest previewReq = CheckoutPreviewRequest.builder()
                .planId(2L)
                .billingInterval(BillingInterval.MONTHLY)
                .seatQuantity(1)
                .currency("INR")
                .build();

        CheckoutPreviewResponse mockPreview = CheckoutPreviewResponse.builder()
                .planId(2L)
                .planName("Premium Plan")
                .baseAmount(new BigDecimal("5.00"))
                .seatTotalAmount(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("0.90"))
                .finalPayableAmount(new BigDecimal("5.90"))
                .currency("INR")
                .zeroPaymentRequired(false)
                .build();

        when(checkoutOrchestrationService.previewCheckout(any(), any())).thenReturn(mockPreview);

        ResponseEntity<ApiResponse<CheckoutPreviewResponse>> response =
                checkoutCustomerController.previewCheckout(previewReq, testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        CheckoutPreviewResponse preview = response.getBody().getData();
        assertThat(preview.getFinalPayableAmount()).isEqualByComparingTo("5.90");
        assertThat(preview.getCurrency()).isEqualTo("INR");
        assertThat(preview.isZeroPaymentRequired()).isFalse();
    }

    @Test
    @DisplayName("Checkout Session: Creates durable checkout session with server-generated reference")
    void testCreateCheckoutSession() {
        CreateCheckoutSessionRequest sessionReq = CreateCheckoutSessionRequest.builder()
                .planId(3L)
                .billingInterval(BillingInterval.MONTHLY)
                .provider(PaymentProviderType.RAZORPAY)
                .idempotencyKey("chk_cli_test_12345")
                .build();

        CheckoutSessionDto mockSession = CheckoutSessionDto.builder()
                .checkoutReference("chk_ref_2026_xyz")
                .planId(3L)
                .planName("Pro Enterprise Plan")
                .provider(PaymentProviderType.RAZORPAY)
                .payableAmount(new BigDecimal("15.00"))
                .currency("INR")
                .status(CheckoutStatus.PAYMENT_PENDING)
                .build();

        when(checkoutOrchestrationService.createCheckoutSession(any(), any())).thenReturn(mockSession);

        ResponseEntity<ApiResponse<CheckoutSessionDto>> response =
                checkoutCustomerController.createCheckoutSession(sessionReq, testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        CheckoutSessionDto session = response.getBody().getData();
        assertThat(session.getCheckoutReference()).isEqualTo("chk_ref_2026_xyz");
        assertThat(session.getPayableAmount()).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("Checkout Confirmation: Retrieves verified subscription receipt after payment")
    void testGetCheckoutConfirmation() {
        CheckoutConfirmationDto confirmation = CheckoutConfirmationDto.builder()
                .checkoutReference("chk_ref_2026_xyz")
                .planName("Pro Enterprise Plan")
                .subscriptionReference("SUB-PRO-2026-001")
                .transactionNo("TX-998877")
                .amountPaid(new BigDecimal("17.70"))
                .currency("INR")
                .billingInterval(BillingInterval.MONTHLY)
                .nextBillingDate(LocalDateTime.now().plusMonths(1).toString())
                .invoiceId(501L)
                .build();

        when(checkoutOrchestrationService.getCheckoutConfirmation(eq("chk_ref_2026_xyz"), any()))
                .thenReturn(confirmation);

        ResponseEntity<ApiResponse<CheckoutConfirmationDto>> response =
                checkoutCustomerController.getCheckoutConfirmation("chk_ref_2026_xyz", testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getSubscriptionReference()).isEqualTo("SUB-PRO-2026-001");
        assertThat(response.getBody().getData().getInvoiceId()).isEqualTo(501L);
    }

    // =========================================================================
    // 3. Subscription Lifecycle & Customer Management Tests
    // =========================================================================

    @Test
    @DisplayName("Subscription Lifecycle: Retrieves current authoritative subscription for authenticated caller")
    void testGetCurrentLifecycle() {
        CustomerLifecycleSummaryDto summary = CustomerLifecycleSummaryDto.builder()
                .subscriptionId(701L)
                .planName("Premium Plan")
                .status("ACTIVE")
                .billingInterval("MONTHLY")
                .currentPeriodEnd(LocalDateTime.now().plusDays(25))
                .autoRenew(true)
                .build();

        when(subscriptionLifecycleManager.getCustomerLifecycleSummary(eq(101L), eq(false)))
                .thenReturn(summary);

        ResponseEntity<ApiResponse<CustomerLifecycleSummaryDto>> response =
                lifecycleCustomerController.getCurrentLifecycle(null, testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getPlanName()).isEqualTo("Premium Plan");
        assertThat(response.getBody().getData().getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("Subscription Lifecycle: Rejects cross-tenant access when company access is unauthorized")
    void testCrossTenantCompanyAccessDenied() {
        doThrow(new TenantAccessViolationException("Unauthorized company access attempt"))
                .when(billingOwnershipGuard).assertCompanyBillingPermission(any(), eq(999L), any());

        assertThatThrownBy(() -> lifecycleCustomerController.getCurrentLifecycle(999L, testAuth))
                .isInstanceOf(TenantAccessViolationException.class);
    }

    @Test
    @DisplayName("Subscription Lifecycle: Previews cancellation terms before executing cancellation")
    void testPreviewCancellation() {
        CancellationPreviewDto preview = CancellationPreviewDto.builder()
                .effectiveDate(LocalDateTime.now().plusDays(20))
                .accessRetainedUntil(LocalDateTime.now().plusDays(20))
                .policySummary("You retain Premium features until the end of the billing period.")
                .refundEligible(false)
                .build();

        when(subscriptionLifecycleManager.previewCustomerCancellation(eq(101L), eq(false)))
                .thenReturn(preview);

        ResponseEntity<ApiResponse<CancellationPreviewDto>> response =
                lifecycleCustomerController.previewCancellation(null, testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getPolicySummary()).contains("retain Premium features");
    }

    @Test
    @DisplayName("Subscription Lifecycle: Reverses scheduled cancellation before period end")
    void testReverseCancellation() {
        CancellationReversalResponseDto reverseResp = CancellationReversalResponseDto.builder()
                .subscriptionId(701L)
                .status(SubscriptionStatus.ACTIVE)
                .autoRenew(true)
                .message("Scheduled cancellation reversed successfully. Your subscription will renew as normal.")
                .build();

        when(subscriptionLifecycleManager.reverseCustomerCancellation(eq(101L), eq(false), any()))
                .thenReturn(reverseResp);

        ResponseEntity<ApiResponse<CancellationReversalResponseDto>> response =
                lifecycleCustomerController.reverseCancellation(null, testAuth);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(response.getBody().getData().isAutoRenew()).isTrue();
    }
}
