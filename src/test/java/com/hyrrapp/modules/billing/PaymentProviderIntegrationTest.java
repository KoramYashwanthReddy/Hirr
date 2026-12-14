package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.CouponService;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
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
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
@DisplayName("Module 11: Payment Provider Integration & Adapter Architecture Tests")
public class PaymentProviderIntegrationTest {

    @Mock
    private BillingSettingRepository settingRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private SubscriptionPlanRepository planRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private BillingAccountRepository billingAccountRepository;
    @Mock
    private PricingEngineService pricingEngineService;
    @Mock
    private CouponService couponService;
    @Mock
    private BillingNotificationService billingNotificationService;
    @Mock
    private SuperAdminBillingService superAdminBillingService;
    @Mock
    private BillingAuditLogRepository auditLogRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private Authentication authentication;

    private RazorpayHelperService razorpayHelper;
    private RazorpayPaymentProviderAdapter razorpayAdapter;
    private PaymentProviderRegistry providerRegistry;
    private BillingOwnershipGuard billingOwnershipGuard;
    private PaymentOrchestrationServiceImpl orchestrationService;

    private User sampleUser;
    private BillingAccountEntity sampleAccount;
    private SubscriptionPlanEntity samplePlan;

    private static final String TEST_SECRET = "test_key_secret_abc123456789";

    @BeforeEach
    void setUp() {
        razorpayHelper = new RazorpayHelperService();
        RazorpayApiClient apiClient = new RazorpayApiClient(new com.fasterxml.jackson.databind.ObjectMapper());
        apiClient.setExplicitMockMode(true);
        razorpayAdapter = new RazorpayPaymentProviderAdapter(razorpayHelper, settingRepository, apiClient);
        providerRegistry = new PaymentProviderRegistry(List.of(razorpayAdapter), settingRepository);

        billingOwnershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        orchestrationService = new PaymentOrchestrationServiceImpl(
                providerRegistry,
                transactionRepository,
                planRepository,
                subscriptionRepository,
                billingAccountRepository,
                billingOwnershipGuard,
                pricingEngineService,
                couponService,
                billingNotificationService,
                superAdminBillingService,
                auditLogRepository
        );

        sampleUser = User.builder()
                .id(10L)
                .email("user10@hyrrapp.com")
                .name("Alex Johnson")
                .role(Role.USER)
                .build();

        sampleAccount = BillingAccountEntity.builder()
                .id(100L)
                .accountNumber("BA-10-1000")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(10L)
                .billingEmail("user10@hyrrapp.com")
                .billingName("Alex Johnson")
                .status(BillingAccountStatus.ACTIVE)
                .version(0L)
                .build();

        samplePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("career-pro")
                .name("Career Pro")
                .price(new BigDecimal("1589.00"))
                .currency("INR")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .status(PlanStatus.ACTIVE)
                .build();
    }

    @Nested
    @DisplayName("1. Provider Registry & Adapter Contract Unit Tests")
    class ProviderRegistryAndAdapterTests {

        @Test
        @DisplayName("Resolves registered Razorpay adapter successfully")
        void testResolveRegisteredAdapter() {
            PaymentProviderAdapter adapter = providerRegistry.getAdapter(PaymentProviderType.RAZORPAY);
            assertNotNull(adapter);
            assertEquals(PaymentProviderType.RAZORPAY, adapter.getProviderType());
            assertTrue(adapter.getCapabilities().isSupportsOrderCreation());
            assertTrue(adapter.getCapabilities().isSupportsStatusQuery());
            assertTrue(adapter.getCapabilities().isSupportsRefunds());
            assertTrue(adapter.getCapabilities().isSupportsWebhooks());
            assertTrue(adapter.getCapabilities().supportsCurrency("INR"));
            assertTrue(adapter.getCapabilities().supportsCurrency("USD"));
        }

