package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RefundManagementTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private AddonProductRepository addonRepository;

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

    @InjectMocks
    private SuperAdminBillingService billingService;

    private PaymentTransactionEntity sampleTx;

    @BeforeEach
    void setUp() {
        sampleTx = PaymentTransactionEntity.builder()
                .id(200L)
                .transactionNo("TXN-20000000")
                .customerId(5L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .amount(new BigDecimal("10000.00"))
                .currency("INR")
                .provider(PaymentProviderType.RAZORPAY)
                .providerPaymentId("pay_test999")
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Test Full Refund updates transaction status to REFUNDED and cancels subscription immediately")
    void testFullRefundProcess() {
        when(transactionRepository.findById(200L)).thenReturn(Optional.of(sampleTx));
        when(refundRepository.findByTransactionId(200L)).thenReturn(Collections.emptyList());
        when(razorpayHelper.initiateRazorpayRefund(anyString(), any(), anyString(), anyString(), anyString()))
                .thenReturn("rfp_mock123");
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity sub = SubscriptionEntity.builder()
                .id(10L)
                .companyId(5L)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByCompanyId(5L)).thenReturn(List.of(sub));

        RefundEntity refund = billingService.processRefundDetailed(
                200L,
                new BigDecimal("10000.00"),
                "Customer requested full refund",
                "CANCEL_IMMEDIATELY",
                "Approved by admin",
                "superadmin@hyrrapp.com");

        assertNotNull(refund);
        assertEquals(RefundStatus.SUCCEEDED, refund.getStatus());
        assertEquals("rfp_mock123", refund.getProviderRefundId());
        assertEquals(TransactionStatus.REFUNDED, sampleTx.getStatus());
        assertEquals(SubscriptionStatus.CANCELED, sub.getStatus());

        verify(refundRepository).save(any(RefundEntity.class));
        verify(transactionRepository).save(sampleTx);
        verify(subscriptionRepository).save(sub);
        verify(auditLogRepository).save(any(BillingAuditLogEntity.class));
    }

    @Test
    @DisplayName("Test Partial Refund updates transaction status to PARTIALLY_REFUNDED and keeps subscription active when policy is KEEP_ACTIVE")
    void testPartialRefundProcess() {
        when(transactionRepository.findById(200L)).thenReturn(Optional.of(sampleTx));
        when(refundRepository.findByTransactionId(200L)).thenReturn(Collections.emptyList());
        when(razorpayHelper.initiateRazorpayRefund(anyString(), any(), anyString(), anyString(), anyString()))
                .thenReturn("rfp_mock456");
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        RefundEntity refund = billingService.processRefundDetailed(
                200L,
                new BigDecimal("3000.00"),
                "Partial goodwill refund",
                "KEEP_ACTIVE",
                "Partial refund notes",
                "superadmin@hyrrapp.com");

        assertNotNull(refund);
        assertEquals(new BigDecimal("3000.00"), refund.getAmount());
        assertEquals(TransactionStatus.PARTIALLY_REFUNDED, sampleTx.getStatus());
        verify(transactionRepository).save(sampleTx);
    }

    @Test
    @DisplayName("Test Over-Refund Amount throws IllegalArgumentException")
    void testOverRefundValidation() {
        when(transactionRepository.findById(200L)).thenReturn(Optional.of(sampleTx));

        RefundEntity existingRefund = RefundEntity.builder()
                .amount(new BigDecimal("8000.00"))
                .status(RefundStatus.SUCCEEDED)
                .build();
        when(refundRepository.findByTransactionId(200L)).thenReturn(List.of(existingRefund));

        // Remaining refundable is 2000. Attempting to refund 3000 should fail!
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                billingService.processRefundDetailed(
                        200L,
                        new BigDecimal("3000.00"),
                        "Excess refund",
                        "CANCEL_IMMEDIATELY",
                        null,
                        "superadmin@hyrrapp.com")
        );

        assertTrue(exception.getMessage().contains("exceeds remaining refundable balance"));
    }

    @Test
    @DisplayName("Test Concurrent or In-Progress Refund throws IllegalStateException")
    void testInProgressRefundProtection() {
        when(transactionRepository.findById(200L)).thenReturn(Optional.of(sampleTx));

        RefundEntity pendingRefund = RefundEntity.builder()
                .amount(new BigDecimal("5000.00"))
                .status(RefundStatus.PROCESSING)
                .build();
        when(refundRepository.findByTransactionId(200L)).thenReturn(List.of(pendingRefund));

        IllegalStateException exception = assertThrows(IllegalStateException.class, () ->
                billingService.processRefundDetailed(
                        200L,
                        new BigDecimal("1000.00"),
                        "Duplicate attempt",
                        "CANCEL_IMMEDIATELY",
                        null,
                        "superadmin@hyrrapp.com")
        );

        assertTrue(exception.getMessage().contains("currently in progress"));
    }

    @Test
    @DisplayName("Test getRefundStats aggregates stats correctly")
    void testGetRefundStats() {
        when(refundRepository.count()).thenReturn(4L);
        when(refundRepository.countByStatus(RefundStatus.REQUESTED)).thenReturn(1L);
        when(refundRepository.countByStatus(RefundStatus.PENDING_APPROVAL)).thenReturn(0L);
        when(refundRepository.countByStatus(RefundStatus.PROCESSING)).thenReturn(1L);
        when(refundRepository.countByStatus(RefundStatus.SUCCEEDED)).thenReturn(2L);
        when(refundRepository.countByStatus(RefundStatus.FAILED)).thenReturn(0L);
        when(refundRepository.countByStatus(RefundStatus.CANCELLED)).thenReturn(0L);
        when(refundRepository.calculateTotalRefundedAmount()).thenReturn(new BigDecimal("13000.00"));

        Map<String, Object> stats = billingService.getRefundStats();

        assertNotNull(stats);
        assertEquals(4L, stats.get("totalRequests"));
        assertEquals(2L, stats.get("pendingCount"));
        assertEquals(2L, stats.get("succeededCount"));
        assertEquals(new BigDecimal("13000.00"), stats.get("totalRefundedAmount"));
    }
}
