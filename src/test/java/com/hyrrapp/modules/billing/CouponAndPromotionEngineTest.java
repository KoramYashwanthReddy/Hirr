package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.domain.exception.CouponNotFoundException;
import com.hyrrapp.modules.billing.domain.exception.CouponRedemptionLimitExceededException;
import com.hyrrapp.modules.billing.domain.exception.CouponValidationException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.model.DiscountCalculationResult;
import com.hyrrapp.modules.billing.domain.service.DiscountCalculator;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.impl.CouponServiceImpl;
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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Coupons, Promotions & Discount Rule Engine Tests")
public class CouponAndPromotionEngineTest {

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponRedemptionRepository redemptionRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Spy
    private DiscountCalculator discountCalculator = new DiscountCalculator();

    private BillingOwnershipGuard ownershipGuard;
    private CouponServiceImpl couponService;

    private Authentication userAuth;
    private Authentication superAdminAuth;
    private User testUser;
    private BillingAccountEntity userAccount;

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

        couponService = new CouponServiceImpl(
                couponRepository,
                redemptionRepository,
                billingAccountRepository,
                planRepository,
                subscriptionRepository,
                auditLogRepository,
                discountCalculator,
                ownershipGuard
        );

        testUser = User.builder()
                .id(100L)
                .email("subscriber@example.com")
                .name("Test Subscriber")
                .active(true)
                .build();
        lenient().when(userRepository.findByEmail("subscriber@example.com")).thenReturn(Optional.of(testUser));

        userAccount = BillingAccountEntity.builder()
                .id(500L)
                .accountNumber("ACT-500")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(100L)
                .billingEmail("subscriber@example.com")
                .billingName("Test Subscriber")
                .status(BillingAccountStatus.ACTIVE)
                .build();

        userAuth = new UsernamePasswordAuthenticationToken(
                "subscriber@example.com",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        superAdminAuth = new UsernamePasswordAuthenticationToken(
                "superadmin@hyrrapp.com",
                "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );

        SecurityContextHolder.getContext().setAuthentication(userAuth);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // 1. DISCOUNT CALCULATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Authoritative Discount Calculator Unit Tests")
    class DiscountCalculatorTests {

        @Test
        @DisplayName("Should correctly calculate 20% discount on ₹2000")
        void calculatePercentageDiscountSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("SAVE20")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("20.00"))
                    .currency("INR")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .build();

            DiscountCalculationResult result = discountCalculator.calculate(new BigDecimal("2000.00"), "INR", coupon);

            assertNotNull(result);
            assertEquals(new BigDecimal("2000.00"), result.getBaseAmount());
            assertEquals(new BigDecimal("400.00"), result.getDiscountAmount());
            assertEquals(new BigDecimal("1600.00"), result.getFinalAmount());
            assertEquals("INR", result.getCurrency());
        }

        @Test
        @DisplayName("Should enforce maximum discount amount cap on percentage discounts")
        void calculatePercentageWithCap() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("HALF50")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("50.00"))
                    .maxDiscountAmount(new BigDecimal("500.00"))
                    .currency("INR")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .build();

            // 50% of ₹2000 is ₹1000, but cap is ₹500
            DiscountCalculationResult result = discountCalculator.calculate(new BigDecimal("2000.00"), "INR", coupon);

