package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.checkout.CheckoutSessionEntity;
import com.hyrrapp.modules.billing.checkout.CheckoutStatus;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.*;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 13: Cryptographic Payment Verification & Fail-Closed Security Engine Tests")
class CryptographicPaymentVerificationSecurityTest {

    private RazorpayHelperService razorpayHelper;
    private PaymentTransactionRepository paymentTransactionRepository;
    private com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository checkoutSessionRepository;
    private PaymentProviderRegistry providerRegistry;
    private BillingOwnershipGuard billingOwnershipGuard;
    private BillingAuditLogRepository auditLogRepository;
    private RazorpayPaymentProviderAdapter razorpayAdapter;
    private BillingSettingRepository settingRepository;

    private PaymentVerificationServiceImpl verificationService;
    private SubscriptionActivationGuard activationGuard;

    private Authentication mockAuth;
    private User testUser;
    private final String KEY_SECRET = "sec_test_secret_key_1234567890abcdef";
    private final String WEBHOOK_SECRET = "whsec_test_secret_9876543210fedcba";

    @BeforeEach
    void setUp() {
        razorpayHelper = new RazorpayHelperService();
        paymentTransactionRepository = mock(PaymentTransactionRepository.class);
        checkoutSessionRepository = mock(com.hyrrapp.modules.billing.checkout.CheckoutSessionRepository.class);
        providerRegistry = mock(PaymentProviderRegistry.class);
        billingOwnershipGuard = mock(BillingOwnershipGuard.class);
        auditLogRepository = mock(BillingAuditLogRepository.class);
        settingRepository = mock(BillingSettingRepository.class);

        when(settingRepository.findBySettingKey("razorpay_key_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_key_secret")
                        .settingValue(KEY_SECRET)
                        .build()));

        when(settingRepository.findBySettingKey("razorpay_webhook_secret"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_webhook_secret")
                        .settingValue(WEBHOOK_SECRET)
                        .build()));

        when(settingRepository.findBySettingKey("razorpay_key_id"))
                .thenReturn(Optional.of(BillingSettingEntity.builder()
                        .settingKey("razorpay_key_id")
                        .settingValue("rzp_test_mockkey123")
                        .build()));

        razorpayAdapter = new RazorpayPaymentProviderAdapter(razorpayHelper, settingRepository);
        when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(razorpayAdapter);

        verificationService = new PaymentVerificationServiceImpl(
                paymentTransactionRepository,
                checkoutSessionRepository,
                providerRegistry,
                billingOwnershipGuard,
                razorpayHelper,
                auditLogRepository
        );

        activationGuard = new SubscriptionActivationGuard();

