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
public class InvoiceManagementTest {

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

    private InvoiceEntity sampleInvoiceIssued;
    private InvoiceEntity sampleInvoicePaid;

    @BeforeEach
    void setUp() {
        sampleInvoiceIssued = InvoiceEntity.builder()
                .id(101L)
                .invoiceNumber("INV-2026-1001")
                .companyId(5L)
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .subtotal(new BigDecimal("10000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("1800.00"))
                .totalAmount(new BigDecimal("11800.00"))
                .currency("INR")
                .status(InvoiceStatus.ISSUED)
                .paymentStatus("PENDING")
                .invoiceDate(LocalDateTime.now())
                .dueDate(LocalDateTime.now().plusDays(15))
                .build();

        sampleInvoicePaid = InvoiceEntity.builder()
                .id(102L)
                .invoiceNumber("INV-2026-1002")
                .companyId(5L)
                .customerName("Acme Corp")
                .customerEmail("billing@acme.com")
                .subtotal(new BigDecimal("5000.00"))
                .taxRate(new BigDecimal("18.00"))
                .taxAmount(new BigDecimal("900.00"))
                .totalAmount(new BigDecimal("5900.00"))
                .currency("INR")
                .status(InvoiceStatus.PAID)
                .paymentStatus("PAID")
                .invoiceDate(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Test getInvoiceStats calculates counts and totals correctly")
    void testGetInvoiceStats() {
        when(invoiceRepository.count()).thenReturn(10L);
        when(invoiceRepository.countByPaymentStatus("PAID")).thenReturn(6L);
        when(invoiceRepository.countByPaymentStatus("PENDING")).thenReturn(3L);
        when(invoiceRepository.countByPaymentStatus("UNPAID")).thenReturn(0L);
        when(invoiceRepository.countByPaymentStatus("OVERDUE")).thenReturn(1L);
        when(invoiceRepository.countByStatus(InvoiceStatus.OVERDUE)).thenReturn(0L);
        when(invoiceRepository.countByStatus(InvoiceStatus.VOID)).thenReturn(0L);
        when(invoiceRepository.calculateTotalInvoicedAmount()).thenReturn(new BigDecimal("150000.00"));
        when(invoiceRepository.calculateOutstandingAmount()).thenReturn(new BigDecimal("25000.00"));

        Map<String, Object> stats = billingService.getInvoiceStats();

        assertNotNull(stats);
        assertEquals(10L, stats.get("totalInvoices"));
        assertEquals(6L, stats.get("paidInvoices"));
        assertEquals(3L, stats.get("pendingInvoices"));
        assertEquals(1L, stats.get("overdueInvoices"));
        assertEquals("₹150,000", stats.get("formattedTotalInvoiced"));
        assertEquals("₹25,000", stats.get("formattedOutstanding"));
    }

    @Test
    @DisplayName("Test getFilteredInvoices invokes repository filterInvoices")
    void testGetFilteredInvoices() {
        when(invoiceRepository.filterInvoices(InvoiceStatus.ISSUED, null, "%acme%"))
                .thenReturn(List.of(sampleInvoiceIssued));

        List<InvoiceEntity> results = billingService.getFilteredInvoices("ISSUED", null, "Acme");

        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("INV-2026-1001", results.get(0).getInvoiceNumber());
    }

    @Test
    @DisplayName("Test getInvoiceDetailByNumber aggregates invoice details")
    void testGetInvoiceDetailByNumber() {
        when(invoiceRepository.findByInvoiceNumber("INV-2026-1001"))
                .thenReturn(Optional.of(sampleInvoiceIssued));

        Map<String, Object> detail = billingService.getInvoiceDetailByNumber("INV-2026-1001");

        assertNotNull(detail);
        assertTrue(detail.containsKey("invoice"));
        InvoiceEntity inv = (InvoiceEntity) detail.get("invoice");
        assertEquals("INV-2026-1001", inv.getInvoiceNumber());
    }

    @Test
    @DisplayName("Test voidInvoice succeeds for ISSUED invoice")
    void testVoidInvoiceSuccess() {
        when(invoiceRepository.findById(101L)).thenReturn(Optional.of(sampleInvoiceIssued));
        when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(i -> i.getArgument(0));

        InvoiceEntity voided = billingService.voidInvoice(101L, "Cancelled order", "admin@hyrrapp.com");

        assertNotNull(voided);
        assertEquals(InvoiceStatus.VOID, voided.getStatus());
        assertEquals("VOIDED", voided.getPaymentStatus());
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }

    @Test
    @DisplayName("Test voidInvoice fails for PAID invoice without refund")
    void testVoidPaidInvoiceFails() {
        when(invoiceRepository.findById(102L)).thenReturn(Optional.of(sampleInvoicePaid));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> {
            billingService.voidInvoice(102L, "Direct void request", "admin@hyrrapp.com");
        });

        assertTrue(ex.getMessage().contains("Paid invoices cannot be voided directly"));
    }

    @Test
    @DisplayName("Test resendInvoice logs audit entry")
    void testResendInvoice() {
        when(invoiceRepository.findById(101L)).thenReturn(Optional.of(sampleInvoiceIssued));

        Map<String, Object> result = billingService.resendInvoice(101L, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(true, result.get("success"));
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }
}
