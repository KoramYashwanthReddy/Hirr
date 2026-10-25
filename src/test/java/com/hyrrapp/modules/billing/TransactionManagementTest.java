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
public class TransactionManagementTest {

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
                .id(100L)
                .transactionNo("TXN-1728550000")
                .customerId(10L)
                .customerType(PlanAudience.COMPANY)
                .transactionType(TransactionType.SUBSCRIPTION_PAYMENT)
                .planId(1L)
                .amount(new BigDecimal("6999.00"))
                .currency("INR")
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_test123")
                .providerPaymentId("pay_test456")
                .status(TransactionStatus.SUCCEEDED)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Test getTransactionStats calculates gross revenue, refunds, and net revenue accurately")
    void testGetTransactionStats() {
        when(transactionRepository.count()).thenReturn(5L);
        when(transactionRepository.countByStatus(TransactionStatus.SUCCEEDED)).thenReturn(3L);
        when(transactionRepository.countByStatus(TransactionStatus.PENDING)).thenReturn(1L);
        when(transactionRepository.countByStatus(TransactionStatus.FAILED)).thenReturn(1L);
        when(transactionRepository.countByStatus(TransactionStatus.REFUNDED)).thenReturn(1L);
        when(transactionRepository.countByStatus(TransactionStatus.PARTIALLY_REFUNDED)).thenReturn(0L);
        when(transactionRepository.calculateTotalGrossRevenue()).thenReturn(new BigDecimal("15000.00"));

        RefundEntity refund = RefundEntity.builder()
                .id(1L)
                .amount(new BigDecimal("2000.00"))
                .status(RefundStatus.SUCCEEDED)
                .build();
        when(refundRepository.findAll()).thenReturn(List.of(refund));

        Map<String, Object> stats = billingService.getTransactionStats();

        assertNotNull(stats);
        assertEquals(5L, stats.get("totalTransactions"));
        assertEquals(3L, stats.get("succeededCount"));
        assertEquals(new BigDecimal("15000.00"), stats.get("grossRevenue"));
        assertEquals(new BigDecimal("2000.00"), stats.get("totalRefundedAmount"));
        assertEquals(new BigDecimal("13000.00"), stats.get("netRevenue"));
    }

    @Test
    @DisplayName("Test getFilteredTransactions delegates parameters correctly to repository")
    void testGetFilteredTransactions() {
        when(transactionRepository.filterTransactions(eq(TransactionStatus.SUCCEEDED), eq(PlanAudience.COMPANY), eq(PaymentProviderType.RAZORPAY), eq("%txn-1728%")))
                .thenReturn(List.of(sampleTx));

        List<PaymentTransactionEntity> results = billingService.getFilteredTransactions("SUCCEEDED", "COMPANY", "RAZORPAY", "TXN-1728");

        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("TXN-1728550000", results.get(0).getTransactionNo());
        verify(transactionRepository).filterTransactions(eq(TransactionStatus.SUCCEEDED), eq(PlanAudience.COMPANY), eq(PaymentProviderType.RAZORPAY), eq("%txn-1728%"));
    }

    @Test
    @DisplayName("Test getTransactionDetail provides complete breakdown with 18% GST calculation")
    void testGetTransactionDetail() {
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(sampleTx));
        when(refundRepository.findByTransactionId(100L)).thenReturn(Collections.emptyList());

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder().id(1L).name("Business Plan").build();
        when(planRepository.findById(1L)).thenReturn(Optional.of(plan));

        Map<String, Object> detail = billingService.getTransactionDetail(100L);

        assertNotNull(detail);
        assertTrue(detail.containsKey("transaction"));
        assertTrue(detail.containsKey("taxBreakdown"));
        assertTrue(detail.containsKey("plan"));

        @SuppressWarnings("unchecked")
        Map<String, Object> tax = (Map<String, Object>) detail.get("taxBreakdown");
        assertEquals(new BigDecimal("6999.00"), tax.get("totalAmount"));
        assertEquals("GST (18%)", tax.get("taxLabel"));
    }

    @Test
    @DisplayName("Test processRefund updates transaction status and saves RefundEntity")
    void testProcessRefund() {
        when(transactionRepository.findById(100L)).thenReturn(Optional.of(sampleTx));
        when(refundRepository.save(any(RefundEntity.class))).thenAnswer(i -> i.getArgument(0));

        RefundEntity refund = billingService.processRefund(100L, new BigDecimal("6999.00"), "Customer requested refund", "admin@hyrrapp.com");

        assertNotNull(refund);
        assertEquals(new BigDecimal("6999.00"), refund.getAmount());
        assertEquals("Customer requested refund", refund.getReason());
        assertEquals(TransactionStatus.REFUNDED, sampleTx.getStatus());
        verify(transactionRepository).save(sampleTx);
        verify(refundRepository).save(any(RefundEntity.class));
        verify(auditLogRepository).save(any(BillingAuditLogEntity.class));
    }
}
