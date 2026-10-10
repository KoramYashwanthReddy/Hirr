package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.dto.BillingAnalyticsSummaryDTO;
import com.hyrrapp.modules.billing.dto.PlanPerformanceDTO;
import com.hyrrapp.modules.billing.dto.RevenueTimeSeriesPointDTO;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.BillingAnalyticsService;
import com.hyrrapp.modules.billing.service.impl.BillingAnalyticsServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingAnalyticsTest {

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private RefundRepository refundRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private BillingAnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new BillingAnalyticsServiceImpl(
                transactionRepository,
                refundRepository,
                subscriptionRepository,
                subscriptionPlanRepository,
                invoiceRepository,
                companyRepository,
                userRepository,
                jobPostingRepository,
                auditLogService
        );
    }

    @Test
    @DisplayName("Should accurately calculate financial overview metrics and net cash collected")
    void testAnalyticsSummaryCalculation() {
        when(transactionRepository.calculateGrossRevenueBetween(any(), any())).thenReturn(new BigDecimal("100000.00"));
        when(refundRepository.calculateRefundedAmountBetween(any(), any())).thenReturn(new BigDecimal("10000.00"));
        when(invoiceRepository.calculateOutstandingAmountBetween(any(), any())).thenReturn(new BigDecimal("5000.00"));

        when(subscriptionRepository.count()).thenReturn(20L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE)).thenReturn(15L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.TRIALING)).thenReturn(2L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(1L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCEL_SCHEDULED)).thenReturn(1L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED)).thenReturn(1L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED)).thenReturn(0L);
        when(subscriptionRepository.countNewSubscriptionsBetween(any(), any())).thenReturn(5L);

        SubscriptionPlanEntity monthlyPlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .name("Monthly Pro")
                .price(new BigDecimal("5000.00"))
                .billingInterval(BillingInterval.MONTHLY)
                .audience(PlanAudience.COMPANY)
                .build();

        SubscriptionEntity activeSub = SubscriptionEntity.builder()
                .id(10L)
                .planId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPrice(new BigDecimal("5000.00"))
                .billingInterval(BillingInterval.MONTHLY)
                .build();

        when(subscriptionRepository.findByStatus(SubscriptionStatus.ACTIVE)).thenReturn(List.of(activeSub));
        when(subscriptionRepository.findByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(List.of());
        when(subscriptionPlanRepository.findAll()).thenReturn(List.of(monthlyPlan));

        BillingAnalyticsSummaryDTO summary = analyticsService.getAnalyticsSummary("last30days", "", "", true);

        assertNotNull(summary);
        assertEquals("last30days", summary.getPeriod());
        assertEquals(new BigDecimal("100000.00"), summary.getGrossCashCollected());
        assertEquals(new BigDecimal("10000.00"), summary.getRefundedAmount());
        assertEquals(new BigDecimal("90000.00"), summary.getNetCashCollected()); // 100000 - 10000
        assertEquals(new BigDecimal("5000.00"), summary.getMrr());
        assertEquals(new BigDecimal("60000.00"), summary.getArr()); // 5000 * 12
    }

    @Test
    @DisplayName("Should normalize annual subscription plans correctly into MRR (annual price / 12)")
    void testMrrAndArrNormalizingYearlyPlans() {
        SubscriptionPlanEntity yearlyPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Enterprise Yearly")
                .price(new BigDecimal("120000.00"))
                .billingInterval(BillingInterval.ANNUAL)
                .audience(PlanAudience.COMPANY)
                .build();

        SubscriptionEntity yearlySub = SubscriptionEntity.builder()
                .id(20L)
                .planId(2L)
                .status(SubscriptionStatus.ACTIVE)
                .currentPrice(new BigDecimal("120000.00"))
                .billingInterval(BillingInterval.ANNUAL)
                .build();

        when(transactionRepository.calculateGrossRevenueBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(refundRepository.calculateRefundedAmountBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(invoiceRepository.calculateOutstandingAmountBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(subscriptionRepository.findByStatus(SubscriptionStatus.ACTIVE)).thenReturn(List.of(yearlySub));
        when(subscriptionRepository.findByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(List.of());
        when(subscriptionPlanRepository.findAll()).thenReturn(List.of(yearlyPlan));

        BillingAnalyticsSummaryDTO summary = analyticsService.getAnalyticsSummary("thisMonth", "", "", false);

        assertEquals(new BigDecimal("10000.00"), summary.getMrr()); // 120,000 / 12 = 10,000
        assertEquals(new BigDecimal("120000.00"), summary.getArr());
    }

    @Test
    @DisplayName("Should generate daily revenue time series points accurately")
    void testGetTimeSeries() {
        when(transactionRepository.calculateGrossRevenueBetween(any(), any())).thenReturn(new BigDecimal("1500.00"));
        when(refundRepository.calculateRefundedAmountBetween(any(), any())).thenReturn(BigDecimal.ZERO);

        List<RevenueTimeSeriesPointDTO> series = analyticsService.getTimeSeries("last7days", "", "");

        assertNotNull(series);
        assertFalse(series.isEmpty());
        assertEquals(7, series.size());
        assertEquals(new BigDecimal("1500.00"), series.get(0).getGrossRevenue());
    }

    @Test
    @DisplayName("Should export CSV report and trigger administrative audit log")
    void testExportAnalyticsCsv() {
        when(transactionRepository.calculateGrossRevenueBetween(any(), any())).thenReturn(new BigDecimal("50000.00"));
        when(refundRepository.calculateRefundedAmountBetween(any(), any())).thenReturn(BigDecimal.ZERO);
        when(invoiceRepository.calculateOutstandingAmountBetween(any(), any())).thenReturn(BigDecimal.ZERO);

        byte[] csvBytes = analyticsService.exportAnalyticsCsv("last30days", "", "", "admin@hyrrapp.com");

        assertNotNull(csvBytes);
        String csvContent = new String(csvBytes);
        assertTrue(csvContent.contains("HIRRAPP BILLING & FINANCIAL ANALYTICS REPORT"));
        assertTrue(csvContent.contains("Gross Cash Collected"));

        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(0L), eq("SYSTEM"), eq("EXPORT_BILLING_ANALYTICS"), anyString());
    }
}
