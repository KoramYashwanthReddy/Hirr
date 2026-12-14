package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.SubscriptionActivationException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.idempotency.IdempotencyOperationType;
import com.hyrrapp.modules.billing.idempotency.IdempotencyService;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationOutcome;
import com.hyrrapp.modules.billing.security.verification.PaymentVerificationSecurityException;
import com.hyrrapp.modules.billing.security.verification.SubscriptionActivationGuard;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.billing.service.SubscriptionLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 16: Subscription Activation & Entitlement Provisioning Engine Tests")
public class SubscriptionActivationAndEntitlementSecurityTest {

    @Mock
    private SubscriptionEntitlementRepository entitlementRepository;

    @Mock
    private EntitlementOverrideRepository overrideRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private AddonPurchaseRepository addonPurchaseRepository;

    @Mock
    private CreditLedgerRepository creditLedgerRepository;

    @Mock
    private SubscriptionActivationGuard subscriptionActivationGuard;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private SubscriptionLifecycleService lifecycleService;

    @Mock
    private SubscriptionTransitionPolicy transitionPolicy;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private Authentication auth;

    private EntitlementProvisioningServiceImpl provisioningService;
    private EntitlementEvaluationServiceImpl evaluationService;
    private SubscriptionActivationServiceImpl activationService;
    private EntitlementService legacyEntitlementService;

    private BillingAccountEntity testAccount;
    private SubscriptionPlanEntity testPlanPro;
    private PlanVersionEntity testPlanVersion;
    private PaymentTransactionEntity testTx;
    private SubscriptionEntity testSub;

    @BeforeEach
    void setUp() {
        provisioningService = new EntitlementProvisioningServiceImpl(
                entitlementRepository, subscriptionRepository, planRepository, planVersionRepository
        );

        evaluationService = new EntitlementEvaluationServiceImpl(
                entitlementRepository, overrideRepository, subscriptionRepository, planRepository,
                addonPurchaseRepository, transitionPolicy
        );

        activationService = new SubscriptionActivationServiceImpl(
                subscriptionRepository, planRepository, paymentTransactionRepository, billingAccountRepository,
                subscriptionActivationGuard, billingOwnershipGuard, lifecycleService, provisioningService
        );
        activationService.setIdempotencyService(idempotencyService);

        legacyEntitlementService = new EntitlementService(
                subscriptionRepository, planRepository, addonPurchaseRepository, creditLedgerRepository
        );
        legacyEntitlementService.setEntitlementEvaluationService(evaluationService);
        legacyEntitlementService.setEntitlementProvisioningService(provisioningService);

        // Standard Test Data
        testAccount = BillingAccountEntity.builder()
                .id(101L)
                .accountNumber("BA-101")
                .accountType(BillingAccountType.COMPANY)
                .companyId(202L)
                .status(BillingAccountStatus.ACTIVE)
                .build();

        testPlanPro = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("pro")
                .name("Career Pro")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("4999.00"))
                .currency("INR")
                .featureLimitsJson("{\"jobPostings\": 50, \"recruiterSeats\": 10, \"resumeExports\": 50}")
                .featuresJson("[\"CANDIDATE_SEARCH\", \"AI_MATCHING\", \"ADVANCED_ANALYTICS\", \"CUSTOM_BRANDING\"]")
                .status(PlanStatus.ACTIVE)
                .build();

        testPlanVersion = PlanVersionEntity.builder()
                .id(10L)
                .planId(1L)
                .planCode("pro")
                .versionNumber(2)
                .name("Career Pro v2")
                .featureLimitsJson("{\"jobPostings\": 75, \"recruiterSeats\": 15, \"resumeExports\": 100}")
                .featuresJson("[\"CANDIDATE_SEARCH\", \"AI_MATCHING\", \"ADVANCED_ANALYTICS\", \"CUSTOM_BRANDING\", \"API_ACCESS\"]")
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        testTx = PaymentTransactionEntity.builder()
                .id(501L)
                .transactionNo("TXN-501")
                .billingAccountId(101L)
                .customerId(202L)
                .customerType(PlanAudience.COMPANY)
                .planId(1L)
                .amount(new BigDecimal("4999.00"))
                .currency("INR")
                .provider(PaymentProviderType.RAZORPAY)
                .providerOrderId("order_rzp_501")
                .providerPaymentId("pay_rzp_501")
                .status(TransactionStatus.SUCCEEDED)
                .verificationOutcome(PaymentVerificationOutcome.VERIFIED_SUCCESS.name())
                .verificationMethod("HMAC_SHA256")
                .build();

