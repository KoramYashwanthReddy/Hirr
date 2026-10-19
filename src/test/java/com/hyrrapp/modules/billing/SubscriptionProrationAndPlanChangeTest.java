package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.PendingPlanChangeConflictException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangePaymentRequiredException;
import com.hyrrapp.modules.billing.domain.exception.PlanChangeValidationException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.domain.model.ProrationCalculationResult;
import com.hyrrapp.modules.billing.domain.service.ProrationCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.impl.SubscriptionPlanChangeServiceImpl;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 09: Plan Upgrade, Downgrade & Proration Engine Tests")
public class SubscriptionProrationAndPlanChangeTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanChangeOperationRepository planChangeOperationRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private PricingEngineService pricingEngineService;

    @Spy
    private ProrationCalculator prorationCalculator = new ProrationCalculator();

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private BillingOwnershipGuard ownershipGuard;
    private SubscriptionPlanChangeServiceImpl planChangeService;

    private User testUser;
    private Authentication userAuth;

    @BeforeEach
    void setUp() {
        ownershipGuard = new BillingOwnershipGuard(
                userRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                invoiceRepository,
                auditLogRepository
        );

        planChangeService = new SubscriptionPlanChangeServiceImpl(
                subscriptionRepository,
                planRepository,
                planChangeOperationRepository,
                paymentTransactionRepository,
                invoiceRepository,
                auditLogRepository,
                pricingEngineService,
                prorationCalculator,
                ownershipGuard
        );

        testUser = new User();
        testUser.setId(100L);
        testUser.setEmail("subscriber@example.com");

        userAuth = new UsernamePasswordAuthenticationToken(
                testUser.getEmail(),
                "password",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        SecurityContextHolder.getContext().setAuthentication(userAuth);
        lenient().when(userRepository.findByEmail(testUser.getEmail())).thenReturn(Optional.of(testUser));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private SubscriptionPlanEntity buildPlan(Long id, String name, String code, PlanAudience audience,
                                              BigDecimal price, String currency, Integer displayOrder) {
        return SubscriptionPlanEntity.builder()
                .id(id)
                .name(name)
                .code(code)
                .audience(audience)
                .billingInterval(BillingInterval.MONTHLY)
                .price(price)
                .currency(currency)
                .status(PlanStatus.ACTIVE)
                .displayOrder(displayOrder)
                .activeVersionId(1L)
                .build();
    }

    private SubscriptionEntity buildSubscription(Long id, Long userId, Long planId, BigDecimal currentPrice,
                                                  LocalDateTime periodStart, LocalDateTime periodEnd) {
        return SubscriptionEntity.builder()
                .id(id)
                .userId(userId)
                .planId(planId)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(currentPrice)
                .currency("INR")
                .currentPeriodStart(periodStart)
                .currentPeriodEnd(periodEnd)
                .startDate(periodStart)
                .renewalDate(periodEnd)
                .build();
    }

    @Nested
    @DisplayName("1. Financial Calculation & Proration Arithmetic Tests")
    class ProrationCalculationTests {

        @Test
        @DisplayName("Upgrade mid-period calculates positive net amount due and required payment")
        void testUpgradeMidPeriodProration() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0, 0); // 31 days = 2,678,400 seconds
            LocalDateTime eval = LocalDateTime.of(2026, 10, 16, 12, 0, 0); // exactly halfway (15.5 days left)

            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Professional", "PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("2000.00"), "INR", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"), start, end);

            ProrationCalculationResult result = prorationCalculator.calculate(
                    subscription, currentPlan, targetPlan, targetPlan.getPrice(), eval, PlanChangeTiming.IMMEDIATE
            );

            assertEquals(PlanChangeType.UPGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.IMMEDIATE, result.getTiming());
            assertEquals(new BigDecimal("0.50000000"), result.getRemainingFraction());
            assertEquals(new BigDecimal("500.00"), result.getProratedUnusedAmount());
            assertEquals(new BigDecimal("1000.00"), result.getProratedChargeAmount());
            assertEquals(new BigDecimal("500.00"), result.getNetAmountDue());
            assertEquals(new BigDecimal("0.00"), result.getCreditAmount());
            assertTrue(result.isPaymentRequired());
        }

        @Test
        @DisplayName("Immediate downgrade calculates account credit without cash refund")
        void testImmediateDowngradeProducesCredit() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0, 0);
            LocalDateTime eval = LocalDateTime.of(2026, 10, 16, 12, 0, 0); // exactly halfway

            SubscriptionPlanEntity currentPlan = buildPlan(2L, "Professional", "PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("2000.00"), "INR", 2);
            SubscriptionPlanEntity targetPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), start, end);

            ProrationCalculationResult result = prorationCalculator.calculate(
                    subscription, currentPlan, targetPlan, targetPlan.getPrice(), eval, PlanChangeTiming.IMMEDIATE
            );

            assertEquals(PlanChangeType.DOWNGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.IMMEDIATE, result.getTiming());
            assertEquals(new BigDecimal("1000.00"), result.getProratedUnusedAmount());
            assertEquals(new BigDecimal("500.00"), result.getProratedChargeAmount());
            assertEquals(new BigDecimal("0.00"), result.getNetAmountDue());
            assertEquals(new BigDecimal("500.00"), result.getCreditAmount());
            assertFalse(result.isPaymentRequired());
        }

        @Test
        @DisplayName("Downgrade defaults to SCHEDULED_AT_RENEWAL with zero immediate charge")
        void testDowngradeDefaultsToScheduledAtRenewal() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0, 0);
            LocalDateTime eval = LocalDateTime.of(2026, 10, 15, 0, 0, 0);

            SubscriptionPlanEntity currentPlan = buildPlan(2L, "Professional", "PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("2000.00"), "INR", 2);
            SubscriptionPlanEntity targetPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), start, end);

            // timing is null, should default to SCHEDULED_AT_RENEWAL
            ProrationCalculationResult result = prorationCalculator.calculate(
                    subscription, currentPlan, targetPlan, targetPlan.getPrice(), eval, null
            );

            assertEquals(PlanChangeType.DOWNGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.SCHEDULED_AT_RENEWAL, result.getTiming());
            assertEquals(end, result.getEffectiveDate());
            assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), result.getNetAmountDue());
            assertEquals(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), result.getCreditAmount());
            assertFalse(result.isPaymentRequired());
        }

        @Test
        @DisplayName("Boundary: Change exactly at period start yields 100% remaining duration")
        void testBoundaryAtPeriodStart() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0, 0);

            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Professional", "PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("2000.00"), "INR", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"), start, end);

            ProrationCalculationResult result = prorationCalculator.calculate(
                    subscription, currentPlan, targetPlan, targetPlan.getPrice(), start, PlanChangeTiming.IMMEDIATE
            );

            assertEquals(new BigDecimal("1.00000000"), result.getRemainingFraction());
            assertEquals(new BigDecimal("1000.00"), result.getProratedUnusedAmount());
            assertEquals(new BigDecimal("2000.00"), result.getProratedChargeAmount());
            assertEquals(new BigDecimal("1000.00"), result.getNetAmountDue());
            assertEquals(new BigDecimal("0.00"), result.getCreditAmount());
        }

        @Test
        @DisplayName("Boundary: Change exactly at period end yields 0% remaining duration and zero due")
        void testBoundaryAtPeriodEnd() {
            LocalDateTime start = LocalDateTime.of(2026, 10, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 11, 1, 0, 0, 0);

            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Professional", "PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("2000.00"), "INR", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"), start, end);

            ProrationCalculationResult result = prorationCalculator.calculate(
                    subscription, currentPlan, targetPlan, targetPlan.getPrice(), end, PlanChangeTiming.IMMEDIATE
            );

            assertEquals(new BigDecimal("0.00000000"), result.getRemainingFraction());
            assertEquals(new BigDecimal("0.00"), result.getProratedUnusedAmount());
            assertEquals(new BigDecimal("0.00"), result.getProratedChargeAmount());
            assertEquals(new BigDecimal("0.00"), result.getNetAmountDue());
            assertFalse(result.isPaymentRequired());
        }

        @Test
        @DisplayName("Calendar duration respects February 28 days vs leap year February 29 days")
        void testCalendarDurationBoundaries() {
            // Non leap year: Feb 1 2025 to Mar 1 2025 (28 days)
            LocalDateTime febStart2025 = LocalDateTime.of(2025, 2, 1, 0, 0, 0);
            LocalDateTime febEnd2025 = LocalDateTime.of(2025, 3, 1, 0, 0, 0);
            SubscriptionPlanEntity plan1 = buildPlan(1L, "Plan", "P1", PlanAudience.INDIVIDUAL_USER, new BigDecimal("100.00"), "INR", 1);
            SubscriptionPlanEntity plan2 = buildPlan(2L, "Plan", "P2", PlanAudience.INDIVIDUAL_USER, new BigDecimal("200.00"), "INR", 2);
            SubscriptionEntity sub2025 = buildSubscription(10L, 100L, 1L, new BigDecimal("100.00"), febStart2025, febEnd2025);

            ProrationCalculationResult res2025 = prorationCalculator.calculate(
                    sub2025, plan1, plan2, plan2.getPrice(), febStart2025, PlanChangeTiming.IMMEDIATE
            );
            assertEquals(28L * 24 * 3600, res2025.getTotalPeriodSeconds());

            // Leap year: Feb 1 2024 to Mar 1 2024 (29 days)
            LocalDateTime febStart2024 = LocalDateTime.of(2024, 2, 1, 0, 0, 0);
            LocalDateTime febEnd2024 = LocalDateTime.of(2024, 3, 1, 0, 0, 0);
            SubscriptionEntity sub2024 = buildSubscription(11L, 100L, 1L, new BigDecimal("100.00"), febStart2024, febEnd2024);

            ProrationCalculationResult res2024 = prorationCalculator.calculate(
                    sub2024, plan1, plan2, plan2.getPrice(), febStart2024, PlanChangeTiming.IMMEDIATE
            );
            assertEquals(29L * 24 * 3600, res2024.getTotalPeriodSeconds());
        }

        @Test
        @DisplayName("Deterministic rounding to 2 decimal places with HALF_UP")
        void testRoundingHalfUpPrecision() {
            LocalDateTime start = LocalDateTime.of(2026, 1, 1, 0, 0, 0);
            LocalDateTime end = LocalDateTime.of(2026, 2, 1, 0, 0, 0); // 31 days
            LocalDateTime eval = LocalDateTime.of(2026, 1, 11, 0, 0, 0); // 10 days elapsed, 21 days remaining

            SubscriptionPlanEntity currentPlan = buildPlan(1L, "P1", "P1", PlanAudience.INDIVIDUAL_USER, new BigDecimal("199.99"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "P2", "P2", PlanAudience.INDIVIDUAL_USER, new BigDecimal("499.99"), "INR", 2);
            SubscriptionEntity sub = buildSubscription(10L, 100L, 1L, new BigDecimal("199.99"), start, end);

            ProrationCalculationResult res = prorationCalculator.calculate(
                    sub, currentPlan, targetPlan, targetPlan.getPrice(), eval, PlanChangeTiming.IMMEDIATE
            );

            // Verify scale 2 and no float inaccuracies
            assertEquals(2, res.getProratedUnusedAmount().scale());
            assertEquals(2, res.getProratedChargeAmount().scale());
            assertEquals(2, res.getNetAmountDue().scale());
            assertEquals(2, res.getCreditAmount().scale());
            assertEquals(res.getProratedChargeAmount().subtract(res.getProratedUnusedAmount()), res.getNetAmountDue());
        }
    }

    @Nested
    @DisplayName("2. Domain Validation & Invariant Enforcement Tests")
    class ValidationTests {

        @Test
        @DisplayName("Cross-audience plan change is rejected (INDIVIDUAL_USER -> COMPANY)")
        void testCrossAudiencePlanChangeRejected() {
            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Individual Pro", "IND_PRO", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Enterprise Team", "CORP_TEAM", PlanAudience.COMPANY,
                    new BigDecimal("5000.00"), "INR", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusMonths(1));

            PlanChangeValidationException ex = assertThrows(PlanChangeValidationException.class, () ->
                    prorationCalculator.calculate(subscription, currentPlan, targetPlan, targetPlan.getPrice(), LocalDateTime.now(), PlanChangeTiming.IMMEDIATE)
            );
            assertTrue(ex.getMessage().contains("Cross-audience plan change is not permitted"));
        }

        @Test
        @DisplayName("Currency mismatch between subscription and target plan is rejected")
        void testCurrencyMismatchRejected() {
            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Plan INR", "P_INR", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Plan USD", "P_USD", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("50.00"), "USD", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusMonths(1));

            PlanChangeValidationException ex = assertThrows(PlanChangeValidationException.class, () ->
                    prorationCalculator.calculate(subscription, currentPlan, targetPlan, targetPlan.getPrice(), LocalDateTime.now(), PlanChangeTiming.IMMEDIATE)
            );
            assertTrue(ex.getMessage().contains("Currency mismatch"));
        }

        @Test
        @DisplayName("Inactive or canceled subscription cannot change plan")
        void testCanceledSubscriptionCannotChange() {
            SubscriptionPlanEntity currentPlan = buildPlan(1L, "P1", "P1", PlanAudience.INDIVIDUAL_USER, new BigDecimal("1000.00"), "INR", 1);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "P2", "P2", PlanAudience.INDIVIDUAL_USER, new BigDecimal("2000.00"), "INR", 2);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusMonths(1));
            subscription.setStatus(SubscriptionStatus.CANCELED);

            PlanChangeValidationException ex = assertThrows(PlanChangeValidationException.class, () ->
                    prorationCalculator.calculate(subscription, currentPlan, targetPlan, targetPlan.getPrice(), LocalDateTime.now(), PlanChangeTiming.IMMEDIATE)
            );
            assertTrue(ex.getMessage().contains("Cannot change plan for subscription in CANCELED status"));
        }

        @Test
        @DisplayName("Identical target plan without interval change is rejected")
        void testIdenticalPlanChangeRejected() {
            SubscriptionPlanEntity currentPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER,
                    new BigDecimal("1000.00"), "INR", 1);

            SubscriptionEntity subscription = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusMonths(1));

            PlanChangeValidationException ex = assertThrows(PlanChangeValidationException.class, () ->
                    prorationCalculator.calculate(subscription, currentPlan, currentPlan, currentPlan.getPrice(), LocalDateTime.now(), PlanChangeTiming.IMMEDIATE)
            );
            assertTrue(ex.getMessage().contains("Target plan is identical to the current active plan"));
        }
    }

    @Nested
    @DisplayName("3. Execution, Payment Verification & Zero Fake Payments Tests")
    class ExecutionAndPaymentTests {

        @Test
        @DisplayName("Mandatory Rule 4: Immediate upgrade with positive net due requires verified payment ID")
        void testImmediateUpgradeWithoutPaymentFails() {
            LocalDateTime start = LocalDateTime.now().minusDays(10);
            LocalDateTime end = LocalDateTime.now().plusDays(20);
            SubscriptionEntity sub = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"), start, end);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Pro", "PRO", PlanAudience.INDIVIDUAL_USER, new BigDecimal("2000.00"), "INR", 2);

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER, new BigDecimal("1000.00"), "INR", 1)));
            when(planRepository.findById(2L)).thenReturn(Optional.of(targetPlan));
            when(pricingEngineService.resolvePrice(eq(2L), any(), eq("INR"), any()))
                    .thenReturn(PlanPriceSnapshot.builder()
                            .planId(2L)
                            .planCode("PRO")
                            .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("2000.00"), "INR"))
                            .billingInterval(BillingInterval.MONTHLY)
                            .build());

            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .providerPaymentId(null) // MISSING payment ID
                    .build();

            PlanChangePaymentRequiredException ex = assertThrows(PlanChangePaymentRequiredException.class, () ->
                    planChangeService.confirmPlanChange(10L, request, userAuth)
            );
            assertTrue(ex.getMessage().contains("Immediate upgrade requires verified payment"));
            assertTrue(ex.getAmountDue().compareTo(BigDecimal.ZERO) > 0);
        }

        @Test
        @DisplayName("Immediate upgrade with verified payment successfully updates subscription and records transaction & invoice")
        void testImmediateUpgradeWithVerifiedPaymentSucceeds() {
            LocalDateTime start = LocalDateTime.now().minusDays(10);
            LocalDateTime end = LocalDateTime.now().plusDays(20);
            SubscriptionEntity sub = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"), start, end);
            SubscriptionPlanEntity targetPlan = buildPlan(2L, "Pro", "PRO", PlanAudience.INDIVIDUAL_USER, new BigDecimal("2000.00"), "INR", 2);

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER, new BigDecimal("1000.00"), "INR", 1)));
            when(planRepository.findById(2L)).thenReturn(Optional.of(targetPlan));
            when(pricingEngineService.resolvePrice(eq(2L), any(), eq("INR"), any()))
                    .thenReturn(PlanPriceSnapshot.builder()
                            .planId(2L)
                            .planCode("PRO")
                            .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("2000.00"), "INR"))
                            .billingInterval(BillingInterval.MONTHLY)
                            .build());

            when(paymentTransactionRepository.save(any(PaymentTransactionEntity.class))).thenAnswer(invocation -> {
                PaymentTransactionEntity tx = invocation.getArgument(0);
                tx.setId(888L);
                return tx;
            });
            when(invoiceRepository.save(any(InvoiceEntity.class))).thenAnswer(invocation -> {
                InvoiceEntity inv = invocation.getArgument(0);
                inv.setId(999L);
                return inv;
            });
            when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(invocation -> {
                PlanChangeOperationEntity op = invocation.getArgument(0);
                op.setId(555L);
                return op;
            });
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .timing(PlanChangeTiming.IMMEDIATE)
                    .providerPaymentId("pay_rzp_mock_123456")
                    .providerOrderId("order_rzp_mock_654321")
                    .build();

            PlanChangeResultDto result = planChangeService.confirmPlanChange(10L, request, userAuth);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.COMPLETED, result.getStatus());
            assertEquals(PlanChangeType.UPGRADE, result.getChangeType());
            assertEquals(PlanChangeTiming.IMMEDIATE, result.getChangeTiming());
            assertEquals(888L, result.getTransactionId());
            assertEquals(999L, result.getInvoiceId());
            assertEquals(2L, sub.getPlanId());
            assertEquals(new BigDecimal("2000.00"), sub.getCurrentPrice());

            verify(paymentTransactionRepository).save(argThat(tx ->
                    tx.getStatus() == TransactionStatus.SUCCEEDED &&
                    "pay_rzp_mock_123456".equals(tx.getProviderPaymentId())
            ));
            verify(invoiceRepository).save(argThat(inv ->
                    inv.getStatus() == InvoiceStatus.PAID &&
                    "PAID".equals(inv.getPaymentStatus())
            ));
        }

        @Test
        @DisplayName("Scheduled change does not alter active plan immediately and persists pending fields")
        void testScheduledChangePersistsPendingState() {
            LocalDateTime start = LocalDateTime.now().minusDays(10);
            LocalDateTime end = LocalDateTime.now().plusDays(20);
            SubscriptionEntity sub = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), start, end);
            SubscriptionPlanEntity targetPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER, new BigDecimal("1000.00"), "INR", 1);

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planRepository.findById(2L)).thenReturn(Optional.of(buildPlan(2L, "Pro", "PRO", PlanAudience.INDIVIDUAL_USER, new BigDecimal("2000.00"), "INR", 2)));
            when(planRepository.findById(1L)).thenReturn(Optional.of(targetPlan));
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), any()))
                    .thenReturn(PlanPriceSnapshot.builder()
                            .planId(1L)
                            .planCode("STARTER")
                            .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("1000.00"), "INR"))
                            .billingInterval(BillingInterval.MONTHLY)
                            .build());

            when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(invocation -> {
                PlanChangeOperationEntity op = invocation.getArgument(0);
                op.setId(777L);
                return op;
            });
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(1L)
                    .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                    .build();

            PlanChangeResultDto result = planChangeService.confirmPlanChange(10L, request, userAuth);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.SCHEDULED, result.getStatus());
            assertEquals(PlanChangeTiming.SCHEDULED_AT_RENEWAL, result.getChangeTiming());

            // Active plan remains unchanged!
            assertEquals(2L, sub.getPlanId());
            assertEquals(new BigDecimal("2000.00"), sub.getCurrentPrice());

            // Pending fields populated
            assertEquals(1L, sub.getPendingPlanId());
            assertEquals(777L, sub.getPendingPlanChangeOperationId());
            assertEquals(end, sub.getPendingPlanEffectiveDate());
        }

        @Test
        @DisplayName("Scheduled plan change is activated when applyScheduledPlanChange is executed at renewal")
        void testApplyScheduledPlanChangeAtRenewal() {
            LocalDateTime start = LocalDateTime.now().minusDays(30);
            LocalDateTime end = LocalDateTime.now();
            SubscriptionEntity sub = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), start, end);
            sub.setPendingPlanId(1L);
            sub.setPendingPlanChangeOperationId(500L);
            sub.setPendingPlanEffectiveDate(end);

            SubscriptionPlanEntity targetPlan = buildPlan(1L, "Starter", "STARTER", PlanAudience.INDIVIDUAL_USER, new BigDecimal("1000.00"), "INR", 1);
            PlanChangeOperationEntity op = PlanChangeOperationEntity.builder()
                    .id(500L)
                    .operationKey("PCO-TEST1234")
                    .subscriptionId(10L)
                    .targetPlanId(1L)
                    .status(PlanChangeStatus.SCHEDULED)
                    .build();

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(targetPlan));
            when(planChangeOperationRepository.findById(500L)).thenReturn(Optional.of(op));
            when(pricingEngineService.resolvePrice(eq(1L), any(), eq("INR"), any()))
                    .thenReturn(PlanPriceSnapshot.builder()
                            .planId(1L)
                            .planCode("STARTER")
                            .money(com.hyrrapp.modules.billing.domain.model.Money.of(new BigDecimal("1000.00"), "INR"))
                            .billingInterval(BillingInterval.MONTHLY)
                            .build());
            when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            PlanChangeResultDto result = planChangeService.applyScheduledPlanChange(10L);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.COMPLETED, result.getStatus());
            assertEquals(1L, sub.getPlanId());
            assertEquals(new BigDecimal("1000.00"), sub.getCurrentPrice());
            assertNull(sub.getPendingPlanId());
            assertNull(sub.getPendingPlanChangeOperationId());
            assertNull(sub.getPendingPlanEffectiveDate());
        }

        @Test
        @DisplayName("Customer can cancel pending scheduled plan change before renewal")
        void testCancelPendingPlanChange() {
            SubscriptionEntity sub = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), LocalDateTime.now(), LocalDateTime.now().plusDays(15));
            sub.setPendingPlanId(1L);
            sub.setPendingPlanChangeOperationId(600L);

            PlanChangeOperationEntity op = PlanChangeOperationEntity.builder()
                    .id(600L)
                    .subscriptionId(10L)
                    .targetPlanId(1L)
                    .status(PlanChangeStatus.SCHEDULED)
                    .build();

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planChangeOperationRepository.findById(600L)).thenReturn(Optional.of(op));
            when(planChangeOperationRepository.save(any(PlanChangeOperationEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            PlanChangeResultDto result = planChangeService.cancelPendingPlanChange(10L, userAuth);

            assertNotNull(result);
            assertEquals(PlanChangeStatus.CANCELED, op.getStatus());
            assertNull(sub.getPendingPlanId());
            assertNull(sub.getPendingPlanChangeOperationId());
        }

        @Test
        @DisplayName("Attempting to schedule another change when one is already pending throws conflict")
        void testPendingPlanChangeConflict() {
            SubscriptionEntity sub = buildSubscription(10L, 100L, 2L, new BigDecimal("2000.00"), LocalDateTime.now(), LocalDateTime.now().plusDays(15));
            sub.setPendingPlanId(1L); // already pending!

            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));
            when(planRepository.findById(2L)).thenReturn(Optional.of(buildPlan(2L, "Pro", "PRO", PlanAudience.INDIVIDUAL_USER, new BigDecimal("2000.00"), "INR", 2)));
            when(planRepository.findById(3L)).thenReturn(Optional.of(buildPlan(3L, "Basic", "BASIC", PlanAudience.INDIVIDUAL_USER, new BigDecimal("500.00"), "INR", 0)));

            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(3L)
                    .timing(PlanChangeTiming.SCHEDULED_AT_RENEWAL)
                    .build();

            assertThrows(PendingPlanChangeConflictException.class, () ->
                    planChangeService.confirmPlanChange(10L, request, userAuth)
            );
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation, Security & Idempotency Tests")
    class SecurityAndIdempotencyTests {

        @Test
        @DisplayName("Cross-tenant access violation: User cannot modify another user's subscription")
        void testCrossTenantAccessViolation() {
            SubscriptionEntity foreignSub = buildSubscription(99L, 999L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusDays(20));

            when(subscriptionRepository.findById(99L)).thenReturn(Optional.of(foreignSub));

            PlanChangePreviewRequest previewReq = PlanChangePreviewRequest.builder()
                    .targetPlanId(2L)
                    .build();

            assertThrows(TenantAccessViolationException.class, () ->
                    planChangeService.previewPlanChange(99L, previewReq, userAuth)
            );

            ConfirmPlanChangeRequest confirmReq = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .build();

            assertThrows(TenantAccessViolationException.class, () ->
                    planChangeService.confirmPlanChange(99L, confirmReq, userAuth)
            );
        }

        @Test
        @DisplayName("Idempotent confirmation: Replay of confirmed request with idempotency key returns existing operation")
        void testIdempotentConfirmationReplay() {
            SubscriptionEntity sub = buildSubscription(10L, 100L, 1L, new BigDecimal("1000.00"),
                    LocalDateTime.now(), LocalDateTime.now().plusDays(20));
            when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(sub));

            PlanChangeOperationEntity existingOp = PlanChangeOperationEntity.builder()
                    .operationKey("PCO-IDEM1234")
                    .subscriptionId(10L)
                    .previousPlanId(1L)
                    .targetPlanId(2L)
                    .idempotencyKey("idem-key-abc-123")
                    .status(PlanChangeStatus.COMPLETED)
                    .changeType(PlanChangeType.UPGRADE)
                    .changeTiming(PlanChangeTiming.IMMEDIATE)
                    .currency("INR")
                    .previousPlanPrice(new BigDecimal("1000.00"))
                    .targetPlanPrice(new BigDecimal("2000.00"))
                    .netAmountDue(new BigDecimal("500.00"))
                    .creditAmount(BigDecimal.ZERO)
                    .build();

            when(planChangeOperationRepository.findByIdempotencyKey("idem-key-abc-123")).thenReturn(Optional.of(existingOp));

            ConfirmPlanChangeRequest request = ConfirmPlanChangeRequest.builder()
                    .targetPlanId(2L)
                    .idempotencyKey("idem-key-abc-123")
                    .build();

            PlanChangeResultDto result = planChangeService.confirmPlanChange(10L, request, userAuth);

            assertNotNull(result);
            assertEquals("PCO-IDEM1234", result.getOperationKey());
            assertTrue(result.getMessage().contains("Existing operation returned"));

            // Verified that NO new transaction, invoice, or plan update occurred
            verify(paymentTransactionRepository, never()).save(any());
            verify(invoiceRepository, never()).save(any());
        }
    }
}
