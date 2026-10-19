package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.dto.SubscriptionArchitectureStatusDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingNotificationService;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SubscriptionArchitectureService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionModule01ArchitectureTest {

    @Mock
    private SubscriptionPlanRepository planRepository;
    @Mock
    private AddonProductRepository addonRepository;
    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;
    @Mock
    private CreditLedgerRepository creditLedgerRepository;
    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private RefundRepository refundRepository;
    @Mock
    private BillingSettingRepository settingRepository;
    @Mock
    private BillingAuditLogRepository auditLogRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RazorpayHelperService razorpayHelper;
    @Mock
    private BillingNotificationService billingNotificationService;

    private SuperAdminBillingService billingService;
    private SubscriptionArchitectureService architectureService;

    @BeforeEach
    void setUp() {
        billingService = new SuperAdminBillingService(
                planRepository,
                addonRepository,
                subscriptionRepository,
                transactionRepository,
                invoiceRepository,
                refundRepository,
                settingRepository,
                auditLogRepository,
                companyRepository,
                userRepository,
                razorpayHelper,
                billingNotificationService
        );

        architectureService = new SubscriptionArchitectureService(
                planRepository,
                subscriptionRepository,
                transactionRepository,
                invoiceRepository,
                refundRepository,
                addonRepository,
                addonPurchaseRepository,
                creditLedgerRepository,
                settingRepository,
                auditLogRepository
        );
    }

    @Test
    @DisplayName("SEC-01: Payment verification must fail closed when Razorpay secret is missing or empty")
    void testVerifyPaymentFailClosedWhenSecretMissing() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(1L)
                .transactionNo("TXN-001")
                .providerOrderId("order_abc123")
                .status(TransactionStatus.PENDING)
                .amount(new BigDecimal("2999"))
                .currency("INR")
                .build();

        when(transactionRepository.findByProviderOrderId("order_abc123")).thenReturn(Optional.of(tx));
        when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.empty());

        SecurityException ex = assertThrows(SecurityException.class, () ->
                billingService.verifyPayment("order_abc123", "pay_xyz", "sig_invalid", "admin@hyrrapp.com"));

        assertTrue(ex.getMessage().contains("fail-closed"));
        assertEquals(TransactionStatus.FAILED, tx.getStatus());
        assertEquals("Payment provider secret not configured (fail-closed)", tx.getFailureReason());
        verify(transactionRepository, times(1)).save(tx);
    }

    @Test
    @DisplayName("SEC-01: Payment verification must fail when signature verification fails with configured secret")
    void testVerifyPaymentFailClosedWhenSignatureMismatch() {
        PaymentTransactionEntity tx = PaymentTransactionEntity.builder()
                .id(2L)
                .transactionNo("TXN-002")
                .providerOrderId("order_def456")
                .status(TransactionStatus.PENDING)
                .amount(new BigDecimal("4999"))
                .currency("INR")
                .build();

        BillingSettingEntity secretSetting = BillingSettingEntity.builder()
                .settingKey("razorpay_key_secret")
                .settingValue("actual_secret_value")
                .build();

        when(transactionRepository.findByProviderOrderId("order_def456")).thenReturn(Optional.of(tx));
        when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.of(secretSetting));
        when(razorpayHelper.verifyPaymentSignature("order_def456", "pay_bad", "sig_tampered", "actual_secret_value")).thenReturn(false);

        SecurityException ex = assertThrows(SecurityException.class, () ->
                billingService.verifyPayment("order_def456", "pay_bad", "sig_tampered", "admin@hyrrapp.com"));

        assertTrue(ex.getMessage().contains("signature verification failed"));
        assertEquals(TransactionStatus.FAILED, tx.getStatus());
        verify(transactionRepository, times(1)).save(tx);
    }

    @Test
    @DisplayName("SEC-02: Webhook processor must fail closed when webhook secret is missing")
    void testWebhookFailClosedWhenSecretMissing() {
        when(settingRepository.findBySettingKey("razorpay_webhook_secret")).thenReturn(Optional.empty());

        Map<String, Object> result = billingService.processWebhook("{}", "sig", "payment.authorized");

        assertEquals("rejected", result.get("status"));
        assertEquals("Webhook secret not configured", result.get("message"));
    }

    @Test
    @DisplayName("ARCH-01: Plan creation must reject duplicate plan codes and preserve database integrity")
    void testCreatePlanRejectsDuplicateCode() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("name", "Enterprise Plan");
        payload.put("code", "enterprise-tier");

        when(planRepository.findByCode("enterprise-tier")).thenReturn(Optional.of(new SubscriptionPlanEntity()));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                billingService.createPlan(payload, "admin@hyrrapp.com"));

        assertTrue(ex.getMessage().contains("already exists"));
        verify(planRepository, never()).save(any());
    }

    @Test
    @DisplayName("ARCH-02: SubscriptionArchitectureService reports verified Module 01 status, database tables, and roadmap progress")
    void testArchitectureStatusDtoIntegrity() {
        when(planRepository.count()).thenReturn(5L);
        when(subscriptionRepository.count()).thenReturn(12L);
        when(transactionRepository.count()).thenReturn(45L);
        when(invoiceRepository.count()).thenReturn(38L);
        when(refundRepository.count()).thenReturn(2L);
        when(addonRepository.count()).thenReturn(4L);
        when(addonPurchaseRepository.count()).thenReturn(7L);
        when(creditLedgerRepository.count()).thenReturn(19L);
        when(settingRepository.count()).thenReturn(8L);
        when(auditLogRepository.count()).thenReturn(95L);

        SubscriptionArchitectureStatusDto status = architectureService.getArchitectureStatus();

        assertNotNull(status);
        assertEquals("01", status.getModuleNumber());
        assertEquals("VERIFIED", status.getModuleStatus());
        assertEquals("RECONCILED_AND_VERIFIED", status.getOverallSubsystemHealth());

        // Domain boundaries health
        assertNotNull(status.getDomainBoundariesHealth());
        assertTrue(status.getDomainBoundariesHealth().containsKey("Subscription Catalog"));
        assertTrue(status.getDomainBoundariesHealth().containsKey("Payment Processing"));

        // Security posture
        assertNotNull(status.getSecurityPosture());
        assertEquals(true, status.getSecurityPosture().get("failClosedPaymentVerification"));
        assertEquals(true, status.getSecurityPosture().get("failClosedWebhookVerification"));

        // Database integrity
        assertNotNull(status.getDatabaseIntegrity());
        assertEquals(10, status.getDatabaseIntegrity().get("tablesTracked"));
        assertEquals(5L, status.getDatabaseIntegrity().get("planCount"));
        assertEquals(12L, status.getDatabaseIntegrity().get("subscriptionCount"));

        // Roadmap progress
        assertNotNull(status.getRoadmapProgress());
        assertEquals(60, status.getRoadmapProgress().get("totalModules"));
        assertEquals(1, status.getRoadmapProgress().get("verifiedModules"));

        // Test verification summary
        assertNotNull(status.getTestVerificationSummary());
        assertEquals(12, status.getTestVerificationSummary().get("verifiedSuitesCount"));
    }
}