        testSub = SubscriptionEntity.builder()
                .id(801L)
                .billingAccountId(101L)
                .companyId(202L)
                .planId(1L)
                .planVersionId(10L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.MONTHLY)
                .startDate(LocalDateTime.now().minusDays(5))
                .renewalDate(LocalDateTime.now().plusDays(25))
                .nextBillingDate(LocalDateTime.now().plusDays(25))
                .build();

        when(billingAccountRepository.findById(101L)).thenReturn(Optional.of(testAccount));
        when(paymentTransactionRepository.findById(501L)).thenReturn(Optional.of(testTx));
        when(planRepository.findById(1L)).thenReturn(Optional.of(testPlanPro));
        when(planVersionRepository.findById(10L)).thenReturn(Optional.of(testPlanVersion));
        when(subscriptionRepository.findById(801L)).thenReturn(Optional.of(testSub));
        when(subscriptionRepository.findActiveByBillingAccountId(101L)).thenReturn(Optional.of(testSub));

        when(subscriptionRepository.save(any(SubscriptionEntity.class))).thenAnswer(inv -> {
            SubscriptionEntity s = inv.getArgument(0);
            if (s.getId() == null) s.setId(801L);
            return s;
        });

        when(entitlementRepository.save(any(SubscriptionEntitlementEntity.class))).thenAnswer(inv -> {
            SubscriptionEntitlementEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(new Random().nextLong(1000L, 9999L));
            return e;
        });

        when(overrideRepository.save(any(EntitlementOverrideEntity.class))).thenAnswer(inv -> {
            EntitlementOverrideEntity o = inv.getArgument(0);
            if (o.getId() == null) o.setId(new Random().nextLong(1000L, 9999L));
            return o;
        });