            assertEquals(new BigDecimal("500.00"), result.getDiscountAmount());
            assertEquals(new BigDecimal("1500.00"), result.getFinalAmount());
        }

        @Test
        @DisplayName("Should correctly calculate fixed amount discount of ₹300 on ₹2000")
        void calculateFixedAmountDiscountSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("FLAT300")
                    .discountType(DiscountType.FIXED_AMOUNT)
                    .discountValue(new BigDecimal("300.00"))
                    .currency("INR")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .build();

            DiscountCalculationResult result = discountCalculator.calculate(new BigDecimal("2000.00"), "INR", coupon);

            assertEquals(new BigDecimal("300.00"), result.getDiscountAmount());
            assertEquals(new BigDecimal("1700.00"), result.getFinalAmount());
        }

        @Test
        @DisplayName("Should prevent fixed discount from exceeding purchase amount and causing negative total")
        void calculateFixedAmountCannotBeNegative() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("HUGE5000")
                    .discountType(DiscountType.FIXED_AMOUNT)
                    .discountValue(new BigDecimal("5000.00"))
                    .currency("INR")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .build();

            DiscountCalculationResult result = discountCalculator.calculate(new BigDecimal("1500.00"), "INR", coupon);

            // Discount is capped at original amount, final payable is 0.00
            assertEquals(new BigDecimal("1500.00"), result.getDiscountAmount());
            assertEquals(new BigDecimal("0.00"), result.getFinalAmount());
        }

        @Test
        @DisplayName("Should reject purchase below minimum purchase threshold")
        void rejectBelowMinimumPurchase() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("MIN1000")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10.00"))
                    .minPurchaseAmount(new BigDecimal("1000.00"))
                    .currency("INR")
                    .build();

            assertThrows(CouponValidationException.class, () ->
                    discountCalculator.calculate(new BigDecimal("750.00"), "INR", coupon));
        }

        @Test
        @DisplayName("Should reject calculation when currency does not match")
        void rejectCurrencyMismatch() {
            CouponEntity coupon = CouponEntity.builder()
                    .code("USDONLY")
                    .discountType(DiscountType.FIXED_AMOUNT)
                    .discountValue(new BigDecimal("10.00"))
                    .currency("USD")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .build();

            assertThrows(CouponValidationException.class, () ->
                    discountCalculator.calculate(new BigDecimal("1000.00"), "INR", coupon));
        }
    }

    // =========================================================================
    // 2. ELIGIBILITY VALIDATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Centralized Eligibility Rule Engine Tests")
    class EligibilityValidationTests {

        @Test
        @DisplayName("Should reject non-existent coupon")
        void validateNonExistentCoupon() {
            when(couponRepository.findByCodeIgnoreCase("NONEXISTENT")).thenReturn(Optional.empty());

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("NONEXISTENT")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("does not exist"));
        }

        @Test
        @DisplayName("Should reject coupon in DRAFT status")
        void validateDraftCouponRejected() {
            CouponEntity draftCoupon = CouponEntity.builder()
                    .code("DRAFTCODE")
                    .name("Draft Coupon")
                    .status(CouponStatus.DRAFT)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10.00"))
                    .build();

            when(couponRepository.findByCodeIgnoreCase("DRAFTCODE")).thenReturn(Optional.of(draftCoupon));

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("DRAFTCODE")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("not currently published"));
        }

        @Test
        @DisplayName("Should reject expired coupon")
        void validateExpiredCouponRejected() {
            CouponEntity expiredCoupon = CouponEntity.builder()
                    .code("EXPIREDCODE")
                    .name("Expired Coupon")
                    .status(CouponStatus.PUBLISHED)
                    .validUntil(LocalDateTime.now().minusDays(2))
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10.00"))
                    .build();

            when(couponRepository.findByCodeIgnoreCase("EXPIREDCODE")).thenReturn(Optional.of(expiredCoupon));

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("EXPIREDCODE")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("expired"));
        }

        @Test
        @DisplayName("Should reject coupon if audience does not match account type")
        void validateAudienceMismatchRejected() {
            CouponEntity companyOnlyCoupon = CouponEntity.builder()
                    .code("CORP50")
                    .name("Corporate Discount")
                    .status(CouponStatus.PUBLISHED)
                    .applicableAudience(PlanAudience.COMPANY)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("50.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("CORP50")).thenReturn(Optional.of(companyOnlyCoupon));
            when(billingAccountRepository.findByUserEmail("subscriber@example.com")).thenReturn(Optional.of(userAccount));

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("CORP50")
                    .purchaseAmount(new BigDecimal("5000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("exclusive to COMPANY"));
        }

        @Test
        @DisplayName("Should reject coupon if billing interval does not match restriction")
        void validateIntervalMismatchRejected() {
            CouponEntity annualOnlyCoupon = CouponEntity.builder()
                    .code("ANNUAL25")
                    .name("Annual Discount")
                    .status(CouponStatus.PUBLISHED)
                    .applicableInterval(BillingInterval.ANNUAL)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("25.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("ANNUAL25")).thenReturn(Optional.of(annualOnlyCoupon));

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("ANNUAL25")
                    .billingInterval(BillingInterval.MONTHLY)
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("applicable to ANNUAL"));
        }

        @Test
        @DisplayName("Should reject first-time customer coupon if user has existing subscriptions")
        void validateFirstTimeCustomerRestriction() {
            CouponEntity firstTimeCoupon = CouponEntity.builder()
                    .code("NEWBIE")
                    .name("Welcome New Customer")
                    .status(CouponStatus.PUBLISHED)
                    .firstTimeCustomerOnly(true)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("20.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("NEWBIE")).thenReturn(Optional.of(firstTimeCoupon));
            when(billingAccountRepository.findByUserEmail("subscriber@example.com")).thenReturn(Optional.of(userAccount));
            when(subscriptionRepository.countByBillingAccountId(500L)).thenReturn(2L);

            CouponValidationRequest request = CouponValidationRequest.builder()
                    .couponCode("NEWBIE")
                    .purchaseAmount(new BigDecimal("2000.00"))
                    .build();

            CouponValidationResponse response = couponService.validateCoupon(request, userAuth);

            assertFalse(response.isEligible());
            assertTrue(response.getRejectionReason().contains("first-time subscribers"));
        }
    }

    // =========================================================================
    // 3. REDEMPTION LIMITS & CONCURRENCY TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Redemption Limits & Concurrency Protection Tests")
    class RedemptionLimitsTests {

        @Test
        @DisplayName("Should reject reservation when global redemption limit is reached")
        void rejectWhenGlobalLimitReached() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(1L)
                    .code("LIMITED100")
                    .status(CouponStatus.PUBLISHED)
                    .globalRedemptionLimit(100)
                    .redemptionCount(100)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("LIMITED100")).thenReturn(Optional.of(coupon));

            ReserveCouponRequest request = ReserveCouponRequest.builder()
                    .couponCode("LIMITED100")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            assertThrows(CouponRedemptionLimitExceededException.class, () ->
                    couponService.reserveCoupon(request, userAuth));
        }

        @Test
        @DisplayName("Should reject reservation when per-customer redemption limit is reached")
        void rejectWhenPerCustomerLimitReached() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(1L)
                    .code("ONCEONLY")
                    .status(CouponStatus.PUBLISHED)
                    .perCustomerRedemptionLimit(1)
                    .redemptionCount(5)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("15.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("ONCEONLY")).thenReturn(Optional.of(coupon));
            when(billingAccountRepository.findByUserEmail("subscriber@example.com")).thenReturn(Optional.of(userAccount));
            when(redemptionRepository.countByCouponIdAndBillingAccountIdAndStatusIn(eq(1L), eq(500L), any()))
                    .thenReturn(1L);

            ReserveCouponRequest request = ReserveCouponRequest.builder()
                    .couponCode("ONCEONLY")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            assertThrows(CouponRedemptionLimitExceededException.class, () ->
                    couponService.reserveCoupon(request, userAuth));
        }

        @Test
        @DisplayName("Should handle optimistic locking failure safely under concurrent redemption race")
        void handleOptimisticLockRace() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(1L)
                    .code("LASTSLOT")
                    .status(CouponStatus.PUBLISHED)
                    .globalRedemptionLimit(10)
                    .redemptionCount(9)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("20.00"))
                    .currency("INR")
                    .version(1L)
                    .build();

            when(couponRepository.findByCodeIgnoreCase("LASTSLOT")).thenReturn(Optional.of(coupon));
            when(billingAccountRepository.findByUserEmail("subscriber@example.com")).thenReturn(Optional.of(userAccount));
            when(redemptionRepository.countByCouponIdAndBillingAccountIdAndStatusIn(any(), any(), any()))
                    .thenReturn(0L);

            // Simulate optimistic locking collision on database write
            when(couponRepository.saveAndFlush(any(CouponEntity.class)))
                    .thenThrow(new ObjectOptimisticLockingFailureException(CouponEntity.class, 1L));

            ReserveCouponRequest request = ReserveCouponRequest.builder()
                    .couponCode("LASTSLOT")
                    .purchaseAmount(new BigDecimal("1000.00"))
                    .build();

            assertThrows(ObjectOptimisticLockingFailureException.class, () ->
                    couponService.reserveCoupon(request, userAuth));
        }
    }

    // =========================================================================
    // 4. RESERVATION & LIFECYCLE TESTS (ZERO FAKE PAYMENTS)
    // =========================================================================
    @Nested
    @DisplayName("4. Reservation & Payment Lifecycle Engine Tests")
    class ReservationLifecycleTests {

        @Test
        @DisplayName("Should successfully reserve coupon with unique redemption key")
        void reserveCouponSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(10L)
                    .code("SAVE30")
                    .status(CouponStatus.PUBLISHED)
                    .globalRedemptionLimit(50)
                    .redemptionCount(5)
                    .perCustomerRedemptionLimit(1)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("30.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findByCodeIgnoreCase("SAVE30")).thenReturn(Optional.of(coupon));
            when(billingAccountRepository.findByUserEmail("subscriber@example.com")).thenReturn(Optional.of(userAccount));
            when(redemptionRepository.countByCouponIdAndBillingAccountIdAndStatusIn(eq(10L), eq(500L), any()))
                    .thenReturn(0L);

            when(couponRepository.saveAndFlush(any(CouponEntity.class))).thenAnswer(inv -> inv.getArgument(0));
            when(redemptionRepository.save(any(CouponRedemptionEntity.class))).thenAnswer(inv -> {
                CouponRedemptionEntity entity = inv.getArgument(0);
                entity.setId(101L);
                return entity;
            });

            ReserveCouponRequest request = ReserveCouponRequest.builder()
                    .couponCode("SAVE30")
                    .purchaseAmount(new BigDecimal("3000.00"))
                    .idempotencyKey("IDEMP-CHK-001")
                    .build();

            CouponRedemptionDto result = couponService.reserveCoupon(request, userAuth);

            assertNotNull(result);
            assertEquals("SAVE30", result.getCouponCode());
            assertEquals(RedemptionStatus.RESERVED, result.getStatus());
            assertEquals(new BigDecimal("3000.00"), result.getOriginalAmount());
            assertEquals(new BigDecimal("900.00"), result.getDiscountAmount());
            assertEquals(new BigDecimal("2100.00"), result.getFinalAmount());
            assertTrue(result.getRedemptionKey().startsWith("RED-"));

            // Verify coupon usage counter was incremented
            assertEquals(6, coupon.getRedemptionCount());
            verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Should return existing reservation on identical idempotency key replay")
        void idempotentReservationReplay() {
            CouponRedemptionEntity existing = CouponRedemptionEntity.builder()
                    .id(101L)
                    .redemptionKey("RED-EXISTING-KEY")
                    .couponId(10L)
                    .couponCode("SAVE30")
                    .status(RedemptionStatus.RESERVED)
                    .originalAmount(new BigDecimal("3000.00"))
                    .discountAmount(new BigDecimal("900.00"))
                    .finalAmount(new BigDecimal("2100.00"))
                    .currency("INR")
                    .idempotencyKey("IDEMP-CHK-001")
                    .build();

            when(redemptionRepository.findByIdempotencyKey("IDEMP-CHK-001")).thenReturn(Optional.of(existing));

            ReserveCouponRequest request = ReserveCouponRequest.builder()
                    .couponCode("SAVE30")
                    .purchaseAmount(new BigDecimal("3000.00"))
                    .idempotencyKey("IDEMP-CHK-001")
                    .build();

            CouponRedemptionDto result = couponService.reserveCoupon(request, userAuth);

            assertEquals("RED-EXISTING-KEY", result.getRedemptionKey());
            verify(couponRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Should release reservation back to pool on cancellation")
        void releaseCouponReservationSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(10L)
                    .code("SAVE30")
                    .redemptionCount(5)
                    .build();

            CouponRedemptionEntity redemption = CouponRedemptionEntity.builder()
                    .id(200L)
                    .redemptionKey("RED-CANCEL-001")
                    .couponId(10L)
                    .couponCode("SAVE30")
                    .status(RedemptionStatus.RESERVED)
                    .billingAccountId(500L)
                    .userId(100L)
                    .build();

            when(redemptionRepository.findByRedemptionKey("RED-CANCEL-001")).thenReturn(Optional.of(redemption));
            when(couponRepository.findById(10L)).thenReturn(Optional.of(coupon));
            when(userRepository.findByEmail("subscriber@example.com")).thenReturn(Optional.of(testUser));
            when(billingAccountRepository.findById(500L)).thenReturn(Optional.of(userAccount));

            couponService.releaseCouponReservation("RED-CANCEL-001", "Customer abandoned checkout", userAuth);

            assertEquals(RedemptionStatus.RELEASED, redemption.getStatus());
            assertEquals("Customer abandoned checkout", redemption.getReleaseReason());
            assertNotNull(redemption.getReleasedAt());
            assertEquals(4, coupon.getRedemptionCount()); // Decremented back to 4
        }

        @Test
        @DisplayName("Should finalize redemption to APPLIED only upon verified payment (Zero Fake Payments)")
        void finalizeRedemptionOnVerifiedPayment() {
            CouponRedemptionEntity redemption = CouponRedemptionEntity.builder()
                    .id(200L)
                    .redemptionKey("RED-VERIFY-001")
                    .couponId(10L)
                    .couponCode("SAVE30")
                    .status(RedemptionStatus.RESERVED)
                    .billingAccountId(500L)
                    .userId(100L)
                    .finalAmount(new BigDecimal("2100.00"))
                    .build();

            when(redemptionRepository.findByRedemptionKey("RED-VERIFY-001")).thenReturn(Optional.of(redemption));

            // Positive final amount requires non-null transactionId and invoiceId
            couponService.finalizeCouponRedemption("RED-VERIFY-001", 999L, 888L, 777L);

            assertEquals(RedemptionStatus.APPLIED, redemption.getStatus());
            assertEquals(999L, redemption.getTransactionId());
            assertEquals(888L, redemption.getInvoiceId());
            assertEquals(777L, redemption.getSubscriptionId());
            assertNotNull(redemption.getAppliedAt());
        }

        @Test
        @DisplayName("Should reject finalization when payment proof is missing for positive balance due")
        void rejectFinalizationWithoutPaymentProof() {
            CouponRedemptionEntity redemption = CouponRedemptionEntity.builder()
                    .id(200L)
                    .redemptionKey("RED-UNPAID-001")
                    .couponId(10L)
                    .status(RedemptionStatus.RESERVED)
                    .finalAmount(new BigDecimal("1500.00"))
                    .build();

            when(redemptionRepository.findByRedemptionKey("RED-UNPAID-001")).thenReturn(Optional.of(redemption));

            // Null transactionId for positive balance due must throw exception
            assertThrows(CouponValidationException.class, () ->
                    couponService.finalizeCouponRedemption("RED-UNPAID-001", null, 888L, 777L));
        }
    }

    // =========================================================================
    // 5. SECURITY & TENANT ISOLATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Security & Tenant Isolation Tests")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("Customer cannot release or modify another customer's redemption (IDOR defense)")
        void preventCrossTenantRedemptionAccess() {
            CouponRedemptionEntity otherTenantRedemption = CouponRedemptionEntity.builder()
                    .id(300L)
                    .redemptionKey("RED-OTHER-TENANT")
                    .couponId(10L)
                    .status(RedemptionStatus.RESERVED)
                    .billingAccountId(999L)
                    .userId(888L) // Different user ID
                    .build();

            when(redemptionRepository.findByRedemptionKey("RED-OTHER-TENANT"))
                    .thenReturn(Optional.of(otherTenantRedemption));
            when(userRepository.findByEmail("subscriber@example.com")).thenReturn(Optional.of(testUser));

            assertThrows(TenantAccessViolationException.class, () ->
                    couponService.releaseCouponReservation("RED-OTHER-TENANT", "Malicious attempt", userAuth));
        }

        @Test
        @DisplayName("Customer redemption history query returns only the authenticated customer's records")
        void tenantIsolatedCustomerRedemptionHistory() {
            when(billingAccountRepository.findByUserEmail("subscriber@example.com"))
                    .thenReturn(Optional.of(userAccount));

            CouponRedemptionEntity myRedemption = CouponRedemptionEntity.builder()
                    .id(1L)
                    .redemptionKey("RED-MY-001")
                    .couponCode("SAVE20")
                    .billingAccountId(500L)
                    .status(RedemptionStatus.APPLIED)
                    .originalAmount(new BigDecimal("2000.00"))
                    .discountAmount(new BigDecimal("400.00"))
                    .finalAmount(new BigDecimal("1600.00"))
                    .currency("INR")
                    .build();

            when(redemptionRepository.findAllByBillingAccountIdOrderByCreatedAtDesc(500L))
                    .thenReturn(List.of(myRedemption));

            List<CouponRedemptionDto> result = couponService.getCustomerRedemptions(userAuth);

            assertNotNull(result);
            assertEquals(1, result.size());
            assertEquals("RED-MY-001", result.get(0).getRedemptionKey());
            verify(redemptionRepository, times(1)).findAllByBillingAccountIdOrderByCreatedAtDesc(500L);
        }
    }

    // =========================================================================
    // 6. SUPERADMIN LIFECYCLE TESTS
    // =========================================================================
    @Nested
    @DisplayName("6. SuperAdmin Coupon Lifecycle & Management Tests")
    class SuperAdminLifecycleTests {

        @Test
        @DisplayName("Should create draft coupon successfully")
        void createDraftCouponSuccess() {
            CreateCouponRequest request = CreateCouponRequest.builder()
                    .code("FESTIVE25")
                    .name("Festive Season Discount")
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("25.00"))
                    .currency("INR")
                    .minPurchaseAmount(BigDecimal.ZERO)
                    .duration(CouponDuration.ONCE)
                    .build();

            when(couponRepository.existsByCodeIgnoreCase("FESTIVE25")).thenReturn(false);
            when(couponRepository.save(any(CouponEntity.class))).thenAnswer(inv -> {
                CouponEntity entity = inv.getArgument(0);
                entity.setId(50L);
                return entity;
            });

            CouponDto created = couponService.createCoupon(request, "superadmin@hyrrapp.com");

            assertNotNull(created);
            assertEquals("FESTIVE25", created.getCode());
            assertEquals(CouponStatus.DRAFT, created.getStatus());
            verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Should publish validated coupon and transition status to PUBLISHED")
        void publishCouponSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(50L)
                    .code("FESTIVE25")
                    .name("Festive Discount")
                    .status(CouponStatus.DRAFT)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("25.00"))
                    .currency("INR")
                    .build();

            when(couponRepository.findById(50L)).thenReturn(Optional.of(coupon));
            when(couponRepository.save(any(CouponEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CouponDto published = couponService.publishCoupon(50L, "superadmin@hyrrapp.com");

            assertEquals(CouponStatus.PUBLISHED, published.getStatus());
            verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Should disable active coupon and prevent future redemptions")
        void disableCouponSuccess() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(50L)
                    .code("FESTIVE25")
                    .status(CouponStatus.PUBLISHED)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("25.00"))
                    .build();

            when(couponRepository.findById(50L)).thenReturn(Optional.of(coupon));
            when(couponRepository.save(any(CouponEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            CouponDto disabled = couponService.disableCoupon(50L, "superadmin@hyrrapp.com");

            assertEquals(CouponStatus.DISABLED, disabled.getStatus());
        }

        @Test
        @DisplayName("Should permanently delete coupon when zero redemptions exist")
        void deleteCouponPermanentlyWhenZeroRedemptions() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(60L)
                    .code("UNUSED10")
                    .status(CouponStatus.DRAFT)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("10.00"))
                    .build();

            when(couponRepository.findById(60L)).thenReturn(Optional.of(coupon));
            when(redemptionRepository.findByCouponIdOrderByCreatedAtDesc(60L)).thenReturn(List.of());

            couponService.deleteCoupon(60L, "superadmin@hyrrapp.com");

            verify(couponRepository, times(1)).delete(coupon);
            verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
        }

        @Test
        @DisplayName("Should soft-archive coupon to DISABLED when historical redemptions exist")
        void deleteCouponSoftArchiveWhenRedemptionsExist() {
            CouponEntity coupon = CouponEntity.builder()
                    .id(61L)
                    .code("USED50")
                    .status(CouponStatus.PUBLISHED)
                    .discountType(DiscountType.PERCENTAGE)
                    .discountValue(new BigDecimal("50.00"))
                    .build();

            CouponRedemptionEntity pastRedemption = CouponRedemptionEntity.builder()
                    .id(1L)
                    .couponId(coupon.getId())
                    .couponCode(coupon.getCode())
                    .status(RedemptionStatus.APPLIED)
                    .build();

            when(couponRepository.findById(61L)).thenReturn(Optional.of(coupon));
            when(redemptionRepository.findByCouponIdOrderByCreatedAtDesc(61L)).thenReturn(List.of(pastRedemption));
            when(couponRepository.save(any(CouponEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            couponService.deleteCoupon(61L, "superadmin@hyrrapp.com");

            verify(couponRepository, never()).delete(any(CouponEntity.class));
            assertEquals(CouponStatus.DISABLED, coupon.getStatus());
            verify(couponRepository, times(1)).save(coupon);
            verify(auditLogRepository, times(1)).save(any(BillingAuditLogEntity.class));
        }
    }
}