        @Test
        @DisplayName("Rejects null or unregistered provider type with INVALID_CONFIGURATION")
        void testRejectUnregisteredProvider() {
            PaymentProviderException ex = assertThrows(PaymentProviderException.class,
                    () -> providerRegistry.getAdapter(PaymentProviderType.STRIPE));
            assertEquals(PaymentErrorCategory.INVALID_CONFIGURATION, ex.getCategory());
        }

        @Test
        @DisplayName("Rejects disabled provider adapter with INVALID_CONFIGURATION")
        void testRejectDisabledProvider() {
            when(settingRepository.findBySettingKey("razorpay_enabled"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("false").build()));

            PaymentProviderException ex = assertThrows(PaymentProviderException.class,
                    () -> providerRegistry.getAdapter(PaymentProviderType.RAZORPAY));
            assertEquals(PaymentErrorCategory.INVALID_CONFIGURATION, ex.getCategory());
            assertTrue(ex.getMessage().contains("disabled"));
        }

        @Test
        @DisplayName("Default provider resolution falls back safely to RAZORPAY")
        void testDefaultProviderFallback() {
            when(settingRepository.findBySettingKey("default_payment_provider"))
                    .thenReturn(Optional.empty());

            PaymentProviderAdapter adapter = providerRegistry.getDefaultAdapter();
            assertNotNull(adapter);
            assertEquals(PaymentProviderType.RAZORPAY, adapter.getProviderType());
        }

        @Test
        @DisplayName("Razorpay adapter validates input amount and currency correctly")
        void testAdapterInputValidation() {
            PaymentOrderRequest zeroReq = PaymentOrderRequest.builder()
                    .amount(BigDecimal.ZERO)
                    .currency("INR")
                    .build();
            assertThrows(PaymentProviderException.class, () -> razorpayAdapter.createPaymentOrder(zeroReq));

            PaymentOrderRequest unsupportedCur = PaymentOrderRequest.builder()
                    .amount(new BigDecimal("100.00"))
                    .currency("XYZ")
                    .build();
            assertThrows(PaymentProviderException.class, () -> razorpayAdapter.createPaymentOrder(unsupportedCur));
        }

        @Test
        @DisplayName("Razorpay adapter normalizes created order response with safe checkoutKeyId")
        void testAdapterCreatesNormalizedOrder() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_public_123").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));

            PaymentOrderRequest validReq = PaymentOrderRequest.builder()
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .planCode("career-pro")
                    .build();

            PaymentOrderResult result = razorpayAdapter.createPaymentOrder(validReq);
            assertNotNull(result);
            assertEquals(PaymentProviderType.RAZORPAY, result.getProvider());
            assertTrue(result.getProviderOrderId().startsWith("order_"));
            assertEquals(PaymentNormalizedStatus.ORDER_PENDING, result.getStatus());
            assertEquals("rzp_test_public_123", result.getCheckoutKeyId());
            assertEquals(new BigDecimal("1589.00"), result.getAmount());
        }