        when(transitionPolicy.isEntitled(any(SubscriptionStatus.class))).thenAnswer(inv -> {
            SubscriptionStatus s = inv.getArgument(0);
            return s == SubscriptionStatus.ACTIVE || s == SubscriptionStatus.TRIALING || s == SubscriptionStatus.CANCEL_SCHEDULED || s == SubscriptionStatus.IN_GRACE_PERIOD;
        });
    }

    // =========================================================================
    // Nested 1: Activation Prerequisites & Payment Security Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Activation Prerequisites & Payment Security Tests")
    class ActivationSecurityTests {

        @Test
        @DisplayName("Verified payment authoritatively activates subscription and provisions entitlements")
        void testVerifiedPaymentActivatesSubscriptionAndProvisionsEntitlements() {
            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(101L)
                    .planId(1L)
                    .planVersionId(10L)
                    .paymentTransactionId(501L)
                    .authoritativeAmount(new BigDecimal("4999.00"))
                    .authoritativeCurrency("INR")
                    .checkoutReference("CHK-REF-001")
                    .actorEmail("owner@company.com")
                    .build();

            SubscriptionActivationResult result = activationService.activateSubscription(cmd, auth);

            assertNotNull(result);
            assertTrue(result.isActivated());
            assertEquals(101L, result.getBillingAccountId());
            verify(subscriptionActivationGuard, times(1)).assertPaymentVerifiedBeforeActivation(testTx);
            verify(subscriptionRepository, atLeastOnce()).save(any(SubscriptionEntity.class));
            verify(entitlementRepository, atLeastOnce()).save(any(SubscriptionEntitlementEntity.class));
            assertFalse(result.getProvisionedEntitlements().isEmpty());
        }

        @Test
        @DisplayName("Unverified payment transaction cannot activate subscription (fail-closed)")
        void testUnverifiedPaymentCannotActivateSubscriptionFailClosed() {
            testTx.setStatus(TransactionStatus.PENDING);
            testTx.setVerificationOutcome(null);

            doThrow(new PaymentVerificationSecurityException(PaymentVerificationOutcome.INVALID_SIGNATURE, "Lacks proof"))
                    .when(subscriptionActivationGuard).assertPaymentVerifiedBeforeActivation(testTx);

            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(101L)
                    .planId(1L)
                    .paymentTransactionId(501L)
                    .build();

            assertThrows(PaymentVerificationSecurityException.class, () -> activationService.activateSubscription(cmd, auth));
            verify(subscriptionRepository, never()).save(any(SubscriptionEntity.class));
        }

        @Test
        @DisplayName("Authoritative amount mismatch is strictly rejected")
        void testAuthoritativeAmountMismatchRejected() {
            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(101L)
                    .planId(1L)
                    .paymentTransactionId(501L)
                    .authoritativeAmount(new BigDecimal("999.00")) // Mismatched vs 4999.00
                    .authoritativeCurrency("INR")
                    .build();

            SubscriptionActivationException ex = assertThrows(
                    SubscriptionActivationException.class,
                    () -> activationService.activateSubscription(cmd, auth)
            );
            assertEquals("AMOUNT_MISMATCH", ex.getReasonCode());
        }

        @Test
        @DisplayName("Authoritative currency mismatch is strictly rejected")
        void testAuthoritativeCurrencyMismatchRejected() {
            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(101L)
                    .planId(1L)
                    .paymentTransactionId(501L)
                    .authoritativeAmount(new BigDecimal("4999.00"))
                    .authoritativeCurrency("USD") // Mismatched vs INR
                    .build();

            SubscriptionActivationException ex = assertThrows(
                    SubscriptionActivationException.class,
                    () -> activationService.activateSubscription(cmd, auth)
            );
            assertEquals("CURRENCY_MISMATCH", ex.getReasonCode());
        }

        @Test
        @DisplayName("Wrong billing account ID is strictly rejected")
        void testBillingAccountMismatchRejected() {
            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(999L) // Wrong account ID
                    .planId(1L)
                    .paymentTransactionId(501L)
                    .build();

            assertThrows(SubscriptionActivationException.class, () -> activationService.activateSubscription(cmd, auth));
        }

        @Test
        @DisplayName("Repeated activation on already active subscription returns existing result idempotently")
        void testRepeatedActivationReturnsExistingResultIdempotently() {
            when(idempotencyService.execute(eq("idem_key_act"), anyString(), anyLong(), any(IdempotencyOperationType.class), any(), any(), any()))
                    .thenAnswer(inv -> {
                        Supplier<?> action = inv.getArgument(6);
                        return action.get();
                    });

            SubscriptionActivationCommand cmd = SubscriptionActivationCommand.builder()
                    .billingAccountId(101L)
                    .subscriptionId(801L)
                    .planId(1L)
                    .planVersionId(10L)
                    .paymentTransactionId(501L)
                    .idempotencyKey("idem_key_act")
                    .build();

            SubscriptionActivationResult result1 = activationService.activateSubscription(cmd, auth);
            assertNotNull(result1);
            assertEquals(801L, result1.getSubscriptionId());
            assertEquals(SubscriptionStatus.ACTIVE, result1.getStatus());

            // Repeated call
            SubscriptionActivationResult result2 = activationService.activateSubscription(cmd, auth);
            assertNotNull(result2);
            assertEquals(801L, result2.getSubscriptionId());
            assertEquals(SubscriptionStatus.ACTIVE, result2.getStatus());
        }
    }

    // =========================================================================
    // Nested 2: Authoritative Plan Entitlement Derivation & Provisioning Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Authoritative Plan Entitlement Derivation & Provisioning Tests")
    class PlanEntitlementDerivationTests {

        @Test
        @DisplayName("Plan version produces exact authoritative entitlement specifications")
        void testPlanVersionEntitlementDerivation() {
            List<SubscriptionEntitlementEntity> provisioned = provisioningService.provisionForSubscription(testSub, "REF-001");

            assertNotNull(provisioned);
            assertTrue(provisioned.size() >= 8);

            // Verify specific derived limits from v2 (jobPostings=75, seats=15, exports=100)
            SubscriptionEntitlementEntity jobEnt = provisioned.stream()
                    .filter(e -> "JOB_POSTINGS".equals(e.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(75L, jobEnt.getNumericValue());
            assertEquals(EntitlementValueType.NUMERIC, jobEnt.getValueType());

            SubscriptionEntitlementEntity seatEnt = provisioned.stream()
                    .filter(e -> "RECRUITER_SEATS".equals(e.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(15L, seatEnt.getNumericValue());

            SubscriptionEntitlementEntity aiEnt = provisioned.stream()
                    .filter(e -> "AI_MATCHING".equals(e.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertTrue(aiEnt.getBooleanValue());
            assertEquals(EntitlementValueType.BOOLEAN, aiEnt.getValueType());

            SubscriptionEntitlementEntity apiEnt = provisioned.stream()
                    .filter(e -> "API_ACCESS".equals(e.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertTrue(apiEnt.getBooleanValue());
        }

        @Test
        @DisplayName("Missing featureLimitsJson safely falls back to standard tier defaults")
        void testFallbackToPlanTierDefaultsWhenJsonMissing() {
            SubscriptionPlanEntity emptyPlan = SubscriptionPlanEntity.builder()
                    .id(2L)
                    .code("starter")
                    .name("Starter")
                    .price(new BigDecimal("999.00"))
                    .featureLimitsJson(null)
                    .featuresJson(null)
                    .build();
            when(planRepository.findById(2L)).thenReturn(Optional.of(emptyPlan));

            SubscriptionEntity starterSub = SubscriptionEntity.builder()
                    .id(802L)
                    .billingAccountId(101L)
                    .planId(2L)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            List<SubscriptionEntitlementEntity> provisioned = provisioningService.provisionForSubscription(starterSub, "REF-002");
            assertNotNull(provisioned);

            SubscriptionEntitlementEntity jobEnt = provisioned.stream()
                    .filter(e -> "JOB_POSTINGS".equals(e.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(15L, jobEnt.getNumericValue()); // Starter tier default = 15
        }

        @Test
        @DisplayName("Repeated provisioning updates existing database records without duplicating rows")
        void testRepeatedProvisioningDoesNotDuplicateDatabaseRecords() {
            SubscriptionEntitlementEntity existingJobEnt = SubscriptionEntitlementEntity.builder()
                    .id(9991L)
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .planId(1L)
                    .featureCode("JOB_POSTINGS")
                    .source(EntitlementSource.PLAN)
                    .numericValue(50L)
                    .status(EntitlementStatus.ACTIVE)
                    .build();

            when(entitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(801L, "JOB_POSTINGS", EntitlementSource.PLAN))
                    .thenReturn(Optional.of(existingJobEnt));

            List<SubscriptionEntitlementEntity> result = provisioningService.provisionForSubscription(testSub, "RETRY-001");
            assertNotNull(result);

            // Existing job entitlement should have been updated in-place to v2's 75
            assertEquals(75L, existingJobEnt.getNumericValue());
            assertEquals(9991L, existingJobEnt.getId());
        }
    }

    // =========================================================================
    // Nested 3: Subscription Lifecycle Transitions & Entitlement State Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Subscription Lifecycle Transitions & Entitlement State Tests")
    class LifecycleTransitionTests {

        @Test
        @DisplayName("Renewal extends effective period of all active entitlements")
        void testRenewalExtendsEntitlementEffectivePeriod() {
            SubscriptionEntitlementEntity ent1 = SubscriptionEntitlementEntity.builder()
                    .id(1L).subscriptionId(801L).status(EntitlementStatus.ACTIVE)
                    .effectiveTo(LocalDateTime.now().plusDays(2))
                    .build();

            when(planRepository.findById(1L)).thenReturn(Optional.of(testPlanPro));
            when(entitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(
                    eq(801L), anyString(), eq(EntitlementSource.PLAN)))
                    .thenReturn(Optional.of(ent1));

            LocalDateTime newPeriodEnd = LocalDateTime.now().plusMonths(1);
            provisioningService.onSubscriptionRenewed(testSub, newPeriodEnd, "RENEWAL-CYCLE-2");

            assertEquals(newPeriodEnd, ent1.getEffectiveTo());
            assertEquals("RENEWAL-CYCLE-2", ent1.getProvisionedOperationRef());
            verify(entitlementRepository, atLeastOnce()).save(ent1);
        }

        @Test
        @DisplayName("Plan upgrade updates subscription plan ID and recalculates entitlements")
        void testUpgradeOrDowngradeRecalculatesEntitlementSet() {
            SubscriptionPlanEntity enterprisePlan = SubscriptionPlanEntity.builder()
                    .id(3L)
                    .code("enterprise")
                    .name("HirrApp Enterprise")
                    .price(new BigDecimal("14999.00"))
                    .featureLimitsJson("{\"jobPostings\": \"unlimited\", \"recruiterSeats\": \"unlimited\"}")
                    .build();
            when(planRepository.findById(3L)).thenReturn(Optional.of(enterprisePlan));

            provisioningService.onSubscriptionUpgradedOrDowngraded(testSub, 3L, null, "UPGRADE-001");

            assertEquals(3L, testSub.getPlanId());
            verify(entitlementRepository, atLeastOnce()).save(any(SubscriptionEntitlementEntity.class));
        }

        @Test
        @DisplayName("Immediate cancellation marks all entitlements as REVOKED")
        void testImmediateCancellationRevokesEntitlements() {
            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .id(1L).subscriptionId(801L).status(EntitlementStatus.ACTIVE).build();

            when(entitlementRepository.findBySubscriptionIdAndStatus(801L, EntitlementStatus.ACTIVE))
                    .thenReturn(List.of(ent));

            provisioningService.onSubscriptionCancelled(testSub, true);

            assertEquals(EntitlementStatus.REVOKED, ent.getStatus());
            verify(entitlementRepository, times(1)).save(ent);
        }

        @Test
        @DisplayName("Scheduled cancellation preserves entitlements until billing period end")
        void testScheduledCancellationPreservesEntitlementsUntilPeriodEnd() {
            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .id(1L).subscriptionId(801L).status(EntitlementStatus.ACTIVE)
                    .effectiveTo(testSub.getRenewalDate())
                    .build();

            when(entitlementRepository.findBySubscriptionIdAndStatus(801L, EntitlementStatus.ACTIVE))
                    .thenReturn(List.of(ent));

            provisioningService.onSubscriptionCancelled(testSub, false);

            assertEquals(EntitlementStatus.ACTIVE, ent.getStatus());
            verify(entitlementRepository, never()).save(ent);
        }

        @Test
        @DisplayName("Subscription expiration marks entitlements as EXPIRED")
        void testExpirationMarksEntitlementsExpired() {
            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .id(1L).subscriptionId(801L).status(EntitlementStatus.ACTIVE).build();

            when(entitlementRepository.findBySubscriptionIdAndStatus(801L, EntitlementStatus.ACTIVE))
                    .thenReturn(List.of(ent));

            provisioningService.onSubscriptionExpired(testSub);

            assertEquals(EntitlementStatus.EXPIRED, ent.getStatus());
            verify(entitlementRepository, times(1)).save(ent);
        }
    }

    // =========================================================================
    // Nested 4: Backend Feature Access & Quota Enforcement Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Backend Feature Access & Quota Enforcement Tests")
    class FeatureAccessAndQuotaTests {

        @Test
        @DisplayName("Permitted capability evaluation succeeds")
        void testPermittedFeatureAccessSucceeds() {
            SubscriptionEntitlementEntity aiEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .featureCode("AI_MATCHING")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(20))
                    .build();

            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("AI_MATCHING"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(List.of(aiEnt));

            assertTrue(evaluationService.hasCapability(101L, "AI_MATCHING"));
            assertDoesNotThrow(() -> evaluationService.enforceFeatureAccess(101L, "AI_MATCHING"));
        }

        @Test
        @DisplayName("Missing capability throws FeatureNotEntitledException")
        void testMissingFeatureAccessThrowsFeatureNotEntitledException() {
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("CUSTOM_INTEGRATION"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            assertFalse(evaluationService.hasCapability(101L, "CUSTOM_INTEGRATION"));
            FeatureNotEntitledException ex = assertThrows(
                    FeatureNotEntitledException.class,
                    () -> evaluationService.enforceFeatureAccess(101L, "CUSTOM_INTEGRATION")
            );
            assertEquals("CUSTOM_INTEGRATION", ex.getFeatureCode());
            assertEquals(101L, ex.getBillingAccountId());
        }

        @Test
        @DisplayName("Numeric quota enforcement throws UsageLimitExceededException when limit reached")
        void testNumericQuotaEnforcementThrowsWhenExceeded() {
            SubscriptionEntitlementEntity jobEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(25L)
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(20))
                    .build();

            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(List.of(jobEnt));

            assertEquals(25L, evaluationService.getNumericLimit(101L, "JOB_POSTINGS"));

            // Usage within limit
            assertDoesNotThrow(() -> evaluationService.enforceQuota(101L, "JOB_POSTINGS", 24L));

            // Usage at limit
            UsageLimitExceededException ex = assertThrows(
                    UsageLimitExceededException.class,
                    () -> evaluationService.enforceQuota(101L, "JOB_POSTINGS", 25L)
            );
            assertEquals(25, ex.getCurrentUsage());
            assertEquals(25, ex.getConfiguredLimit());
        }

        @Test
        @DisplayName("Unlimited quota tier permits arbitrarily high usage without throwing")
        void testUnlimitedQuotaPermitsArbitrarilyHighUsage() {
            SubscriptionEntitlementEntity jobEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.UNLIMITED)
                    .numericValue(-1L)
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(20))
                    .build();

            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(List.of(jobEnt));

            assertEquals(-1L, evaluationService.getNumericLimit(101L, "JOB_POSTINGS"));
            assertDoesNotThrow(() -> evaluationService.enforceQuota(101L, "JOB_POSTINGS", 999999L));
        }

        @Test
        @DisplayName("Expired entitlement returns false and throws FeatureNotEntitledException")
        void testExpiredEntitlementAccessDenied() {
            SubscriptionEntitlementEntity expiredEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .featureCode("RESUME_EXPORTS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(50L)
                    .status(EntitlementStatus.EXPIRED)
                    .effectiveFrom(LocalDateTime.now().minusDays(30))
                    .effectiveTo(LocalDateTime.now().minusDays(1)) // Expired yesterday
                    .build();

            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("RESUME_EXPORTS"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            assertFalse(evaluationService.hasCapability(101L, "RESUME_EXPORTS"));
            assertThrows(FeatureNotEntitledException.class, () -> evaluationService.enforceFeatureAccess(101L, "RESUME_EXPORTS"));
        }
    }

    // =========================================================================
    // Nested 5: Precedence, Overrides & Reconciliation Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Precedence, Overrides & Reconciliation Tests")
    class OverridesAndReconciliationTests {

        @Test
        @DisplayName("Active administrative override takes precedence over baseline plan limit")
        void testAdminOverridePrecedenceOverPlanBaseline() {
            SubscriptionEntitlementEntity baselineEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(801L)
                    .billingAccountId(101L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(15L) // Baseline = 15
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(20))
                    .build();

            EntitlementOverrideEntity override = EntitlementOverrideEntity.builder()
                    .billingAccountId(101L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(100L) // Override raised to 100
                    .reason("Enterprise contract amendment")
                    .grantedBy("admin@hyrrapp.com")
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(10))
                    .build();

            when(overrideRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(List.of(override));
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(101L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any(LocalDateTime.class)))
                    .thenReturn(List.of(baselineEnt));

            assertEquals(100L, evaluationService.getNumericLimit(101L, "JOB_POSTINGS"));
            assertDoesNotThrow(() -> evaluationService.enforceQuota(101L, "JOB_POSTINGS", 50L));
        }

        @Test
        @DisplayName("Revoking administrative override immediately restores baseline plan limit")
        void testRevokingOverrideRestoresPlanLimits() {
            EntitlementOverrideEntity override = EntitlementOverrideEntity.builder()
                    .id(55L)
                    .billingAccountId(101L)
                    .featureCode("JOB_POSTINGS")
                    .status(EntitlementStatus.ACTIVE)
                    .build();

            when(overrideRepository.findById(55L)).thenReturn(Optional.of(override));

            evaluationService.revokeOverride(55L, "admin@hyrrapp.com");

            assertEquals(EntitlementStatus.REVOKED, override.getStatus());
            verify(overrideRepository, times(1)).save(override);
        }

        @Test
        @DisplayName("Reconciliation scan identifies subscriptions with missing entitlements and re-provisions them")
        void testReconciliationScanDetectsAndRepairsMissingEntitlements() {
            when(subscriptionRepository.findByStatusAndIdGreaterThanOrderByIdAsc(
                    eq(SubscriptionStatus.ACTIVE), eq(0L), any()))
                    .thenReturn(List.of(testSub));
            when(subscriptionRepository.findByStatusAndIdGreaterThanOrderByIdAsc(
                    eq(SubscriptionStatus.ACTIVE), eq(801L), any()))
                    .thenReturn(Collections.emptyList());
            when(subscriptionRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(testSub));
            when(planRepository.findById(1L)).thenReturn(Optional.of(testPlanPro));

            when(entitlementRepository.findBySubscriptionIdAndStatus(801L, EntitlementStatus.ACTIVE))
                    .thenReturn(Collections.emptyList()); // Missing!

            EntitlementReconciliationReportDto report = provisioningService.reconcileAllActiveSubscriptions();

            assertNotNull(report);
            assertEquals(1, report.getTotalSubscriptionsScanned());
            assertEquals(1, report.getSubscriptionsWithDiscrepancies());
            assertTrue(report.getEntitlementsRepaired() > 0);
            verify(entitlementRepository, atLeastOnce()).save(any(SubscriptionEntitlementEntity.class));
        }
    }
}
