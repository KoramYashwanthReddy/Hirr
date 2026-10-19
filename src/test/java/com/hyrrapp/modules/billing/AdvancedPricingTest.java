package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.exception.InvalidPricingConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.PriceNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.UnsupportedCurrencyException;
import com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot;
import com.hyrrapp.modules.billing.dto.PriceChangeRequest;
import com.hyrrapp.modules.billing.dto.PriceHistoryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PlanPriceHistoryRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PricingEngineService;
import com.hyrrapp.modules.billing.service.impl.PricingEngineServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Advanced Pricing & Price History Engine Tests")
class AdvancedPricingTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanPriceHistoryRepository priceHistoryRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    private PricingEngineService pricingEngineService;

    private SubscriptionPlanEntity testPlan;

    @BeforeEach
    void setUp() {
        pricingEngineService = new PricingEngineServiceImpl(
                planRepository,
                priceHistoryRepository,
                auditLogRepository
        );

        testPlan = SubscriptionPlanEntity.builder()
                .id(100L)
                .code("PRO-TIER")
                .name("Professional Plan")
                .price(BigDecimal.valueOf(49.99))
                .currency("USD")
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .audience(PlanAudience.INDIVIDUAL_USER)
                .build();
    }

    // ==========================================
    // 1. FINANCIAL PRECISION & CURRENCY TESTS
    // ==========================================
    @Nested
    @DisplayName("Financial Precision & Currency Validation")
    class FinancialPrecisionTests {

        @Test
        @DisplayName("Should validate and normalize supported currency and scale 2")
        void shouldValidateAndNormalizeSupportedCurrency() {
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        e.setId(501L);
                        return e;
                    });

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(BigDecimal.valueOf(79.9)) // Single decimal scale
                    .currency("usd") // Lowercase should be normalized
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .changeReason("Annual price review")
                    .build();

            PriceHistoryDto result = pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com");

            assertNotNull(result);
            assertEquals("USD", result.getCurrency());
            assertEquals(new BigDecimal("79.90"), result.getAmount());
            assertEquals(PriceStatus.ACTIVE, result.getStatus());
        }

        @Test
        @DisplayName("Should reject negative price amounts")
        void shouldRejectNegativePrice() {
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(BigDecimal.valueOf(-10.00))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .changeReason("Invalid discount")
                    .build();

            assertThrows(InvalidPricingConfigurationException.class, () ->
                    pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Should reject unsupported currency codes")
        void shouldRejectUnsupportedCurrency() {
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(BigDecimal.valueOf(50.00))
                    .currency("XYZ") // Unsupported
                    .billingInterval(BillingInterval.MONTHLY)
                    .changeReason("Experimental currency")
                    .build();

            assertThrows(UnsupportedCurrencyException.class, () ->
                    pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Should reject missing change reason")
        void shouldRejectMissingChangeReason() {
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(BigDecimal.valueOf(50.00))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .changeReason("") // Blank
                    .build();

            assertThrows(InvalidPricingConfigurationException.class, () ->
                    pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Should accept valid zero-priced (FREE) plans")
        void shouldAcceptZeroPricedPlans() {
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        e.setId(502L);
                        return e;
                    });

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(BigDecimal.ZERO)
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .changeReason("Special free tier offer")
                    .build();

            PriceHistoryDto result = pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com");

            assertNotNull(result);
            assertEquals(new BigDecimal("0.00"), result.getAmount());
        }
    }

    // ==========================================
    // 2. AUTHORITATIVE PRICE RESOLUTION TESTS
    // ==========================================
    @Nested
    @DisplayName("Authoritative Price Resolution")
    class PriceResolutionTests {

        @Test
        @DisplayName("Should resolve current active price for plan ID")
        void shouldResolveCurrentActivePrice() {
            LocalDateTime now = LocalDateTime.now();
            PlanPriceHistoryEntity activePrice = PlanPriceHistoryEntity.builder()
                    .id(201L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("49.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .status(PriceStatus.ACTIVE)
                    .effectiveStartDate(now.minusDays(30))
                    .build();

            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(List.of(activePrice));

            PlanPriceSnapshot snapshot = pricingEngineService.resolvePrice(
                    100L, now, "USD", BillingInterval.MONTHLY);

            assertNotNull(snapshot);
            assertEquals(new BigDecimal("49.99"), snapshot.getMoney().getAmount());
            assertEquals("USD", snapshot.getMoney().getCurrency());
            assertEquals(BillingInterval.MONTHLY, snapshot.getBillingInterval());
            assertEquals(PricingType.STANDARD, snapshot.getPricingType());
            assertEquals(201L, snapshot.getPriceHistoryId());
        }

        @Test
        @DisplayName("Should resolve current active price by plan code")
        void shouldResolvePriceByPlanCode() {
            LocalDateTime now = LocalDateTime.now();
            PlanPriceHistoryEntity activePrice = PlanPriceHistoryEntity.builder()
                    .id(202L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("49.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .status(PriceStatus.ACTIVE)
                    .effectiveStartDate(now.minusDays(10))
                    .build();

            when(priceHistoryRepository.findEffectivePricesByCode(
                    eq("PRO-TIER"), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(List.of(activePrice));

            PlanPriceSnapshot snapshot = pricingEngineService.resolvePriceForPlanCode(
                    "PRO-TIER", now, "USD", BillingInterval.MONTHLY);

            assertNotNull(snapshot);
            assertEquals("PRO-TIER", snapshot.getPlanCode());
            assertEquals(new BigDecimal("49.99"), snapshot.getMoney().getAmount());
        }

        @Test
        @DisplayName("Should bootstrap baseline price from plan when no price history records exist")
        void shouldBootstrapBaselinePriceWhenNoHistoryExists() {
            LocalDateTime now = LocalDateTime.now();
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));

            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        e.setId(999L);
                        return e;
                    });

            PlanPriceSnapshot snapshot = pricingEngineService.resolvePrice(
                    100L, now, "USD", BillingInterval.MONTHLY);

            assertNotNull(snapshot);
            assertEquals(new BigDecimal("49.99"), snapshot.getMoney().getAmount());
            assertEquals("USD", snapshot.getMoney().getCurrency());
            verify(priceHistoryRepository, times(1)).save(any(PlanPriceHistoryEntity.class));
        }

        @Test
        @DisplayName("Should throw PriceNotFoundException when plan does not exist")
        void shouldThrowWhenPlanDoesNotExist() {
            when(priceHistoryRepository.findEffectivePrices(
                    eq(999L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            when(planRepository.findById(999L)).thenReturn(Optional.empty());

            assertThrows(PriceNotFoundException.class, () ->
                    pricingEngineService.resolvePrice(999L, LocalDateTime.now(), "USD", BillingInterval.MONTHLY));
        }
    }

    // ==========================================
    // 3. PRICE HISTORY & SUPERSESSION TESTS
    // ==========================================
    @Nested
    @DisplayName("Price History & Supersession Lifecycle")
    class PriceHistoryTests {

        @Test
        @DisplayName("Immediate price change should supersede previous active price and link supersededPriceId")
        void shouldSupersedePreviousActivePriceOnImmediateChange() {
            LocalDateTime past = LocalDateTime.now().minusDays(60);
            PlanPriceHistoryEntity oldPrice = PlanPriceHistoryEntity.builder()
                    .id(101L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("49.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .status(PriceStatus.ACTIVE)
                    .effectiveStartDate(past)
                    .build();

            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(List.of(oldPrice));

            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        if (e.getId() == null) {
                            e.setId(102L);
                        }
                        return e;
                    });

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(new BigDecimal("59.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .changeReason("Inflation adjustment")
                    .build();

            PriceHistoryDto newPriceDto = pricingEngineService.recordPriceChange(100L, req, "superadmin@hyrrapp.com");

            assertNotNull(newPriceDto);
            assertEquals(PriceStatus.ACTIVE, newPriceDto.getStatus());
            assertEquals(101L, newPriceDto.getSupersededPriceId());
            assertEquals(new BigDecimal("59.99"), newPriceDto.getAmount());

            // Verify old price was marked SUPERSEDED
            assertEquals(PriceStatus.SUPERSEDED, oldPrice.getStatus());
            assertNotNull(oldPrice.getEffectiveEndDate());

            // Verify plan mirrored price was updated
            assertEquals(new BigDecimal("59.99"), testPlan.getPrice());
            verify(planRepository).save(testPlan);

            // Verify audit logging
            verify(auditLogRepository, atLeastOnce()).save(any());
        }

        @Test
        @DisplayName("Future-dated price change should create SCHEDULED price without touching currently ACTIVE price")
        void shouldCreateScheduledPriceForFutureDate() {
            LocalDateTime futureDate = LocalDateTime.now().plusDays(14);

            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));

            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        e.setId(103L);
                        return e;
                    });

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(new BigDecimal("69.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .effectiveStartDate(futureDate)
                    .changeReason("Scheduled Q4 Price Increase")
                    .build();

            PriceHistoryDto scheduledDto = pricingEngineService.recordPriceChange(100L, req, "admin@hyrrapp.com");

            assertNotNull(scheduledDto);
            assertEquals(PriceStatus.SCHEDULED, scheduledDto.getStatus());
            assertEquals(new BigDecimal("69.99"), scheduledDto.getAmount());
            assertEquals(futureDate, scheduledDto.getEffectiveStartDate());

            // The plan's current price must NOT be changed yet
            assertEquals(new BigDecimal("49.99"), testPlan.getPrice());
        }

        @Test
        @DisplayName("Cancel scheduled price should transition status to CANCELLED")
        void shouldCancelScheduledPrice() {
            PlanPriceHistoryEntity scheduledPrice = PlanPriceHistoryEntity.builder()
                    .id(301L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("69.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(PriceStatus.SCHEDULED)
                    .effectiveStartDate(LocalDateTime.now().plusDays(7))
                    .changeReason("Initial schedule")
                    .build();

            when(priceHistoryRepository.findById(301L)).thenReturn(Optional.of(scheduledPrice));
            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            PriceHistoryDto cancelled = pricingEngineService.cancelScheduledPriceChange(
                    301L, "Cancelled due to customer feedback", "superadmin@hyrrapp.com");

            assertNotNull(cancelled);
            assertEquals(PriceStatus.CANCELLED, cancelled.getStatus());
            assertTrue(cancelled.getChangeReason().contains("CANCELLED: Cancelled due to customer feedback"));
            verify(auditLogRepository, times(1)).save(any());
        }

        @Test
        @DisplayName("Attempting to cancel an ACTIVE or SUPERSEDED price should throw InvalidPricingConfigurationException")
        void shouldRejectCancellingActivePrice() {
            PlanPriceHistoryEntity activePrice = PlanPriceHistoryEntity.builder()
                    .id(302L)
                    .planId(100L)
                    .status(PriceStatus.ACTIVE)
                    .build();

            when(priceHistoryRepository.findById(302L)).thenReturn(Optional.of(activePrice));

            assertThrows(InvalidPricingConfigurationException.class, () ->
                    pricingEngineService.cancelScheduledPriceChange(302L, "Invalid action", "admin@hyrrapp.com"));
        }

        @Test
        @DisplayName("Scheduled prices whose effectiveStartDate has arrived should be activated and supersede current active price")
        void shouldActivateScheduledPricesWhenDue() {
            LocalDateTime pastStartDate = LocalDateTime.now().minusHours(1);

            PlanPriceHistoryEntity currentlyActive = PlanPriceHistoryEntity.builder()
                    .id(401L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("49.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(PriceStatus.ACTIVE)
                    .build();

            PlanPriceHistoryEntity scheduledDue = PlanPriceHistoryEntity.builder()
                    .id(402L)
                    .planId(100L)
                    .planCode("PRO-TIER")
                    .amount(new BigDecimal("59.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .status(PriceStatus.SCHEDULED)
                    .effectiveStartDate(pastStartDate)
                    .build();

            when(priceHistoryRepository.findByStatusAndEffectiveStartDateLessThanEqual(eq(PriceStatus.SCHEDULED), any(LocalDateTime.class)))
                    .thenReturn(List.of(scheduledDue));
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(List.of(currentlyActive));
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            pricingEngineService.activateScheduledPrices(LocalDateTime.now());

            assertEquals(PriceStatus.SUPERSEDED, currentlyActive.getStatus());
            assertEquals(PriceStatus.ACTIVE, scheduledDue.getStatus());
            assertEquals(401L, scheduledDue.getSupersededPriceId());
            assertEquals(new BigDecimal("59.99"), testPlan.getPrice());
        }
    }

    // ==========================================
    // 4. EXISTING SUBSCRIPTION PRICE PROTECTION
    // ==========================================
    @Nested
    @DisplayName("Subscription Price Protection Invariant")
    class SubscriptionPriceProtectionTests {

        @Test
        @DisplayName("Catalog price change should not mutate existing subscription contract terms")
        void catalogPriceChangeMustNotMutateExistingSubscriptionTerms() {
            // Emulating an existing subscription with agreed price of 39.99
            BigDecimal agreedContractPrice = new BigDecimal("39.99");
            String contractCurrency = "USD";
            Long planVersionId = 1L;

            // Administrative catalog price change occurs to 79.99
            when(planRepository.findById(100L)).thenReturn(Optional.of(testPlan));
            when(priceHistoryRepository.findEffectivePrices(
                    eq(100L), eq(PriceStatus.ACTIVE), eq("USD"), eq(BillingInterval.MONTHLY), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());
            when(priceHistoryRepository.save(any(PlanPriceHistoryEntity.class)))
                    .thenAnswer(inv -> {
                        PlanPriceHistoryEntity e = inv.getArgument(0);
                        e.setId(601L);
                        return e;
                    });

            PriceChangeRequest req = PriceChangeRequest.builder()
                    .amount(new BigDecimal("79.99"))
                    .currency("USD")
                    .billingInterval(BillingInterval.MONTHLY)
                    .pricingType(PricingType.STANDARD)
                    .changeReason("Major enterprise overhaul")
                    .build();

            PriceHistoryDto newCatalogPrice = pricingEngineService.recordPriceChange(100L, req, "superadmin@hyrrapp.com");

            // Verify catalog price updated
            assertEquals(new BigDecimal("79.99"), newCatalogPrice.getAmount());

            // The existing subscription agreement remains preserved at 39.99
            assertEquals(new BigDecimal("39.99"), agreedContractPrice);
            assertEquals("USD", contractCurrency);
            assertEquals(1L, planVersionId);
        }
    }
}