        @Test
        @DisplayName("Safe configuration masks secrets and never exposes private credentials")
        void testSafeConfigurationMasking() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_public").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("secret_1234567890abcdef").build()));
            when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("whsec_9876543210zyxw").build()));

            PaymentProviderConfig cfg = razorpayAdapter.getSafeConfiguration();
            assertNotNull(cfg);
            assertEquals("rzp_test_public", cfg.getPublicClientKey());
            assertTrue(cfg.isSecretConfigured());
            assertFalse(cfg.getMaskedSecret().contains("1234567890"));
            assertTrue(cfg.getMaskedSecret().startsWith("sec..."));
            assertTrue(cfg.isWebhookSecretConfigured());
            assertTrue(cfg.getMaskedWebhookSecret().startsWith("whs..."));
        }

        @Test
        @DisplayName("Health check calculates HMAC successfully when configured")
        void testProviderHealthCheckOperational() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_key").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));

            ProviderHealthResult health = razorpayAdapter.checkHealth();
            assertNotNull(health);
            assertTrue(health.isHealthy());
            assertTrue(health.isConfigurationValid());
            assertTrue(health.isCredentialsConfigured());
            assertEquals(PaymentProviderType.RAZORPAY, health.getProvider());
        }

        @Test
        @DisplayName("Health check fails closed when secrets are missing")
        void testProviderHealthCheckFailsClosedWhenMissing() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_key").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.empty());

            ProviderHealthResult health = razorpayAdapter.checkHealth();
            assertNotNull(health);
            assertFalse(health.isHealthy());
            assertFalse(health.isCredentialsConfigured());
            assertTrue(health.getMessage().contains("Missing credentials"));
        }
    }

    @Nested
    @DisplayName("2. Checkout Order Creation & Price Integrity Integration Tests")
    class CheckoutOrderCreationTests {

        private void mockAuth() {
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("user10@hyrrapp.com");
            when(userRepository.findByEmail("user10@hyrrapp.com")).thenReturn(Optional.of(sampleUser));
        }

        @Test
        @DisplayName("Creates checkout payment order using authoritative pricing and persists transaction")
        void testCreateCheckoutOrderSuccess() {
            mockAuth();
            when(billingAccountRepository.findById(100L)).thenReturn(Optional.of(sampleAccount));
            when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));

            PlanPriceSnapshot snapshot = PlanPriceSnapshot.builder()
                    .planId(1L)
                    .planCode("career-pro")
                    .money(Money.of(new BigDecimal("1589.00"), "INR"))
                    .billingInterval(BillingInterval.MONTHLY)
                    .build();
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), eq(BillingInterval.MONTHLY)))
                    .thenReturn(snapshot);

            when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
                PaymentTransactionEntity entity = inv.getArgument(0);
                entity.setId(500L);
                return entity;
            });

            CheckoutOrderRequest req = CheckoutOrderRequest.builder()
                    .planId(1L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .billingAccountId(100L)
                    .idempotencyKey("IDEMP-CHK-999")
                    .build();

            CheckoutOrderResponse res = orchestrationService.createCheckoutOrder(req, authentication);
            assertNotNull(res);
            assertEquals("Career Pro", res.getPlanName());
            assertEquals(new BigDecimal("1589.00"), res.getFinalAmount());
            assertEquals(BigDecimal.ZERO, res.getDiscountAmount());
            assertNotNull(res.getTransactionNo());
            assertNotNull(res.getProviderOrderId());
            assertEquals(PaymentNormalizedStatus.ORDER_PENDING, res.getStatus());
            assertFalse(res.isZeroPaymentRequired());

            ArgumentCaptor<PaymentTransactionEntity> txCaptor = ArgumentCaptor.forClass(PaymentTransactionEntity.class);
            verify(transactionRepository, atLeastOnce()).save(txCaptor.capture());
            PaymentTransactionEntity savedTx = txCaptor.getValue();
            assertEquals(100L, savedTx.getBillingAccountId());
            assertEquals("IDEMP-CHK-999", savedTx.getIdempotencyKey());
            assertEquals(TransactionStatus.PENDING, savedTx.getStatus());
        }

        @Test
        @DisplayName("Applies valid coupon discount and computes server-authoritative payable amount")
        void testCreateCheckoutOrderWithCoupon() {
            mockAuth();
            when(billingAccountRepository.findById(100L)).thenReturn(Optional.of(sampleAccount));
            when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));

            PlanPriceSnapshot snapshot = PlanPriceSnapshot.builder()
                    .planId(1L)
                    .planCode("career-pro")
                    .money(Money.of(new BigDecimal("1589.00"), "INR"))
                    .billingInterval(BillingInterval.MONTHLY)
                    .build();
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), eq(BillingInterval.MONTHLY)))
                    .thenReturn(snapshot);

            CouponValidationResponse couponRes = CouponValidationResponse.builder()
                    .valid(true)
                    .code("SAVE50")
                    .discountAmount(new BigDecimal("500.00"))
                    .finalAmount(new BigDecimal("1089.00"))
                    .currency("INR")
                    .build();
            when(couponService.validateCoupon(any(CouponValidationRequest.class), eq(authentication)))
                    .thenReturn(couponRes);

            when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
                PaymentTransactionEntity entity = inv.getArgument(0);
                entity.setId(501L);
                return entity;
            });

            CheckoutOrderRequest req = CheckoutOrderRequest.builder()
                    .planId(1L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .billingAccountId(100L)
                    .couponCode("SAVE50")
                    .idempotencyKey("IDEMP-CHK-COUPON")
                    .build();

            CheckoutOrderResponse res = orchestrationService.createCheckoutOrder(req, authentication);
            assertNotNull(res);
            assertEquals(new BigDecimal("1589.00"), res.getAmount());
            assertEquals(new BigDecimal("500.00"), res.getDiscountAmount());
            assertEquals(new BigDecimal("1089.00"), res.getFinalAmount());
            assertEquals("SAVE50", res.getCouponCode());

            verify(couponService).reserveCoupon(any(ReserveCouponRequest.class), eq(authentication));
        }

        @Test
        @DisplayName("Handles 100% discount zero-cost checkout without invoking payment provider order")
        void testCreateCheckoutOrderZeroCost() {
            mockAuth();
            when(billingAccountRepository.findById(100L)).thenReturn(Optional.of(sampleAccount));
            when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));

            PlanPriceSnapshot snapshot = PlanPriceSnapshot.builder()
                    .planId(1L)
                    .planCode("career-pro")
                    .money(Money.of(new BigDecimal("1589.00"), "INR"))
                    .billingInterval(BillingInterval.MONTHLY)
                    .build();
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), eq(BillingInterval.MONTHLY)))
                    .thenReturn(snapshot);

            CouponValidationResponse couponRes = CouponValidationResponse.builder()
                    .valid(true)
                    .code("FREE100")
                    .discountAmount(new BigDecimal("1589.00"))
                    .finalAmount(BigDecimal.ZERO)
                    .currency("INR")
                    .build();
            when(couponService.validateCoupon(any(CouponValidationRequest.class), eq(authentication)))
                    .thenReturn(couponRes);

            when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> {
                PaymentTransactionEntity entity = inv.getArgument(0);
                entity.setId(502L);
                return entity;
            });

            CheckoutOrderRequest req = CheckoutOrderRequest.builder()
                    .planId(1L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .billingAccountId(100L)
                    .couponCode("FREE100")
                    .build();

            CheckoutOrderResponse res = orchestrationService.createCheckoutOrder(req, authentication);
            assertNotNull(res);
            assertTrue(res.isZeroPaymentRequired());
            assertEquals(BigDecimal.ZERO, res.getFinalAmount());
            assertEquals(PaymentNormalizedStatus.SUCCEEDED, res.getStatus());
        }

        @Test
        @DisplayName("Replaying the same idempotency key returns the existing pending transaction without duplicate orders")
        void testIdempotentCheckoutReplay() {
            mockAuth();
            when(billingAccountRepository.findById(100L)).thenReturn(Optional.of(sampleAccount));
            when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));

            PlanPriceSnapshot snapshot = PlanPriceSnapshot.builder()
                    .planId(1L)
                    .planCode("career-pro")
                    .money(Money.of(new BigDecimal("1589.00"), "INR"))
                    .billingInterval(BillingInterval.MONTHLY)
                    .build();
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), eq(BillingInterval.MONTHLY)))
                    .thenReturn(snapshot);

            PaymentTransactionEntity existingTx = PaymentTransactionEntity.builder()
                    .id(505L)
                    .transactionNo("TXN-EXISTING-123")
                    .billingAccountId(100L)
                    .providerOrderId("order_existing12345")
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.PENDING)
                    .idempotencyKey("IDEMP-REPEAT-KEY")
                    .build();

            when(transactionRepository.findByIdempotencyKeyAndBillingAccountId("IDEMP-REPEAT-KEY", 100L))
                    .thenReturn(Optional.of(existingTx));

            CheckoutOrderRequest req = CheckoutOrderRequest.builder()
                    .planId(1L)
                    .billingInterval(BillingInterval.MONTHLY)
                    .billingAccountId(100L)
                    .idempotencyKey("IDEMP-REPEAT-KEY")
                    .build();

            CheckoutOrderResponse res = orchestrationService.createCheckoutOrder(req, authentication);
            assertNotNull(res);
            assertEquals("TXN-EXISTING-123", res.getTransactionNo());
            assertEquals("order_existing12345", res.getProviderOrderId());
            verify(transactionRepository, never()).save(argThat(tx -> tx.getId() == null));
        }
    }

    @Nested
    @DisplayName("3. Payment Verification & Subscription Activation Security Tests")
    class PaymentVerificationSecurityTests {

        private void mockAuth() {
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("user10@hyrrapp.com");
            when(userRepository.findByEmail("user10@hyrrapp.com")).thenReturn(Optional.of(sampleUser));
        }

        @Test
        @DisplayName("Valid signature cryptographically verifies payment, marks SUCCEEDED, and activates subscription")
        void testVerifyPaymentSuccess() throws Exception {
            mockAuth();
            String orderId = "order_rzp_order_999";
            String paymentId = "pay_rzp_payment_111";

            // Calculate valid HMAC SHA256
            String payload = orderId + "|" + paymentId;
            String validSignature = razorpayHelper.calculateHmacSha256(payload, TEST_SECRET);

            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(700L)
                    .transactionNo("TXN-VERIFY-123")
                    .billingAccountId(100L)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .planId(1L)
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(orderId)
                    .status(TransactionStatus.PENDING)
                    .build();

            when(transactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));
            when(transactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
            when(planRepository.findById(1L)).thenReturn(Optional.of(samplePlan));

            SubscriptionEntity savedSub = SubscriptionEntity.builder()
                    .id(888L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenReturn(savedSub);

            InvoiceEntity savedInvoice = InvoiceEntity.builder()
                    .id(999L)
                    .invoiceNumber("INV-2026-1001")
                    .build();
            when(superAdminBillingService.generateInvoice(any(PaymentTransactionEntity.class))).thenReturn(savedInvoice);

            PaymentVerificationRequest req = PaymentVerificationRequest.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(validSignature)
                    .build();

            PaymentVerificationResponse res = orchestrationService.verifyAndActivatePayment(req, authentication);
            assertNotNull(res);
            assertTrue(res.isVerified());
            assertEquals(TransactionStatus.SUCCEEDED, res.getStatus());
            assertEquals(888L, res.getSubscriptionId());
            assertEquals("INV-2026-1001", res.getInvoiceNo());

            verify(billingNotificationService).sendPaymentConfirmationNotification(any(), any());
            verify(billingNotificationService).sendSubscriptionActivatedNotification(any());
        }

        @Test
        @DisplayName("SEC-01 Fail-Closed: Invalid signature marks transaction FAILED and throws SecurityException")
        void testVerifyPaymentInvalidSignatureFailsClosed() {
            mockAuth();
            String orderId = "order_rzp_fail_001";
            String paymentId = "pay_rzp_fail_002";
            String invalidSignature = "invalid_forged_signature_hex";

            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(701L)
                    .transactionNo("TXN-FAIL-001")
                    .billingAccountId(100L)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .planId(1L)
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(orderId)
                    .status(TransactionStatus.PENDING)
                    .build();

            when(transactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            PaymentVerificationRequest req = PaymentVerificationRequest.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature(invalidSignature)
                    .build();

            SecurityException ex = assertThrows(SecurityException.class,
                    () -> orchestrationService.verifyAndActivatePayment(req, authentication));
            assertTrue(ex.getMessage().contains("fail-closed"));

            verify(transactionRepository).save(argThat(savedTx ->
                    savedTx.getStatus() == TransactionStatus.FAILED
                            && "INVALID_SIGNATURE".equals(savedTx.getFailureCode())));
            verify(subscriptionRepository, never()).save(any());
        }

        @Test
        @DisplayName("SEC-01 Fail-Closed: Unconfigured secret refuses verification and marks transaction FAILED")
        void testVerifyPaymentUnsetSecretFailsClosed() {
            mockAuth();
            String orderId = "order_rzp_nosecret";
            String paymentId = "pay_rzp_nosecret";

            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.empty());

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(702L)
                    .transactionNo("TXN-NOSEC-001")
                    .billingAccountId(100L)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .planId(1L)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(orderId)
                    .status(TransactionStatus.PENDING)
                    .build();

            when(transactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            PaymentVerificationRequest req = PaymentVerificationRequest.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId(paymentId)
                    .providerSignature("any_sig")
                    .build();

            assertThrows(SecurityException.class, () -> orchestrationService.verifyAndActivatePayment(req, authentication));
            verify(transactionRepository).save(argThat(savedTx -> savedTx.getStatus() == TransactionStatus.FAILED));
        }

        @Test
        @DisplayName("Re-verifying an already-succeeded transaction returns success state idempotently")
        void testVerifyPaymentAlreadySucceededIdempotent() {
            mockAuth();
            String orderId = "order_rzp_done";

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(703L)
                    .transactionNo("TXN-DONE-001")
                    .billingAccountId(100L)
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .subscriptionId(888L)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId(orderId)
                    .providerPaymentId("pay_already_processed")
                    .status(TransactionStatus.SUCCEEDED)
                    .build();

            when(transactionRepository.findByProviderOrderId(orderId)).thenReturn(Optional.of(tx));

            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(888L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findById(888L)).thenReturn(Optional.of(sub));

            PaymentVerificationRequest req = PaymentVerificationRequest.builder()
                    .providerOrderId(orderId)
                    .providerPaymentId("pay_already_processed")
                    .providerSignature("any")
                    .build();

            PaymentVerificationResponse res = orchestrationService.verifyAndActivatePayment(req, authentication);
            assertNotNull(res);
            assertTrue(res.isVerified());
            assertEquals(TransactionStatus.SUCCEEDED, res.getStatus());
            assertEquals(888L, res.getSubscriptionId());
            verify(subscriptionRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation & IDOR Defense Tests")
    class TenantIsolationSecurityTests {

        @Test
        @DisplayName("Rejects cross-tenant access to another customer's payment transaction")
        void testCrossTenantTransactionAccessRejected() {
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("attacker@hyrrapp.com");

            User attacker = User.builder()
                    .id(999L)
                    .email("attacker@hyrrapp.com")
                    .role(Role.USER)
                    .build();
            when(userRepository.findByEmail("attacker@hyrrapp.com")).thenReturn(Optional.of(attacker));

            PaymentTransactionEntity victimTx = PaymentTransactionEntity.builder()
                    .id(404L)
                    .transactionNo("TXN-VICTIM-1")
                    .customerId(10L) // Owned by user 10
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .status(TransactionStatus.PENDING)
                    .build();
            when(transactionRepository.findById(404L)).thenReturn(Optional.of(victimTx));

            TenantAccessViolationException ex = assertThrows(TenantAccessViolationException.class,
                    () -> orchestrationService.getCustomerPaymentStatus(404L, authentication));
            assertTrue(ex.getMessage().contains("do not own"));
        }

        @Test
        @DisplayName("Rejects unauthorized company role (RECRUITER) from accessing company billing transactions")
        void testCompanyRoleAccessEnforced() {
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("recruiter@acme.com");

            User recruiter = User.builder()
                    .id(50L)
                    .email("recruiter@acme.com")
                    .role(Role.USER)
                    .build();
            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiter));

            PaymentTransactionEntity companyTx = PaymentTransactionEntity.builder()
                    .id(405L)
                    .transactionNo("TXN-COMPANY-1")
                    .customerId(200L) // Company ID 200
                    .customerType(PlanAudience.COMPANY)
                    .status(TransactionStatus.SUCCEEDED)
                    .build();
            when(transactionRepository.findById(405L)).thenReturn(Optional.of(companyTx));

            CompanyMember member = CompanyMember.builder()
                    .company(com.hyrrapp.modules.superadmin.entity.Company.builder().id(200L).build())
                    .user(User.builder().id(50L).build())
                    .role(CompanyRole.RECRUITER) // Only Owner/Admin can view billing
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
            when(companyMemberRepository.findByCompanyIdAndUserId(200L, 50L)).thenReturn(Optional.of(member));

            TenantAccessViolationException ex = assertThrows(TenantAccessViolationException.class,
                    () -> orchestrationService.getCustomerPaymentStatus(405L, authentication));
            assertTrue(ex.getMessage().contains("Only Company Owners or Admins"));
        }

        @Test
        @DisplayName("Platform SuperAdmin can access transaction across tenants with privileged audit log")
        void testSuperAdminPrivilegedTransactionAccess() {
            when(authentication.isAuthenticated()).thenReturn(true);
            when(authentication.getName()).thenReturn("superadmin@hyrrapp.com");

            User superAdmin = User.builder()
                    .id(1L)
                    .email("superadmin@hyrrapp.com")
                    .role(Role.SUPER_ADMIN)
                    .build();
            when(userRepository.findByEmail("superadmin@hyrrapp.com")).thenReturn(Optional.of(superAdmin));

            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(406L)
                    .transactionNo("TXN-TENANT-1")
                    .customerId(10L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .provider(PaymentProviderType.RAZORPAY)
                    .status(TransactionStatus.SUCCEEDED)
                    .build();
            when(transactionRepository.findById(406L)).thenReturn(Optional.of(tx));

            CustomerPaymentStatusDto status = orchestrationService.getCustomerPaymentStatus(406L, authentication);
            assertNotNull(status);
            assertEquals("TXN-TENANT-1", status.getTransactionNo());
        }
    }

    @Nested
    @DisplayName("5. Provider Refund & Administrative Status Refresh Tests")
    class RefundAndStatusRefreshTests {

        @Test
        @DisplayName("Initiates provider refund through adapter and returns verified refund ID")
        void testInitiateRefundSuccess() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_key").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));

            PaymentRefundRequest req = PaymentRefundRequest.builder()
                    .providerPaymentId("pay_test_for_refund")
                    .amount(new BigDecimal("1589.00"))
                    .currency("INR")
                    .reason("Customer requested plan downgrade")
                    .build();

            PaymentRefundResult res = razorpayAdapter.initiateRefund(req);
            assertNotNull(res);
            assertEquals(PaymentProviderType.RAZORPAY, res.getProvider());
            assertTrue(res.getProviderRefundId().startsWith("rfnd_"));
            assertEquals(new BigDecimal("1589.00"), res.getAmount());
            assertEquals(PaymentNormalizedStatus.REFUNDED, res.getStatus());
        }

        @Test
        @DisplayName("Status refresh retrieves provider status and updates transaction audit timestamp")
        void testRefreshTransactionStatus() {
            when(settingRepository.findBySettingKey("razorpay_key_id"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue("rzp_test_key").build()));
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder().settingValue(TEST_SECRET).build()));
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .id(800L)
                    .transactionNo("TXN-REFRESH-1")
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_Refresh0000001")
                    .providerPaymentId("pay_Verified000001")
                    .status(TransactionStatus.PENDING)
                    .build();
            when(transactionRepository.findById(800L)).thenReturn(Optional.of(tx));

            PaymentStatusResult result = orchestrationService.refreshTransactionStatus(800L, "superadmin@hyrrapp.com");
            assertNotNull(result);
            assertEquals(PaymentNormalizedStatus.SUCCEEDED, result.getStatus());
            verify(transactionRepository).save(argThat(saved -> saved.getLastStatusCheckAt() != null));
        }
    }
}
