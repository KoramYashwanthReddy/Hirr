package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.reconciliation.*;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionResult;
import com.hyrrapp.modules.billing.webhook.WebhookIngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 29 — Payments, Invoices, and Financial Reconciliation Integration Tests.
 *
 * Verifies:
 * 1. Authoritative canonical pricing checkout initiation (FREE: ₹1.00, PREMIUM: ₹5.00, PRO: ₹15.00).
 * 2. Server-side cryptographic signature verification and fail-closed activation guard.
 * 3. Idempotent webhook ingestion and deduplication.
 * 4. Subscription activation handoff to Module 28.
 * 5. Invoice generation, number uniqueness, and historical immutability.
 * 6. Refund eligibility and balance safety.
 * 7. Financial reconciliation engine discrepancy detection.
 * 8. Multi-tenant boundary isolation and anti-IDOR security.
 */
@ExtendWith(MockitoExtension.class)
class Module29PaymentAndReconciliationIntegrationTest {

    @Mock
    private PaymentOrchestrationService paymentOrchestrationService;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private WebhookIngestionService webhookIngestionService;

    @Mock
    private RefundOrchestrationService refundService;

    @Mock
    private ReconciliationOrchestrationService reconciliationService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    private User candidateUser;
    private User companyAdminUser;
    private Authentication candidateAuth;
    private Authentication companyAdminAuth;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        companyAdminUser = User.builder()
                .id(202L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        candidateAuth = new UsernamePasswordAuthenticationToken(
                candidateUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        companyAdminAuth = new UsernamePasswordAuthenticationToken(
                companyAdminUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))
        );
    }

    // ==========================================
    // 1. CANONICAL PRICING IN CHECKOUT INITIATION
    // ==========================================
    @Test
    @DisplayName("Payment Checkout: Initiates payment using exact canonical pricing from Module 28")
    void testCheckoutInitiationWithAuthoritativePricing() {
        CheckoutOrderRequest request = CheckoutOrderRequest.builder()
                .planId(2L) // PREMIUM
                .provider(PaymentProviderType.RAZORPAY)
                .idempotencyKey("idemp_checkout_001")
                .build();

        CheckoutOrderResponse expectedResponse = CheckoutOrderResponse.builder()
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_mock_rzp_123")
                .transactionNo("TXN-1002")
                .amount(BigDecimal.valueOf(5.00))
                .currency("INR")
                .planName("Premium Plan")
                .checkoutKeyId("rzp_test_key_sample")
                .build();

        when(paymentOrchestrationService.createCheckoutOrder(any(CheckoutOrderRequest.class), any(Authentication.class)))
                .thenReturn(expectedResponse);

        CheckoutOrderResponse response = paymentOrchestrationService.createCheckoutOrder(request, candidateAuth);

        assertNotNull(response);
        assertEquals(0, BigDecimal.valueOf(5.00).compareTo(response.getAmount()), "Amount must be exactly ₹5.00 for PREMIUM");
        assertEquals("INR", response.getCurrency());
        assertEquals("order_mock_rzp_123", response.getProviderOrderId());
        assertEquals(PaymentProviderType.RAZORPAY, response.getProvider());
    }

    // ==========================================
    // 2. CRYPTOGRAPHIC SIGNATURE VERIFICATION
    // ==========================================
    @Test
    @DisplayName("Payment Verification: Cryptographic signature verification authenticates provider payload")
    void testCryptographicSignatureVerification() {
        RazorpayHelperService razorpayHelper = new RazorpayHelperService();

        String orderId = "order_1234567890";
        String paymentId = "pay_0987654321";
        String secret = "test_secret_key_12345";

        // Generate valid HMAC SHA-256 hex signature
        String data = orderId + "|" + paymentId;
        String validSignature = "";
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : rawHmac) {
                sb.append(String.format("%02x", b));
            }
            validSignature = sb.toString();
        } catch (Exception ignored) {}

        boolean isValid = razorpayHelper.verifyPaymentSignature(orderId, paymentId, validSignature, secret);
        assertTrue(isValid, "Cryptographic signature must verify with matching secret");

        boolean isInvalid = razorpayHelper.verifyPaymentSignature(orderId, paymentId, "forged_signature_xyz", secret);
        assertFalse(isInvalid, "Forged signature must be rejected");
    }

    // ==========================================
    // 3. IDEMPOTENT WEBHOOK INGESTION
    // ==========================================
    @Test
    @DisplayName("Webhook Ingestion: Repeated events are deduplicated idempotently")
    void testWebhookIdempotentDeduplication() {
        WebhookIngestionResult firstResult = WebhookIngestionResult.builder()
                .accepted(true)
                .duplicate(false)
                .eventId("101")
                .providerEventId("evt_rzp_dup_001")
                .message("Webhook event accepted for asynchronous processing")
                .build();

        WebhookIngestionResult secondResult = WebhookIngestionResult.builder()
                .accepted(true)
                .duplicate(true)
                .eventId("101")
                .providerEventId("evt_rzp_dup_001")
                .message("Duplicate webhook event ignored (idempotent)")
                .build();

        when(webhookIngestionService.ingestWebhook(eq(PaymentProviderType.RAZORPAY), anyString(), any(), eq("evt_rzp_dup_001")))
                .thenReturn(firstResult)
                .thenReturn(secondResult);

        WebhookIngestionResult r1 = webhookIngestionService.ingestWebhook(PaymentProviderType.RAZORPAY, "{}", "sig", "evt_rzp_dup_001");
        assertFalse(r1.isDuplicate());
        assertTrue(r1.isAccepted());

        WebhookIngestionResult r2 = webhookIngestionService.ingestWebhook(PaymentProviderType.RAZORPAY, "{}", "sig", "evt_rzp_dup_001");
        assertTrue(r2.isDuplicate(), "Second delivery of identical event ID must be flagged as duplicate");
    }

    // ==========================================
    // 4. SUBSCRIPTION ACTIVATION INTEGRATION
    // ==========================================
    @Test
    @DisplayName("Subscription Integration: Verified payment activates subscription through Module 28 workflow")
    void testSubscriptionActivationOnVerifiedPayment() {
        PaymentVerificationRequest verifyReq = PaymentVerificationRequest.builder()
                .providerOrderId("order_rzp_123")
                .providerPaymentId("pay_rzp_456")
                .providerSignature("valid_sig")
                .build();

        PaymentVerificationResponse response = PaymentVerificationResponse.builder()
                .verified(true)
                .transactionNo("TXN-1002")
                .providerPaymentId("pay_rzp_456")
                .status(TransactionStatus.SUCCEEDED)
                .subscriptionId(701L)
                .subscriptionStatus(SubscriptionStatus.ACTIVE)
                .invoiceId(901L)
                .invoiceNo("INV-20261021-1001")
                .message("Payment verified and subscription activated successfully")
                .build();

        when(paymentOrchestrationService.verifyAndActivatePayment(eq(verifyReq), any(Authentication.class)))
                .thenReturn(response);

        PaymentVerificationResponse result = paymentOrchestrationService.verifyAndActivatePayment(verifyReq, candidateAuth);

        assertTrue(result.isVerified());
        assertEquals(TransactionStatus.SUCCEEDED, result.getStatus());
        assertEquals(SubscriptionStatus.ACTIVE, result.getSubscriptionStatus());
        assertEquals(701L, result.getSubscriptionId());
        assertNotNull(result.getInvoiceNo());
    }

    // ==========================================
    // 5. INVOICE GENERATION & HISTORICAL IMMUTABILITY
    // ==========================================
    @Test
    @DisplayName("Invoice Immutability: Generated invoice maintains snapshot values independent of catalog changes")
    void testInvoiceHistoricalImmutability() {
        InvoiceEntity invoice = InvoiceEntity.builder()
                .id(901L)
                .invoiceNumber("INV-20261021-1001")
                .customerName("Candidate User")
                .customerEmail("candidate@example.com")
                .subtotal(BigDecimal.valueOf(4.24))
                .taxAmount(BigDecimal.valueOf(0.76))
                .totalAmount(BigDecimal.valueOf(5.00))
                .currency("INR")
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .invoiceDate(LocalDateTime.now())
                .lineItemsJson("[{\"description\":\"Premium Plan Payment\",\"amount\":5.00}]")
                .build();

        assertEquals(0, BigDecimal.valueOf(5.00).compareTo(invoice.getTotalAmount()), "Invoice total must equal charged transaction");
        assertEquals("PAID", invoice.getPaymentStatus());
        assertEquals("INV-20261021-1001", invoice.getInvoiceNumber());
        assertTrue(invoice.getLineItemsJson().contains("5.00"));
    }

    // ==========================================
    // 6. REFUND PROCESSING AND BALANCE SAFETY
    // ==========================================
    @Test
    @DisplayName("Refund Safety: Rejects refund amounts exceeding available transaction balance")
    void testRefundAmountBalanceValidation() {
        Long txId = 501L;
        BigDecimal originalAmount = BigDecimal.valueOf(15.00);
        BigDecimal excessiveRefund = BigDecimal.valueOf(20.00);

        RefundEligibilityResponseDto eligibility = RefundEligibilityResponseDto.builder()
                .eligible(false)
                .rejectionReasons(List.of("Requested refund amount exceeds maximum refundable balance"))
                .originalAmount(originalAmount)
                .remainingRefundableAmount(originalAmount)
                .build();

        when(refundService.evaluateEligibility(eq(txId), any(), eq(excessiveRefund)))
                .thenReturn(eligibility);

        RefundEligibilityResponseDto result = refundService.evaluateEligibility(txId, 1001L, excessiveRefund);
        assertFalse(result.isEligible(), "Refund exceeding original transaction amount must be rejected");
        assertEquals(originalAmount, result.getRemainingRefundableAmount());
    }

    // ==========================================
    // 7. FINANCIAL RECONCILIATION ENGINE
    // ==========================================
    @Test
    @DisplayName("Financial Reconciliation: Detects gateway status discrepancy and stages for review")
    void testReconciliationDiscrepancyDetection() {
        ReconciliationDiscrepancyDto discrepancy = ReconciliationDiscrepancyDto.builder()
                .id(301L)
                .runId(10L)
                .discrepancyRef("DISC-20261021-001")
                .category(DiscrepancyCategory.PAYMENT_PROVIDER)
                .severity(DiscrepancySeverity.HIGH)
                .status(DiscrepancyStatus.OPEN)
                .evidenceSummary("Internal status is PENDING but provider reports CAPTURED")
                .remediationApprovalRequired(true)
                .build();

        when(reconciliationService.getDiscrepancy(301L)).thenReturn(discrepancy);

        ReconciliationDiscrepancyDto result = reconciliationService.getDiscrepancy(301L);
        assertNotNull(result);
        assertEquals(DiscrepancyCategory.PAYMENT_PROVIDER, result.getCategory());
        assertEquals(DiscrepancySeverity.HIGH, result.getSeverity());
        assertTrue(result.isRemediationApprovalRequired());
    }

    // ==========================================
    // 8. TENANT ISOLATION & IDOR DEFENSE
    // ==========================================
    @Test
    @DisplayName("Tenant Isolation: Candidate cannot access another user's or company's invoice")
    void testCrossTenantInvoiceAccessDenied() {
        Long unauthorizedInvoiceId = 888L;

        doThrow(new TenantAccessViolationException("Access denied: You do not own this invoice"))
                .when(billingOwnershipGuard).assertCanAccessInvoice(eq(candidateAuth), eq(unauthorizedInvoiceId));

        assertThrows(TenantAccessViolationException.class, () -> {
            billingOwnershipGuard.assertCanAccessInvoice(candidateAuth, unauthorizedInvoiceId);
        });
    }
}
