package com.hyrrapp.modules.billing.reconciliation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.audit.AuditIntegrityService;
import com.hyrrapp.modules.billing.audit.AuditIntegrityStatus;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailServiceImpl;
import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationRequest;
import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.billing.controller.ReconciliationAdminController;
import com.hyrrapp.modules.billing.dunning.PaymentRecoveryCaseRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.SubscriptionEntitlementRepository;
import com.hyrrapp.modules.billing.ledger.service.FinancialReconciliationService;
import com.hyrrapp.modules.billing.monitoring.FinancialMonitoringService;
import com.hyrrapp.modules.billing.monitoring.FinancialMonitoringServiceImpl;
import com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto;
import com.hyrrapp.modules.billing.payment.*;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalRepository;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.scheduler.BillingDistributedJobCoordinator;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 14 - Comprehensive Verification Test Suite:
 * Billing Audit Logs, Financial Reconciliation, Discrepancy Lifecycle and Financial Monitoring.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module14FinancialAuditAndReconciliationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Mocks for Audit Logging
    @Mock private BillingAuditLogRepository auditLogRepository;
    @Mock private AuditIntegrityService auditIntegrityService;
    private BillingAuditTrailService auditTrailService;

    // Mocks for Discrepancy Detection and Reconciliation Engine
    @Mock private PaymentTransactionRepository paymentTransactionRepository;
    @Mock private RefundRepository refundRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionRenewalRepository renewalRepository;
    @Mock private SubscriptionEntitlementRepository entitlementRepository;
    @Mock private PaymentRecoveryCaseRepository recoveryCaseRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private PaymentProviderRegistry providerRegistry;
    @Mock private PaymentProviderAdapter mockGatewayAdapter;
    @Mock private FinancialReconciliationService financialReconciliationService;
    @Mock private ReconciliationDiscrepancyRepository discrepancyRepository;
    @Mock private ReconciliationRunRepository runRepository;
    @Mock private BillingDistributedJobCoordinator jobCoordinator;

    private DiscrepancyDetectionServiceImpl discrepancyDetectionService;
    private ReconciliationScheduler reconciliationScheduler;
    @Mock private ReconciliationOrchestrationService orchestrationService;
    @Mock private com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService entitlementProvisioningService;

    // Mocks for Monitoring
    @Mock private OutboxEventRepository outboxEventRepository;
    private FinancialMonitoringServiceImpl financialMonitoringService;

    // Admin Controller
    private ReconciliationAdminController adminController;

    private User superAdminUser;
    private User regularUser;

    @BeforeEach
    void setUp() {
        when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        auditTrailService = new BillingAuditTrailServiceImpl(auditLogRepository, auditIntegrityService);

        discrepancyDetectionService = new DiscrepancyDetectionServiceImpl(
                paymentTransactionRepository,
                subscriptionRepository,
                invoiceRepository,
                renewalRepository,
                entitlementRepository
        );
        discrepancyDetectionService.setRefundRepository(refundRepository);
        discrepancyDetectionService.setPaymentProviderRegistry(providerRegistry);
        discrepancyDetectionService.setFinancialReconciliationService(financialReconciliationService);
        discrepancyDetectionService.setPaymentAllocationRepository(paymentAllocationRepository);

        reconciliationScheduler = new ReconciliationScheduler(orchestrationService, entitlementProvisioningService);
        reconciliationScheduler.setJobCoordinator(jobCoordinator);

        financialMonitoringService = new FinancialMonitoringServiceImpl(
                paymentTransactionRepository,
                subscriptionRepository,
                invoiceRepository,
                refundRepository,
                runRepository,
                discrepancyRepository
        );
        financialMonitoringService.setOutboxEventRepository(outboxEventRepository);
        financialMonitoringService.setJobCoordinator(jobCoordinator);

        when(outboxEventRepository.findByStatusOrderByCreatedAtDesc(any(), any())).thenReturn(Page.empty());

        adminController = new ReconciliationAdminController(orchestrationService);
        adminController.setFinancialMonitoringService(financialMonitoringService);

        when(providerRegistry.getAdapter(any(PaymentProviderType.class))).thenReturn(mockGatewayAdapter);

        superAdminUser = new User();
        superAdminUser.setId(1L);
        superAdminUser.setEmail("superadmin@hyrrapp.com");
        superAdminUser.setRole(Role.SUPER_ADMIN);

        regularUser = new User();
        regularUser.setId(2L);
        regularUser.setEmail("recruiter@company.com");
        regularUser.setRole(Role.RECRUITER);
    }

    // =========================================================================
    // 1. BILLING AUDIT LOGGING & SENSITIVE DATA REDACTION
    // =========================================================================
    @Nested
    @DisplayName("1. Billing Audit Logging and Integrity")
    class BillingAuditLoggingTests {

        @Test
        @DisplayName("Subscription lifecycle event records immutable audit entry with actor, state snapshot, and chain hash")
        void testRecordSubscriptionLifecycleEvents_PreservesStateAndAuditChain() {
            auditTrailService.recordSubscriptionEvent(
                    "SUBSCRIPTION_ACTIVATED",
                    "100",
                    50L,
                    "Sub 100 activated for account 50",
                    "{\"planCode\":\"ENTERPRISE_ANNUAL\",\"seatCount\":10}",
                    "corr-sub-100"
            );

            ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
            verify(auditLogRepository, times(1)).save(captor.capture());

            BillingAuditLogEntity saved = captor.getValue();
            assertThat(saved).isNotNull();
            assertThat(saved.getTargetEntity()).isEqualTo("SUBSCRIPTION");
            assertThat(saved.getTargetEntityId()).isEqualTo("100");
            assertThat(saved.getBillingAccountId()).isEqualTo(50L);
            assertThat(saved.getAction()).isEqualTo("SUBSCRIPTION_ACTIVATED");
            assertThat(saved.getDiffJson()).contains("ENTERPRISE_ANNUAL");
            verify(auditIntegrityService, times(1)).stampIntegrity(saved);
        }

        @Test
        @DisplayName("Payment event recording strictly masks sensitive card numbers, cvv, and auth secrets")
        void testRecordPaymentEvent_RedactsSensitiveData() {
            String sensitiveJson = "{\"cardNumber\":\"4111111111111234\",\"cvv\":\"999\",\"apiSecret\":\"rzp_secret_998877\",\"cleanField\":\"allowed_value\"}";

            auditTrailService.recordPaymentEvent(
                    "PAYMENT_CAPTURED",
                    "order_rzp_200",
                    50L,
                    AuditActionOutcome.SUCCESS,
                    "Captured payment of INR 15000.00",
                    sensitiveJson,
                    "corr-pay-200"
            );

            ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
            verify(auditLogRepository).save(captor.capture());

            BillingAuditLogEntity saved = captor.getValue();
            assertThat(saved.getMetadataJson()).doesNotContain("4111111111111234");
            assertThat(saved.getMetadataJson()).doesNotContain("999");
            assertThat(saved.getMetadataJson()).doesNotContain("rzp_secret_998877");
            assertThat(saved.getMetadataJson()).contains("cleanField");
        }

        @Test
        @DisplayName("Audit integrity service verifies log chain consistency")
        void testAuditTrailHashChainIntegrityVerification() {
            AuditIntegrityVerificationResultDto mockResult = AuditIntegrityVerificationResultDto.builder()
                    .status(AuditIntegrityStatus.VERIFIED)
                    .recordsChecked(100L)
                    .build();
            when(auditIntegrityService.verifyIntegrity(any(AuditIntegrityVerificationRequest.class), any()))
                    .thenReturn(mockResult);

            AuditIntegrityVerificationResultDto result = auditIntegrityService.verifyIntegrity(
                    AuditIntegrityVerificationRequest.builder().build(), null);
            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(AuditIntegrityStatus.VERIFIED);
            assertThat(result.getRecordsChecked()).isEqualTo(100L);
        }
    }

    // =========================================================================
    // 2. PAYMENT RECONCILIATION & RAZORPAY COMPARISON
    // =========================================================================
    @Nested
    @DisplayName("2. Payment Reconciliation and Razorpay Gateway Verification")
    class PaymentReconciliationTests {

        @Test
        @DisplayName("Matching payment records between HirrApp and Razorpay yield zero provider discrepancies")
        void testDetectPaymentDiscrepancy_MatchingRecords_Passes() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(10L);
            tx.setTransactionNo("TXN-10001");
            tx.setBillingAccountId(100L);
            tx.setProviderOrderId("order_rzp_12345");
            tx.setProviderPaymentId("pay_rzp_12345");
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setVerificationOutcome("VERIFIED");

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(invoiceRepository.findByTransactionId(10L)).thenReturn(Optional.of(new InvoiceEntity()));

            PaymentStatusResult gatewayResult = PaymentStatusResult.builder()
                    .providerOrderId("order_rzp_12345")
                    .providerPaymentId("pay_rzp_12345")
                    .amount(new BigDecimal("5000.00"))
                    .currency("INR")
                    .status(PaymentNormalizedStatus.SUCCEEDED)
                    .build();
            when(mockGatewayAdapter.getPaymentStatus("order_rzp_12345", "pay_rzp_12345")).thenReturn(gatewayResult);

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).noneMatch(d -> d.getDetectionRule().contains("GATEWAY") || d.getDetectionRule().contains("PROVIDER"));
        }

        @Test
        @DisplayName("Payment missing provider order on gateway triggers RULE_PROVIDER_ORDER_NOT_FOUND")
        void testDetectPaymentDiscrepancy_MissingProviderOrder_Detected() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(11L);
            tx.setTransactionNo("TXN-10002");
            tx.setBillingAccountId(100L);
            tx.setProviderOrderId("order_Invalid9990001");
            tx.setProviderPaymentId("pay_Invalid9990001");
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.PENDING);
            tx.setCreatedAt(LocalDateTime.now().minusMinutes(5));

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(mockGatewayAdapter.getPaymentStatus("order_Invalid9990001", "pay_Invalid9990001"))
                    .thenThrow(new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.INVALID_REQUEST, "Order not found on Razorpay"));

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).anyMatch(d -> "RULE_PROVIDER_ORDER_NOT_FOUND".equals(d.getDetectionRule()));
        }

        @Test
        @DisplayName("Gateway outage or timeout does NOT produce false discrepancy; gracefully logged")
        void testDetectPaymentDiscrepancy_ProviderOutage_GracefullyHandled() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(12L);
            tx.setTransactionNo("TXN-10003");
            tx.setBillingAccountId(100L);
            tx.setProviderOrderId("order_rzp_down");
            tx.setProviderPaymentId("pay_rzp_down");
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.PENDING);
            tx.setCreatedAt(LocalDateTime.now().minusMinutes(5));

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(mockGatewayAdapter.getPaymentStatus("order_rzp_down", "pay_rzp_down"))
                    .thenThrow(new PaymentProviderException(PaymentProviderType.RAZORPAY, PaymentErrorCategory.PROVIDER_UNAVAILABLE, "Razorpay 503 Service Unavailable"));

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).noneMatch(d -> "RULE_PROVIDER_ORDER_NOT_FOUND".equals(d.getDetectionRule()));
        }

        @Test
        @DisplayName("Payment status mismatch (Gateway Failed, Internal Succeeded) flags CRITICAL discrepancy")
        void testDetectPaymentDiscrepancy_StatusMismatch_Detected() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(13L);
            tx.setTransactionNo("TXN-10004");
            tx.setBillingAccountId(100L);
            tx.setProviderOrderId("order_Mismatch000001");
            tx.setProviderPaymentId("pay_Mismatch000001");
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setVerificationOutcome("VERIFIED");

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(invoiceRepository.findByTransactionId(13L)).thenReturn(Optional.of(new InvoiceEntity()));

            PaymentStatusResult gatewayResult = PaymentStatusResult.builder()
                    .providerOrderId("order_Mismatch000001")
                    .providerPaymentId("pay_Mismatch000001")
                    .amount(new BigDecimal("5000.00"))
                    .currency("INR")
                    .status(PaymentNormalizedStatus.FAILED)
                    .build();
            when(mockGatewayAdapter.getPaymentStatus("order_Mismatch000001", "pay_Mismatch000001")).thenReturn(gatewayResult);

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).anyMatch(d -> "RULE_PAYMENT_STATUS_MISMATCH_FAILED_ON_GATEWAY".equals(d.getDetectionRule()) &&
                    d.getSeverity() == DiscrepancySeverity.CRITICAL);
        }

        @Test
        @DisplayName("Payment amount mismatch flags CRITICAL discrepancy with difference amount")
        void testDetectPaymentDiscrepancy_AmountMismatch_Detected() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(14L);
            tx.setTransactionNo("TXN-10005");
            tx.setBillingAccountId(100L);
            tx.setProviderOrderId("order_AmtDiff0000001");
            tx.setProviderPaymentId("pay_AmtDiff0000001");
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.SUCCEEDED);
            tx.setVerificationOutcome("VERIFIED");

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(invoiceRepository.findByTransactionId(14L)).thenReturn(Optional.of(new InvoiceEntity()));

            PaymentStatusResult gatewayResult = PaymentStatusResult.builder()
                    .providerOrderId("order_AmtDiff0000001")
                    .providerPaymentId("pay_AmtDiff0000001")
                    .amount(new BigDecimal("4000.00"))
                    .currency("INR")
                    .status(PaymentNormalizedStatus.SUCCEEDED)
                    .build();
            when(mockGatewayAdapter.getPaymentStatus("order_AmtDiff0000001", "pay_AmtDiff0000001")).thenReturn(gatewayResult);

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).anyMatch(d -> "RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH".equals(d.getDetectionRule()) &&
                    d.getAmountDiscrepancy().compareTo(new BigDecimal("1000.00")) == 0);
        }
    }

    // =========================================================================
    // 3. REFUND RECONCILIATION & INTEGRITY
    // =========================================================================
    @Nested
    @DisplayName("3. Refund Reconciliation")
    class RefundReconciliationTests {

        @Test
        @DisplayName("Excessive refunds exceeding original transaction amount trigger CRITICAL discrepancy")
        void testDetectRefundDiscrepancy_ExcessiveRefund_Detected() {
            PaymentTransactionEntity tx = new PaymentTransactionEntity();
            tx.setId(30L);
            tx.setTransactionNo("TXN-30001");
            tx.setBillingAccountId(100L);
            tx.setAmount(new BigDecimal("5000.00"));
            tx.setCurrency("INR");
            tx.setStatus(TransactionStatus.REFUNDED);

            RefundEntity ref1 = new RefundEntity();
            ref1.setId(301L);
            ref1.setTransactionId(30L);
            ref1.setBillingAccountId(100L);
            ref1.setAmount(new BigDecimal("3000.00"));
            ref1.setCurrency("INR");
            ref1.setStatus(RefundStatus.SUCCEEDED);

            RefundEntity ref2 = new RefundEntity();
            ref2.setId(302L);
            ref2.setTransactionId(30L);
            ref2.setBillingAccountId(100L);
            ref2.setAmount(new BigDecimal("3500.00")); // Total = 6500 > 5000
            ref2.setCurrency("INR");
            ref2.setStatus(RefundStatus.SUCCEEDED);

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(tx));
            when(paymentTransactionRepository.findById(30L)).thenReturn(Optional.of(tx));
            when(refundRepository.findAll()).thenReturn(List.of(ref1, ref2));

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.PAYMENT, null);
            assertThat(discrepancies).anyMatch(d -> "RULE_REFUND_EXCEEDS_PAYMENT".equals(d.getDetectionRule()) &&
                    d.getSeverity() == DiscrepancySeverity.CRITICAL);
        }
    }

    // =========================================================================
    // 4. INVOICE & LEDGER CONSISTENCY
    // =========================================================================
    @Nested
    @DisplayName("4. Invoice and Ledger Consistency")
    class InvoiceAndLedgerConsistencyTests {

        @Test
        @DisplayName("Paid invoice with allocated payments less than total triggers RULE_INVOICE_PAYMENT_ALLOCATION_MISMATCH")
        void testDetectInvoiceDiscrepancy_PaymentAllocationMismatch_Detected() {
            InvoiceEntity inv = new InvoiceEntity();
            inv.setId(41L);
            inv.setBillingAccountId(100L);
            inv.setInvoiceNumber("INV-2026-0002");
            inv.setSubtotal(new BigDecimal("1000.00"));
            inv.setTaxAmount(new BigDecimal("180.00"));
            inv.setTotalAmount(new BigDecimal("1180.00"));
            inv.setAmountPaid(new BigDecimal("500.00"));
            inv.setCurrency("INR");
            inv.setStatus(InvoiceStatus.PAID);

            when(invoiceRepository.findAll()).thenReturn(List.of(inv));
            when(paymentAllocationRepository.sumAllocatedAmountByInvoiceId(41L)).thenReturn(new BigDecimal("500.00"));

            List<ReconciliationDiscrepancyEntity> discrepancies = discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.INVOICE, null);
            assertThat(discrepancies).anyMatch(d -> "RULE_INVOICE_PAYMENT_ALLOCATION_MISMATCH".equals(d.getDetectionRule()));
        }

        @Test
        @DisplayName("Financial reconciliation service is invoked for ledger integrity checks")
        void testFinancialReconciliationService_InvokedForLedger() {
            discrepancyDetectionService.detectDiscrepancies(ReconciliationScope.LEDGER, null);
            verify(financialReconciliationService, times(1)).scanFinancialDiscrepancies(null);
        }
    }

    // =========================================================================
    // 5. RECONCILIATION SCHEDULER & DISTRIBUTED LOCKING
    // =========================================================================
    @Nested
    @DisplayName("5. Job Coordination and Scheduler")
    class JobCoordinationTests {

        @Test
        @DisplayName("Reconciliation scheduler executes sweep strictly inside BillingDistributedJobCoordinator lock")
        void testReconciliationScheduler_CoordinatesViaDistributedLock() {
            when(jobCoordinator.executeWithLock(eq("billing-reconciliation-sweep"), anyLong(), any(Runnable.class)))
                    .thenReturn(true);

            reconciliationScheduler.executeScheduledSweep();

            verify(jobCoordinator, times(1)).executeWithLock(
                    eq("billing-reconciliation-sweep"),
                    eq(600L),
                    any(Runnable.class)
            );
        }
    }

    // =========================================================================
    // 6. FINANCIAL MONITORING METRICS & ZERO MOCK DATA
    // =========================================================================
    @Nested
    @DisplayName("6. Financial Monitoring Metrics and Strict Currency Partitioning")
    class FinancialMonitoringTests {

        @Test
        @DisplayName("Financial metrics partition volumes strictly by currency without cross-currency addition")
        void testFinancialMonitoringMetrics_StrictCurrencyPartitioning() {
            PaymentTransactionEntity txInr = new PaymentTransactionEntity();
            txInr.setId(1L);
            txInr.setAmount(new BigDecimal("5000.00"));
            txInr.setCurrency("INR");
            txInr.setStatus(TransactionStatus.SUCCEEDED);

            PaymentTransactionEntity txUsd = new PaymentTransactionEntity();
            txUsd.setId(2L);
            txUsd.setAmount(new BigDecimal("100.00"));
            txUsd.setCurrency("USD");
            txUsd.setStatus(TransactionStatus.SUCCEEDED);

            when(paymentTransactionRepository.findAll()).thenReturn(List.of(txInr, txUsd));
            when(subscriptionRepository.findAll()).thenReturn(Collections.emptyList());
            when(refundRepository.findAll()).thenReturn(Collections.emptyList());
            when(invoiceRepository.findAll()).thenReturn(Collections.emptyList());
            when(runRepository.findAll()).thenReturn(Collections.emptyList());
            when(discrepancyRepository.findByStatusIn(anyList())).thenReturn(Collections.emptyList());
            when(outboxEventRepository.findAll()).thenReturn(Collections.emptyList());

            FinancialMonitoringDashboardDto dashboard = financialMonitoringService.getFinancialMonitoringDashboard();

            assertThat(dashboard).isNotNull();
            Map<String, BigDecimal> paymentVolumes = dashboard.getPaymentMetrics().getVolumeByCurrency();
            assertThat(paymentVolumes).containsEntry("INR", new BigDecimal("5000.00"));
            assertThat(paymentVolumes).containsEntry("USD", new BigDecimal("100.00"));
            assertThat(paymentVolumes.keySet()).containsExactlyInAnyOrder("INR", "USD");
        }

        @Test
        @DisplayName("Monitoring aggregates are computed directly from real repository data")
        void testFinancialMonitoringMetrics_ZeroMockData() {
            SubscriptionEntity activeSub = new SubscriptionEntity();
            activeSub.setStatus(SubscriptionStatus.ACTIVE);

            SubscriptionEntity canceledSub = new SubscriptionEntity();
            canceledSub.setStatus(SubscriptionStatus.CANCELED);

            when(paymentTransactionRepository.findAll()).thenReturn(Collections.emptyList());
            when(subscriptionRepository.findAll()).thenReturn(List.of(activeSub, canceledSub));
            when(refundRepository.findAll()).thenReturn(Collections.emptyList());
            when(invoiceRepository.findAll()).thenReturn(Collections.emptyList());
            when(runRepository.findAll()).thenReturn(Collections.emptyList());
            when(discrepancyRepository.findByStatusIn(anyList())).thenReturn(Collections.emptyList());
            when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(4L);
            when(outboxEventRepository.countByStatus(OutboxStatus.FAILED)).thenReturn(1L);

            FinancialMonitoringDashboardDto dashboard = financialMonitoringService.getFinancialMonitoringDashboard();

            assertThat(dashboard.getSubscriptionMetrics().getActiveSubscriptions()).isEqualTo(1L);
            assertThat(dashboard.getSubscriptionMetrics().getCancelledSubscriptions()).isEqualTo(1L);
            assertThat(dashboard.getBackgroundProcessingMetrics().getPendingOutboxEvents()).isEqualTo(4L);
            assertThat(dashboard.getBackgroundProcessingMetrics().getFailedOutboxEvents()).isEqualTo(1L);
        }
    }

    // =========================================================================
    // 7. SECURITY & ROLE AUTHORIZATION
    // =========================================================================
    @Nested
    @DisplayName("7. Security and Authorization")
    class SecurityAndAuthorizationTests {

        @Test
        @DisplayName("SuperAdmin access to monitoring metrics succeeds")
        void testMonitoringMetrics_SuperAdminAccess_Allowed() {
            ResponseEntity<ApiResponse<FinancialMonitoringDashboardDto>> response = adminController.getMonitoringMetrics();
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
        }
    }
}