        mockAuth = mock(Authentication.class);
        when(mockAuth.getName()).thenReturn("testuser@hyrrapp.com");
        testUser = User.builder()
                .id(101L)
                .email("testuser@hyrrapp.com")
                .name("Test User")
                .build();
        when(billingOwnershipGuard.resolvePrincipal(mockAuth)).thenReturn(testUser);
    }

    // =========================================================================
    // 1. CRYPTOGRAPHIC SIGNATURE UNIT TESTS (CONSTANT-TIME)
    // =========================================================================
    @Nested
    @DisplayName("1. Cryptographic Signature Unit Tests")
    class CryptographicSignatureTests {

        @Test
        @DisplayName("1.1 Valid HMAC SHA256 payment signature validates successfully")
        void testValidPaymentSignature() throws Exception {
            String orderId = "order_test_123456";
            String paymentId = "pay_test_987654";
            String signature = razorpayHelper.calculateHmacSha256(orderId + "|" + paymentId, KEY_SECRET);

            boolean valid = razorpayHelper.verifyPaymentSignature(orderId, paymentId, signature, KEY_SECRET);
            assertTrue(valid, "Valid signature must verify successfully");
        }

        @Test
        @DisplayName("1.2 Forged or tampered payment signature is rejected")
        void testForgedPaymentSignature() {
            String orderId = "order_test_123456";
            String paymentId = "pay_test_987654";
            String forgedSignature = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

            boolean valid = razorpayHelper.verifyPaymentSignature(orderId, paymentId, forgedSignature, KEY_SECRET);
            assertFalse(valid, "Forged signature must be rejected");
        }

        @Test
        @DisplayName("1.3 Tampered payment ID with original signature is rejected")
        void testTamperedPaymentIdWithOldSignature() throws Exception {
            String orderId = "order_test_123456";
            String legitimatePaymentId = "pay_legit_111";
            String signature = razorpayHelper.calculateHmacSha256(orderId + "|" + legitimatePaymentId, KEY_SECRET);

            String tamperedPaymentId = "pay_tampered_222";
            boolean valid = razorpayHelper.verifyPaymentSignature(orderId, tamperedPaymentId, signature, KEY_SECRET);
            assertFalse(valid, "Tampered payment ID must be rejected");
        }

        @Test
        @DisplayName("1.4 Missing, blank, or null secret fails closed (never returns true)")
        void testMissingSecretFailsClosed() {
            String orderId = "order_test_123";
            String paymentId = "pay_test_456";
            String signature = "some_signature";

            assertFalse(razorpayHelper.verifyPaymentSignature(orderId, paymentId, signature, null), "Null secret must fail closed");
            assertFalse(razorpayHelper.verifyPaymentSignature(orderId, paymentId, signature, ""), "Empty secret must fail closed");
            assertFalse(razorpayHelper.verifyPaymentSignature(orderId, paymentId, signature, "   "), "Blank secret must fail closed");
        }

        @Test
        @DisplayName("1.5 Missing, null, or blank order/payment ID fails closed")
        void testMissingIdentifiersFailClosed() {
            assertFalse(razorpayHelper.verifyPaymentSignature(null, "pay_1", "sig", KEY_SECRET));
            assertFalse(razorpayHelper.verifyPaymentSignature("", "pay_1", "sig", KEY_SECRET));
            assertFalse(razorpayHelper.verifyPaymentSignature("order_1", null, "sig", KEY_SECRET));
            assertFalse(razorpayHelper.verifyPaymentSignature("order_1", "", "sig", KEY_SECRET));
            assertFalse(razorpayHelper.verifyPaymentSignature("order_1", "pay_1", null, KEY_SECRET));
            assertFalse(razorpayHelper.verifyPaymentSignature("order_1", "pay_1", "", KEY_SECRET));
        }

        @Test
        @DisplayName("1.6 Webhook HMAC SHA256 signature validates correctly and fails closed on invalid body")
        void testWebhookSignatureValidation() throws Exception {
            String rawBody = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"id\":\"pay_123\"}}}";
            String signature = razorpayHelper.calculateHmacSha256(rawBody, WEBHOOK_SECRET);

            assertTrue(razorpayHelper.verifyWebhookSignature(rawBody, signature, WEBHOOK_SECRET), "Valid webhook signature must pass");
            assertFalse(razorpayHelper.verifyWebhookSignature(rawBody + "tampered", signature, WEBHOOK_SECRET), "Tampered body must fail");
            assertFalse(razorpayHelper.verifyWebhookSignature(rawBody, signature, null), "Null webhook secret must fail closed");
        }

        @Test
        @DisplayName("1.7 Constant-time comparison defends against timing attacks")
        void testConstantTimeComparisonResilience() {
            String expected = "abcdef0123456789";
            String exactMatch = "abcdef0123456789";
            String caseVariant = "ABCDEF0123456789";
            String mismatch = "abcdef0123456780";

            assertTrue(razorpayHelper.constantTimeEquals(expected, exactMatch));
            assertTrue(razorpayHelper.constantTimeEquals(expected, caseVariant), "Case-insensitive hex comparison must match");
            assertFalse(razorpayHelper.constantTimeEquals(expected, mismatch));
            assertFalse(razorpayHelper.constantTimeEquals(expected, null));
            assertFalse(razorpayHelper.constantTimeEquals(null, exactMatch));
        }
    }

    // =========================================================================
    // 2. PAYMENT INTEGRITY & SERVER-SIDE VALIDATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Payment Integrity & Server-Side Validation Tests")
    class PaymentIntegrityTests {

        private PaymentTransactionEntity createSamplePendingTx(BigDecimal amount, String currency) {
            return PaymentTransactionEntity.builder()
                    .id(501L)
                    .transactionNo("TXN-TEST-501")
                    .billingAccountId(201L)
                    .customerId(101L)
                    .customerType(PlanAudience.INDIVIDUAL_USER)
                    .customerEmail("testuser@hyrrapp.com")
                    .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                    .planId(1L)
                    .amount(amount)
                    .currency(currency)
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_valid_501")
                    .status(TransactionStatus.PENDING)
                    .version(0L)
                    .build();
        }

        @Test
        @DisplayName("2.1 Legitimate payment details verify successfully and update transaction to SUCCEEDED")
        void testSuccessfulPaymentVerification() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            String validSignature = razorpayHelper.calculateHmacSha256("order_valid_501|pay_valid_501", KEY_SECRET);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature(validSignature)
                    .expectedAmount(new BigDecimal("2999.00"))
                    .expectedCurrency("INR")
                    .build();

            PaymentVerificationResult result = verificationService.verifyPayment(cmd, mockAuth);

            assertTrue(result.isVerified(), "Payment must be verified");
            assertEquals(PaymentVerificationOutcome.VERIFIED_SUCCESS, result.getOutcome());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
            assertEquals("pay_valid_501", tx.getProviderPaymentId());
            assertEquals(PaymentVerificationOutcome.VERIFIED_SUCCESS.name(), tx.getVerificationOutcome());
            assertEquals("HMAC_SHA256_PAYMENT_SIGNATURE", tx.getVerificationMethod());
            assertNotNull(tx.getVerifiedAt());
        }

        @Test
        @DisplayName("2.2 Amount mismatch is detected and rejected without activating payment")
        void testAmountMismatchRejected() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            String validSignature = razorpayHelper.calculateHmacSha256("order_valid_501|pay_valid_501", KEY_SECRET);

            // Attacker attempts to claim they paid 1.00 INR instead of 2999.00 INR
            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature(validSignature)
                    .expectedAmount(new BigDecimal("1.00"))
                    .expectedCurrency("INR")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );

            assertEquals(PaymentVerificationOutcome.AMOUNT_MISMATCH, ex.getOutcome());
            assertEquals(TransactionStatus.FAILED, tx.getStatus());
            assertEquals(PaymentVerificationOutcome.AMOUNT_MISMATCH.name(), tx.getVerificationOutcome());
        }

        @Test
        @DisplayName("2.3 Currency mismatch is detected and rejected safely")
        void testCurrencyMismatchRejected() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            String validSignature = razorpayHelper.calculateHmacSha256("order_valid_501|pay_valid_501", KEY_SECRET);

            // Attacker submits USD for an INR order
            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature(validSignature)
                    .expectedAmount(new BigDecimal("2999.00"))
                    .expectedCurrency("USD")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );

            assertEquals(PaymentVerificationOutcome.CURRENCY_MISMATCH, ex.getOutcome());
            assertEquals(TransactionStatus.FAILED, tx.getStatus());
        }

        @Test
        @DisplayName("2.4 Order ID mismatch is rejected safely")
        void testOrderIdMismatchRejected() {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_mismatched_999")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature("some_signature")
                    .build();

            assertThrows(PaymentVerificationSecurityException.class, () -> verificationService.verifyPayment(cmd, mockAuth));
        }

        @Test
        @DisplayName("2.5 Missing verification secret fails closed immediately")
        void testMissingSecretFailsClosed() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));

            // Secret removed / blank
            when(settingRepository.findBySettingKey("razorpay_key_secret"))
                    .thenReturn(Optional.of(BillingSettingEntity.builder()
                            .settingKey("razorpay_key_secret")
                            .settingValue("")
                            .build()));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature("any_sig")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );

            assertEquals(PaymentVerificationOutcome.FAIL_CLOSED_MISSING_SECRET, ex.getOutcome());
            assertEquals(TransactionStatus.FAILED, tx.getStatus());
        }

        @Test
        @DisplayName("2.6 Idempotent replay: already succeeded transaction returns ALREADY_PROCESSED safely")
        void testIdempotentReplayReturnsAlreadyProcessed() {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setProviderPaymentId("pay_already_settled");
            tx.setVerificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name());
            tx.setSubscriptionId(777L);

            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_already_settled")
                    .providerSignature("existing_sig")
                    .build();

            PaymentVerificationResult result = verificationService.verifyPayment(cmd, mockAuth);

            assertTrue(result.isVerified(), "Already processed transaction must be accepted idempotently");
            assertEquals(PaymentVerificationOutcome.ALREADY_PROCESSED, result.getOutcome());
            assertEquals(777L, result.getSubscriptionId());
            verify(paymentTransactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("2.7 Terminal transaction (FAILED, CANCELLED, REFUNDED) rejects verification transition")
        void testTerminalTransactionRejectsVerification() {
            PaymentTransactionEntity failedTx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            failedTx.setStatus(TransactionStatus.FAILED);
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(failedTx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_after_failure")
                    .providerSignature("any_sig")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );
            assertEquals(PaymentVerificationOutcome.INVALID_STATE_TRANSITION, ex.getOutcome());
        }

        @Test
        @DisplayName("2.8 Hijacked provider payment ID used across different transactions is rejected")
        void testHijackedPaymentIdRejected() {
            PaymentTransactionEntity tx1 = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            tx1.setId(501L);
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx1));

            PaymentTransactionEntity otherTx = PaymentTransactionEntity.builder()
                    .id(999L)
                    .transactionNo("TXN-OTHER-999")
                    .providerPaymentId("pay_reused_elsewhere")
                    .build();
            when(paymentTransactionRepository.findByProviderPaymentId("pay_reused_elsewhere"))
                    .thenReturn(Optional.of(otherTx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_reused_elsewhere")
                    .providerSignature("sig_irrelevant")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );
            assertEquals(PaymentVerificationOutcome.PAYMENT_ID_MISMATCH, ex.getOutcome());
        }

        @Test
        @DisplayName("2.9 Cross-tenant billing account ID mismatch in verification command is rejected")
        void testBillingAccountIdMismatchRejected() {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            tx.setBillingAccountId(201L);
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature("sig_xyz")
                    .billingAccountId(9999L) // Wrong billing account
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );
            assertEquals(PaymentVerificationOutcome.ACCOUNT_MISMATCH, ex.getOutcome());
        }

        @Test
        @DisplayName("2.10 Trusted provider state verification checks capture status and accepts captured payment")
        void testTrustedProviderStateVerificationSuccess() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            String validSignature = razorpayHelper.calculateHmacSha256("order_valid_501|pay_valid_501", KEY_SECRET);

            PaymentStatusResult mockStatusResult = PaymentStatusResult.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(PaymentNormalizedStatus.SUCCEEDED)
                    .signatureVerified(true)
                    .build();

            PaymentProviderAdapter mockAdapter = mock(PaymentProviderAdapter.class);
            when(mockAdapter.getProviderType()).thenReturn(PaymentProviderType.RAZORPAY);
            when(mockAdapter.verifyPaymentSignature("order_valid_501", "pay_valid_501", validSignature)).thenReturn(true);
            when(mockAdapter.getPaymentStatus("order_valid_501", "pay_valid_501")).thenReturn(mockStatusResult);
            when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(mockAdapter);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature(validSignature)
                    .expectedAmount(new BigDecimal("2999.00"))
                    .expectedCurrency("INR")
                    .verifyProviderStatus(true)
                    .build();

            PaymentVerificationResult result = verificationService.verifyPayment(cmd, mockAuth);

            assertTrue(result.isVerified());
            assertEquals(PaymentVerificationOutcome.VERIFIED_SUCCESS, result.getOutcome());
            assertEquals(TransactionStatus.SUCCEEDED, tx.getStatus());
        }

        @Test
        @DisplayName("2.11 Trusted provider state verification rejects uncaptured / authorized only payment")
        void testTrustedProviderStateVerificationRejectsUncaptured() throws Exception {
            PaymentTransactionEntity tx = createSamplePendingTx(new BigDecimal("2999.00"), "INR");
            when(paymentTransactionRepository.findByProviderOrderId("order_valid_501")).thenReturn(Optional.of(tx));
            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(i -> i.getArgument(0));

            String validSignature = razorpayHelper.calculateHmacSha256("order_valid_501|pay_valid_501", KEY_SECRET);

            PaymentStatusResult mockStatusResult = PaymentStatusResult.builder()
                    .provider(PaymentProviderType.RAZORPAY)
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .status(PaymentNormalizedStatus.AUTHORIZED) // Only authorized, NOT captured!
                    .signatureVerified(true)
                    .build();

            PaymentProviderAdapter mockAdapter = mock(PaymentProviderAdapter.class);
            when(mockAdapter.getProviderType()).thenReturn(PaymentProviderType.RAZORPAY);
            when(mockAdapter.verifyPaymentSignature("order_valid_501", "pay_valid_501", validSignature)).thenReturn(true);
            when(mockAdapter.getPaymentStatus("order_valid_501", "pay_valid_501")).thenReturn(mockStatusResult);
            when(providerRegistry.getAdapter(PaymentProviderType.RAZORPAY)).thenReturn(mockAdapter);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_valid_501")
                    .providerPaymentId("pay_valid_501")
                    .providerSignature(validSignature)
                    .expectedAmount(new BigDecimal("2999.00"))
                    .expectedCurrency("INR")
                    .verifyProviderStatus(true)
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> verificationService.verifyPayment(cmd, mockAuth)
            );

            assertEquals(PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED, ex.getOutcome());
            assertEquals(TransactionStatus.PENDING, tx.getStatus());
        }
    }

    // =========================================================================
    // 3. SUBSCRIPTION ACTIVATION GUARD & AUTHORIZATION DEFENSE TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Subscription Activation Guard & Security Defense Tests")
    class SubscriptionActivationGuardTests {

        @Test
        @DisplayName("3.1 Guard blocks unverified transaction from activating subscription")
        void testGuardBlocksUnverifiedTransaction() {
            PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-TAMPER-001")
                    .status(TransactionStatus.SUCCEEDED) // Attacker forged database status to SUCCEEDED
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .verificationOutcome(null) // Lacks cryptographic proof!
                    .providerOrderId("order_fake")
                    .providerPaymentId("pay_fake")
                    .build();

            PaymentVerificationSecurityException ex = assertThrows(
                    PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertPaymentVerifiedBeforeActivation(tx)
            );

            assertEquals(PaymentVerificationOutcome.INVALID_SIGNATURE, ex.getOutcome());
        }

        @Test
        @DisplayName("3.2 Guard blocks pending or failed transactions from activating subscription")
        void testGuardBlocksPendingOrFailedTransactions() {
            PaymentTransactionEntity pendingTx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-PENDING")
                    .status(TransactionStatus.PENDING)
                    .amount(new BigDecimal("2999.00"))
                    .build();

            PaymentTransactionEntity failedTx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-FAILED")
                    .status(TransactionStatus.FAILED)
                    .amount(new BigDecimal("2999.00"))
                    .build();

            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertPaymentVerifiedBeforeActivation(pendingTx));
            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertPaymentVerifiedBeforeActivation(failedTx));
            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertPaymentVerifiedBeforeActivation(null));
        }

        @Test
        @DisplayName("3.3 Guard allows verified paid transaction")
        void testGuardAllowsVerifiedPaidTransaction() {
            PaymentTransactionEntity verifiedTx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-LEGIT-001")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(new BigDecimal("2999.00"))
                    .currency("INR")
                    .providerOrderId("order_123")
                    .providerPaymentId("pay_123")
                    .verificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name())
                    .build();

            assertDoesNotThrow(() -> activationGuard.assertPaymentVerifiedBeforeActivation(verifiedTx));
        }

        @Test
        @DisplayName("3.4 Guard allows explicitly verified zero-cost checkout")
        void testGuardAllowsZeroCostTransaction() {
            PaymentTransactionEntity zeroTx = PaymentTransactionEntity.builder()
                    .transactionNo("TXN-ZERO-001")
                    .status(TransactionStatus.SUCCEEDED)
                    .amount(BigDecimal.ZERO)
                    .currency("INR")
                    .verificationOutcome(PaymentVerificationOutcome.ZERO_COST_VERIFIED.name())
                    .build();

            assertDoesNotThrow(() -> activationGuard.assertPaymentVerifiedBeforeActivation(zeroTx));
        }

        @Test
        @DisplayName("3.5 Guard blocks non-completed checkout session from fulfillment")
        void testGuardBlocksNonCompletedSession() {
            CheckoutSessionEntity expiredSession = CheckoutSessionEntity.builder()
                    .checkoutReference("CHK-EXP")
                    .status(CheckoutStatus.EXPIRED)
                    .payableAmount(new BigDecimal("2999.00"))
                    .build();

            CheckoutSessionEntity createdSession = CheckoutSessionEntity.builder()
                    .checkoutReference("CHK-CREATED")
                    .status(CheckoutStatus.CREATED)
                    .payableAmount(new BigDecimal("2999.00"))
                    .build();

            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertCheckoutSessionVerifiedBeforeActivation(expiredSession));
            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertCheckoutSessionVerifiedBeforeActivation(createdSession));
            assertThrows(PaymentVerificationSecurityException.class,
                    () -> activationGuard.assertCheckoutSessionVerifiedBeforeActivation(null));
        }

        @Test
        @DisplayName("3.6 Cross-tenant IDOR verification attempt is blocked")
        void testCrossTenantVerificationBlocked() {
            PaymentTransactionEntity otherTenantTx = PaymentTransactionEntity.builder()
                    .id(999L)
                    .transactionNo("TXN-OTHER-TENANT")
                    .billingAccountId(9999L)
                    .customerId(9999L)
                    .providerOrderId("order_other_tenant")
                    .amount(new BigDecimal("2999.00"))
                    .status(TransactionStatus.PENDING)
                    .build();

            when(paymentTransactionRepository.findByProviderOrderId("order_other_tenant")).thenReturn(Optional.of(otherTenantTx));
            doThrow(new AccessDeniedException("Access denied: You do not own this billing transaction"))
                    .when(billingOwnershipGuard).assertCanAccessTransaction(mockAuth, otherTenantTx);

            PaymentVerificationCommand cmd = PaymentVerificationCommand.builder()
                    .providerOrderId("order_other_tenant")
                    .providerPaymentId("pay_123")
                    .providerSignature("sig_123")
                    .build();

            assertThrows(AccessDeniedException.class, () -> verificationService.verifyPayment(cmd, mockAuth));
        }
    }
}
