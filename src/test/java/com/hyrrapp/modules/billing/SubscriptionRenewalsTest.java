package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.service.RazorpayHelperService;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import com.hyrrapp.modules.billing.renewal.RenewalStatus;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalEntity;
import com.hyrrapp.modules.billing.renewal.SubscriptionRenewalService;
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
public class SubscriptionRenewalsTest {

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

    @Mock
    private SubscriptionRenewalService subscriptionRenewalService;

    @InjectMocks
    private SuperAdminBillingService billingService;

    private SubscriptionEntity activeSub;
    private SubscriptionEntity cancelScheduledSub;
    private SubscriptionPlanEntity newPlan;

    @BeforeEach
    void setUp() {
        billingService.setSubscriptionRenewalService(subscriptionRenewalService);
        activeSub = SubscriptionEntity.builder()
                .id(50L)
                .companyId(10L)
                .planId(2L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("2499.00"))
                .currency("INR")
                .startDate(LocalDateTime.now().minusMonths(1))
                .nextBillingDate(LocalDateTime.now().minusDays(1))
                .autoRenew(true)
                .build();

        cancelScheduledSub = SubscriptionEntity.builder()
                .id(51L)
                .companyId(11L)
                .planId(2L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.CANCEL_SCHEDULED)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("2499.00"))
                .currency("INR")
                .startDate(LocalDateTime.now().minusMonths(1))
                .nextBillingDate(LocalDateTime.now().minusDays(1))
                .autoRenew(false)
                .build();

        newPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .name("Business Plan")
                .code("business")
                .price(new BigDecimal("6999.00"))
                .currency("INR")
                .status(PlanStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Test getRenewalDashboardStats returns accurate renewal metrics")
    void testGetRenewalDashboardStats() {
        when(subscriptionRepository.countByNextBillingDateBetween(any(), any())).thenReturn(5L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.ACTIVE)).thenReturn(20L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.IN_GRACE_PERIOD)).thenReturn(2L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCEL_SCHEDULED)).thenReturn(1L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.CANCELED)).thenReturn(3L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.EXPIRED)).thenReturn(0L);
        when(subscriptionRepository.countByStatus(SubscriptionStatus.PAST_DUE)).thenReturn(1L);

        Map<String, Object> stats = billingService.getRenewalDashboardStats();

        assertNotNull(stats);
        assertEquals(5L, stats.get("upcomingRenewals"));
        assertEquals(20L, stats.get("activeCount"));
        assertEquals(2L, stats.get("inGraceCount"));
        assertEquals(1L, stats.get("cancelScheduledCount"));
    }

    @Test
    @DisplayName("Test processScheduledRenewals processes due subscriptions correctly")
    void testProcessScheduledRenewals() {
        when(subscriptionRenewalService.processAllDueRenewals("SUPER_ADMIN_SCHEDULER"))
                .thenReturn(com.hyrrapp.modules.billing.renewal.RenewalExecutionSummaryDto.builder()
                        .totalScanned(2)
                        .renewedCount(1)
                        .expiredOrCancelledCount(1)
                        .executedAt(LocalDateTime.now())
                        .build());

        Map<String, Object> summary = billingService.processScheduledRenewals();

        assertNotNull(summary);
        assertEquals(2, summary.get("totalProcessed"));
        assertEquals(1, summary.get("renewedCount"));
        assertEquals(1, summary.get("canceledCount"));
    }

    @Test
    @DisplayName("Test processSingleRenewal delegates to the verified renewal flow without fabricating payment")
    void testProcessSingleRenewal() {
        when(subscriptionRepository.findById(50L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRenewalService.processSingleRenewal(activeSub, "admin@hyrrapp.com"))
                .thenReturn(SubscriptionRenewalEntity.builder().status(RenewalStatus.COMPLETED).build());

        SubscriptionEntity renewed = billingService.processSingleRenewal(50L, "admin@hyrrapp.com");

        assertNotNull(renewed);
        assertEquals(SubscriptionStatus.ACTIVE, renewed.getStatus());
        verify(subscriptionRenewalService).processSingleRenewal(activeSub, "admin@hyrrapp.com");
        verify(transactionRepository, never()).save(any(PaymentTransactionEntity.class));
        verify(invoiceRepository, never()).save(any(InvoiceEntity.class));
    }

    @Test
    @DisplayName("Test processFailedPaymentRenewal transitions subscription to IN_GRACE_PERIOD")
    void testProcessFailedPaymentRenewal() {
        when(subscriptionRepository.findById(50L)).thenReturn(Optional.of(activeSub));
        when(settingRepository.findBySettingKey("default_grace_period")).thenReturn(Optional.empty());
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity updated = billingService.processFailedPaymentRenewal(50L, "Insufficient funds");

        assertNotNull(updated);
        assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, updated.getStatus());
        assertEquals(1, updated.getRetryCount());
        assertNotNull(updated.getGracePeriodEndDate());
    }

    @Test
    @DisplayName("Test changeSubscriptionPlan updates plan and price")
    void testChangeSubscriptionPlan() {
        when(subscriptionRepository.findById(50L)).thenReturn(Optional.of(activeSub));
        when(planRepository.findById(3L)).thenReturn(Optional.of(newPlan));
        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(i -> i.getArgument(0));

        SubscriptionEntity updated = billingService.changeSubscriptionPlan(50L, 3L, true, "admin@hyrrapp.com");

        assertNotNull(updated);
        assertEquals(3L, updated.getPlanId());
        assertEquals(new BigDecimal("6999.00"), updated.getCurrentPrice());
        verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
    }
}
