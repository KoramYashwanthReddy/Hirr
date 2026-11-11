package com.hyrrapp.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.billing.dto.CancelSubscriptionRequest;
import com.hyrrapp.billing.dto.ChangePlanRequest;
import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.dto.PaymentWebhookRequest;
import com.hyrrapp.billing.dto.ReverseCancellationRequest;
import com.hyrrapp.billing.entity.*;
import com.hyrrapp.billing.exception.IllegalSubscriptionStateTransitionException;
import com.hyrrapp.billing.gateway.BillingProviderGateway;
import com.hyrrapp.billing.gateway.ProviderCheckoutRequest;
import com.hyrrapp.billing.gateway.ProviderCheckoutResponse;
import com.hyrrapp.billing.repository.*;
import com.hyrrapp.billing.service.BillingService;
import com.hyrrapp.billing.service.SubscriptionStateMachine;
import com.hyrrapp.common.communication.InternalTenantContext;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = BillingServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Module 26: Subscription Service, Plan Lifecycle, State Machine & Concurrency Tests")
class Module26SubscriptionLifecycleAndBillingTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private BillingService billingService;

    @Autowired
    private SubscriptionStateMachine stateMachine;

    @Autowired
    private BillingProviderGateway providerGateway;

    @Autowired
    private CompanySubscriptionRepository subscriptionRepository;

    @Autowired
    private SubscriptionLifecycleHistoryRepository historyRepository;

    @Autowired
    private BillingOutboxEventRepository outboxEventRepository;

    @Autowired
    private SubscriptionPlanRepository planRepository;

    @Autowired
    private BillingInvoiceRepository invoiceRepository;

    @Autowired
    private PaymentRecordRepository paymentRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${hyrrapp.jwt.secret:404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970}")
    private String jwtSecret;

    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        subscriptionRepository.deleteAll();
        historyRepository.deleteAll();
        outboxEventRepository.deleteAll();
        invoiceRepository.deleteAll();
        paymentRepository.deleteAll();
        InternalTenantContext.clear();
    }

    private String generateToken(Long companyId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + 3600_000L);
        return Jwts.builder()
                .subject("owner@company.com")
                .claim("userId", 101L)
                .claim("role", "ROLE_COMPANY_OWNER")
                .claim("companyId", companyId)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    private CompanySubscription activateCheckout(Long companyId, String planCode) {
        CompanySubscription pending = billingService.checkout(CheckoutRequest.builder()
                .companyId(companyId).planCode(planCode).build());
        int amount = planRepository.findByPlanCode(planCode).orElseThrow().getPriceInr();
        billingService.processPaymentWebhook(PaymentWebhookRequest.builder()
                .transactionId("test-payment-" + companyId)
                .companyId(companyId)
                .amountInr(amount)
                .gatewayProvider("RAZORPAY")
                .idempotencyKey("test-idem-" + companyId)
                .planCode(planCode)
                .build());
        return subscriptionRepository.findById(pending.getId()).orElseThrow();
    }

    @Test
    @DisplayName("Lifecycle: Checkout remains PENDING until payment confirmation")
    void testSubscriptionCreationAndActivation() throws Exception {
        CheckoutRequest request = CheckoutRequest.builder()
                .companyId(1001L)
                .planCode("PRO")
                .build();

        mockMvc.perform(post("/api/v1/billing/checkout")
                        .header("Authorization", "Bearer " + generateToken(1001L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.planCode").value("PRO"))
                .andExpect(jsonPath("$.data.billingProvider").value("MOCK"));

        CompanySubscription sub = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1001L).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(CompanySubscription.Status.PENDING);
        assertThat(sub.getPlanVersion()).isEqualTo(1);
        assertThat(sub.isEntitled()).isFalse();
        assertThat(sub.getProviderSubscriptionId()).startsWith("mock_sub_");

        // Verify lifecycle history audit record
        List<SubscriptionLifecycleHistory> history = historyRepository.findByCompanyIdOrderByCreatedAtDesc(1001L);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getNewStatus()).isEqualTo(CompanySubscription.Status.PENDING);
        assertThat(history.get(0).getTransitionReason()).contains("awaiting verified payment");

        // Verify outbox events queued
        List<BillingOutboxEvent> outboxEvents = outboxEventRepository.findAll();
        assertThat(outboxEvents).extracting(BillingOutboxEvent::getEventType).contains("subscription.created");
    }

    @Test
    @DisplayName("Lifecycle: Cancel-at-period-end transitions to CANCEL_SCHEDULED and retains entitlement")
    void testCancelAtPeriodEndMaintainsEntitlement() throws Exception {
        activateCheckout(1002L, "PREMIUM");

        CancelSubscriptionRequest cancelReq = CancelSubscriptionRequest.builder()
                .companyId(1002L)
                .immediate(false)
                .reason("Migrating to external ERP")
                .build();

        mockMvc.perform(post("/api/v1/billing/subscription/cancel")
                        .header("Authorization", "Bearer " + generateToken(1002L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCEL_SCHEDULED"))
                .andExpect(jsonPath("$.data.isEntitled").value(true))
                .andExpect(jsonPath("$.data.autoRenew").value(false));

        CompanySubscription sub = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1002L).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(CompanySubscription.Status.CANCEL_SCHEDULED);
        assertThat(sub.isEntitled()).isTrue();
        assertThat(sub.getCancelRequestedAt()).isNotNull();
        assertThat(sub.getCancelEffectiveAt()).isEqualTo(sub.getCurrentPeriodEnd());

        // Verify history
        List<SubscriptionLifecycleHistory> history = historyRepository.findByCompanyIdOrderByCreatedAtDesc(1002L);
        assertThat(history).hasSize(3); // checkout + payment activation + cancel_scheduled
        assertThat(history.get(0).getNewStatus()).isEqualTo(CompanySubscription.Status.CANCEL_SCHEDULED);
        assertThat(history.get(0).getPreviousStatus()).isEqualTo(CompanySubscription.Status.ACTIVE);

        // Verify outbox
        List<BillingOutboxEvent> outbox = outboxEventRepository.findAll();
        assertThat(outbox).extracting(BillingOutboxEvent::getEventType).contains("subscription.cancellation-scheduled");
    }

    @Test
    @DisplayName("Lifecycle: Reverse cancellation restores ACTIVE status and clears cancellation timestamps")
    void testReverseCancellation() throws Exception {
        activateCheckout(1003L, "PREMIUM");
        billingService.cancelSubscription(1003L, false, "Considering alternatives", "USER");

        ReverseCancellationRequest reverseReq = ReverseCancellationRequest.builder()
                .companyId(1003L)
                .build();

        mockMvc.perform(post("/api/v1/billing/subscription/cancel-reverse")
                        .header("Authorization", "Bearer " + generateToken(1003L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reverseReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.autoRenew").value(true));

        CompanySubscription sub = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1003L).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(CompanySubscription.Status.ACTIVE);
        assertThat(sub.getCancelRequestedAt()).isNull();
        assertThat(sub.getCancelEffectiveAt()).isNull();
        assertThat(sub.getAutoRenew()).isTrue();

        List<SubscriptionLifecycleHistory> history = historyRepository.findByCompanyIdOrderByCreatedAtDesc(1003L);
        assertThat(history.get(0).getNewStatus()).isEqualTo(CompanySubscription.Status.ACTIVE);
        assertThat(history.get(0).getPreviousStatus()).isEqualTo(CompanySubscription.Status.CANCEL_SCHEDULED);
    }

    @Test
    @DisplayName("Lifecycle: Immediate cancellation terminates entitlement immediately")
    void testImmediateCancellation() throws Exception {
        activateCheckout(1004L, "PRO");

        CancelSubscriptionRequest cancelReq = CancelSubscriptionRequest.builder()
                .companyId(1004L)
                .immediate(true)
                .reason("Account termination")
                .build();

        mockMvc.perform(post("/api/v1/billing/subscription/cancel")
                        .header("Authorization", "Bearer " + generateToken(1004L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.isEntitled").value(false));

        CompanySubscription sub = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1004L).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(CompanySubscription.Status.CANCELLED);
        assertThat(sub.isEntitled()).isFalse();
    }

    @Test
    @DisplayName("State Machine: Enforces state transition matrix and blocks illegal jumps")
    void testStateMachineValidationRules() {
        // Valid transitions
        assertThat(stateMachine.canTransition(CompanySubscription.Status.PENDING, CompanySubscription.Status.ACTIVE)).isTrue();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.ACTIVE, CompanySubscription.Status.CANCEL_SCHEDULED)).isTrue();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.CANCEL_SCHEDULED, CompanySubscription.Status.ACTIVE)).isTrue();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.ACTIVE, CompanySubscription.Status.EXPIRED)).isTrue();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.ACTIVE, CompanySubscription.Status.PAST_DUE)).isTrue();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.PAST_DUE, CompanySubscription.Status.ACTIVE)).isTrue();

        // Terminal states CANNOT transition out
        assertThat(stateMachine.canTransition(CompanySubscription.Status.CANCELLED, CompanySubscription.Status.ACTIVE)).isFalse();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.CANCELLED, CompanySubscription.Status.PAST_DUE)).isFalse();
        assertThat(stateMachine.canTransition(CompanySubscription.Status.EXPIRED, CompanySubscription.Status.PAST_DUE)).isFalse();

        // Illegal jump throws typed exception
        assertThatThrownBy(() -> stateMachine.validateTransition(CompanySubscription.Status.CANCELLED, CompanySubscription.Status.ACTIVE))
                .isInstanceOf(IllegalSubscriptionStateTransitionException.class)
                .hasMessageContaining("Illegal subscription state transition from CANCELLED to ACTIVE");
    }

    @Test
    @DisplayName("Lifecycle: Expiration sweep transitions overdue subscriptions to EXPIRED and downgrades entitlements")
    void testExpirationSweep() {
        // Create an overdue subscription
        CompanySubscription overdue = CompanySubscription.builder()
                .companyId(1005L)
                .planCode("PRO")
                .planVersion(1)
                .status(CompanySubscription.Status.ACTIVE)
                .currentPeriodStart(LocalDateTime.now().minusMonths(2))
                .currentPeriodEnd(LocalDateTime.now().minusDays(1)) // Overdue!
                .autoRenew(true)
                .build();
        subscriptionRepository.save(overdue);

        int expiredCount = billingService.expireDueSubscriptions();
        assertThat(expiredCount).isEqualTo(1);

        CompanySubscription updated = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1005L).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CompanySubscription.Status.EXPIRED);
        assertThat(updated.isEntitled()).isFalse();
        assertThat(updated.getAutoRenew()).isFalse();

        // Entitlements query falls back to FREE plan
        assertThat(billingService.getEntitlements(1005L).getActivePlan()).isEqualTo("FREE");
        assertThat(billingService.getEntitlements(1005L).getJobPostingLimit()).isEqualTo(3);
    }

    @Test
    @DisplayName("Plan Change: Modifies subscription planCode and snapshot version")
    void testPlanChange() throws Exception {
        billingService.checkout(CheckoutRequest.builder().companyId(1006L).planCode("FREE").build());

        ChangePlanRequest changeReq = ChangePlanRequest.builder()
                .companyId(1006L)
                .newPlanCode("PRO")
                .immediate(true)
                .build();

        mockMvc.perform(post("/api/v1/billing/subscription/change-plan")
                        .header("Authorization", "Bearer " + generateToken(1006L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planCode").value("PRO"))
                .andExpect(jsonPath("$.data.jobPostingLimit").value(100));

        CompanySubscription sub = subscriptionRepository.findTopByCompanyIdOrderByCurrentPeriodEndDesc(1006L).orElseThrow();
        assertThat(sub.getPlanCode()).isEqualTo("PRO");

        List<SubscriptionLifecycleHistory> history = historyRepository.findByCompanyIdOrderByCreatedAtDesc(1006L);
        assertThat(history.get(0).getTransitionReason()).contains("Plan changed from FREE to PRO");
    }

    @Test
    @DisplayName("Concurrency: Optimistic locking version increments and prevents concurrent overwrite")
    void testOptimisticLockingConcurrencySafety() {
        CompanySubscription created = billingService.checkout(
                CheckoutRequest.builder().companyId(1007L).planCode("PREMIUM").build());

        assertThat(created.getVersion()).isEqualTo(0L);

        // Load entity in first context
        CompanySubscription copy1 = subscriptionRepository.findById(created.getId()).orElseThrow();
        // Load entity in second context
        CompanySubscription copy2 = subscriptionRepository.findById(created.getId()).orElseThrow();

        // Update copy 1 -> version becomes 1
        copy1.setCancellationReason("First reason");
        subscriptionRepository.saveAndFlush(copy1);

        // Update copy 2 (which still has version 0) -> Optimistic lock failure
        copy2.setCancellationReason("Conflicting reason");
        assertThatThrownBy(() -> subscriptionRepository.saveAndFlush(copy2))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("Security: Enforces tenant isolation on lifecycle endpoints")
    void testCrossTenantIsolationOnLifecycleEndpoints() throws Exception {
        billingService.checkout(CheckoutRequest.builder().companyId(1008L).planCode("PREMIUM").build());

        // Authenticate as Tenant 999
        InternalTenantContext.setTenantId(999L);
        String token999 = generateToken(999L);

        // Attempting to query Tenant 1008's subscription summary -> 403 Forbidden
        mockMvc.perform(get("/api/v1/billing/subscriptions/lifecycle/current")
                        .header("Authorization", "Bearer " + token999)
                        .param("companyId", "1008"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Attempting to view history -> 403 Forbidden
        mockMvc.perform(get("/api/v1/billing/subscriptions/lifecycle/history")
                        .header("Authorization", "Bearer " + token999)
                        .param("companyId", "1008"))
                .andExpect(status().isForbidden());

        // Attempting to cancel Tenant 1008's subscription -> 403 Forbidden
        CancelSubscriptionRequest cancelReq = CancelSubscriptionRequest.builder()
                .companyId(1008L)
                .immediate(true)
                .build();
        mockMvc.perform(post("/api/v1/billing/subscriptions/lifecycle/cancel")
                        .header("Authorization", "Bearer " + token999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Provider Gateway: Mock provider simulates checkout session and cancellation contracts")
    void testMockProviderGatewayContracts() {
        ProviderCheckoutResponse session = providerGateway.createCheckoutSession(ProviderCheckoutRequest.builder()
                .companyId(1009L)
                .planCode("PRO")
                .amountInr(15)
                .billingCycle("MONTHLY")
                .build());

        assertThat(session.getSessionId()).startsWith("mock_sess_");
        assertThat(session.getProviderSubscriptionId()).startsWith("mock_sub_");
        assertThat(session.getCheckoutUrl()).contains("https://checkout.hyrrapp.com/pay/");

        var cancelResp = providerGateway.cancelSubscription(session.getProviderSubscriptionId(), true);
        assertThat(cancelResp.isCancelAtPeriodEnd()).isTrue();
        assertThat(cancelResp.getStatus()).isEqualTo("cancel_scheduled");
    }
}

