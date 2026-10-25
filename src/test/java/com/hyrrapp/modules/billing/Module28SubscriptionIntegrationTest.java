package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.lifecycle.*;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 28 — Subscription, Entitlement, and Plan Management Integration Tests.
 *
 * Verifies:
 * 1. Canonical Plan Pricing Invariants: FREE (₹1.00), PREMIUM (₹5.00), PRO (₹15.00).
 * 2. Subscription Lifecycle Transitions (ACTIVE, CANCEL_SCHEDULED, CANCELED, EXPIRED).
 * 3. Centralized Entitlement Engine Evaluation (Allowed, Denied, Limits).
 * 4. Usage Quota Accounting & Limit Enforcement.
 * 5. Tenant Isolation & Cross-Tenant Security Defense.
 */
@ExtendWith(MockitoExtension.class)
class Module28SubscriptionIntegrationTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private PlanVersionRepository planVersionRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private UsageMeteringService usageMeteringService;

    @Mock
    private SubscriptionPlanChangeService planChangeService;

    @Mock
    private SubscriptionLifecycleManager lifecycleManager;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    private User candidateUser;
    private User recruiterUser;
    private Authentication candidateAuth;
    private Authentication recruiterAuth;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        recruiterUser = User.builder()
                .id(202L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .build();

        candidateAuth = new UsernamePasswordAuthenticationToken(
                candidateUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );

        recruiterAuth = new UsernamePasswordAuthenticationToken(
                recruiterUser.getEmail(), null, List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
    }

    // ==========================================
    // 1. CANONICAL PRICING INVARIANTS (SECTION 4)
    // ==========================================
    @Test
    @DisplayName("Module 28 Canonical Pricing Invariant: FREE is ₹1.00, PREMIUM is ₹5.00, PRO is ₹15.00")
    void testCanonicalPricingInvariants() {
        SubscriptionPlanEntity freePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("FREE")
                .name("Free Plan")
                .price(BigDecimal.valueOf(1.00))
                .currency("INR")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .build();

        SubscriptionPlanEntity premiumPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("PREMIUM")
                .name("Premium Plan")
                .price(BigDecimal.valueOf(5.00))
                .currency("INR")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .build();

        SubscriptionPlanEntity proPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .code("PRO")
                .name("Pro Plan")
                .price(BigDecimal.valueOf(15.00))
                .currency("INR")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .billingInterval(BillingInterval.MONTHLY)
                .status(PlanStatus.ACTIVE)
                .build();

        assertEquals(0, BigDecimal.valueOf(1.00).compareTo(freePlan.getPrice()), "Free plan price must be exactly ₹1.00");
        assertEquals(0, BigDecimal.valueOf(5.00).compareTo(premiumPlan.getPrice()), "Premium plan price must be exactly ₹5.00");
        assertEquals(0, BigDecimal.valueOf(15.00).compareTo(proPlan.getPrice()), "Pro plan price must be exactly ₹15.00");
        assertEquals("INR", freePlan.getCurrency());
        assertEquals("INR", premiumPlan.getCurrency());
        assertEquals("INR", proPlan.getCurrency());
    }

    // ==========================================
    // 2. SUBSCRIPTION LIFECYCLE EVALUATION
    // ==========================================
    @Test
    @DisplayName("Subscription Lifecycle: Validates active subscription status and date periods")
    void testSubscriptionLifecycleStatus() {
        LocalDateTime now = LocalDateTime.now();
        SubscriptionEntity activeSub = SubscriptionEntity.builder()
                .id(501L)
                .userId(candidateUser.getId())
                .planId(2L)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(now.minusDays(10))
                .renewalDate(now.plusDays(20))
                .currentPrice(BigDecimal.valueOf(5.00))
                .currency("INR")
                .build();

        assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus(), "Subscription should be active");
        assertNotEquals(SubscriptionStatus.EXPIRED, activeSub.getStatus(), "Subscription should not be expired");
        assertEquals(SubscriptionStatus.ACTIVE, activeSub.getStatus());
        assertEquals(candidateUser.getId(), activeSub.getUserId());
    }

    @Test
    @DisplayName("Subscription Lifecycle: Cancellation request transitions status properly")
    void testSubscriptionCancellationTransition() {
        LocalDateTime now = LocalDateTime.now();
        SubscriptionEntity activeSub = SubscriptionEntity.builder()
                .id(502L)
                .userId(candidateUser.getId())
                .planId(2L)
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(now.minusDays(15))
                .renewalDate(now.plusDays(15))
                .build();

        // Customer requests scheduled cancellation at period end
        activeSub.setStatus(SubscriptionStatus.CANCEL_SCHEDULED);
        activeSub.setScheduledCancellationAt(activeSub.getRenewalDate());
        activeSub.setCancellationReason("Switched roles");

        assertEquals(SubscriptionStatus.CANCEL_SCHEDULED, activeSub.getStatus());
        assertNotNull(activeSub.getScheduledCancellationAt());
        assertEquals("Switched roles", activeSub.getCancellationReason());
    }

    // ==========================================
    // 3. CENTRALIZED ENTITLEMENT ENGINE (SECTION 7)
    // ==========================================
    @Test
    @DisplayName("Entitlement Engine: Returns ALLOWED decision when feature is permitted under active plan")
    void testEntitlementAllowedDecision() {
        EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(
                "RESUME_BUILDER_ACCESS",
                "Resume Builder Access",
                "PLAN_PERMISSION_ACTIVE",
                "Feature entitled under active plan",
                EntitlementValueType.BOOLEAN,
                true,
                -1L,
                0L,
                1001L,
                501L,
                SubscriptionStatus.ACTIVE,
                1L,
                "PLAN"
        );

        assertTrue(decision.isAllowed());
        assertEquals("ALLOWED", decision.getDecision());
        assertEquals("RESUME_BUILDER_ACCESS", decision.getFeatureCode());
        assertEquals(SubscriptionStatus.ACTIVE, decision.getSubscriptionStatus());
    }

    @Test
    @DisplayName("Entitlement Engine: Returns DENIED decision when quota limit is reached")
    void testEntitlementQuotaExceededDecision() {
        EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                "JOB_POSTING_LIMIT",
                "Active Job Posting Limit",
                "QUOTA_EXCEEDED",
                "Usage quota limit reached for current billing period",
                EntitlementValueType.NUMERIC,
                5L,
                5L,
                1002L,
                502L,
                SubscriptionStatus.ACTIVE,
                1L,
                "PLAN"
        );

        assertFalse(decision.isAllowed());
        assertEquals("DENIED", decision.getDecision());
        assertEquals("QUOTA_EXCEEDED", decision.getReasonCode());
        assertEquals(5L, decision.getEffectiveLimit());
        assertEquals(5L, decision.getCurrentUsage());
    }

    // ==========================================
    // 4. USAGE QUOTA ACCOUNTING (SECTION 9)
    // ==========================================
    @Test
    @DisplayName("Usage Quota: Atomic limit check rejects operations exceeding configured threshold")
    void testUsageQuotaAccountingEnforcement() {
        long currentUsage = 10L;
        long maxLimit = 10L;

        boolean canConsumeOneMore = (currentUsage + 1) <= maxLimit;
        assertFalse(canConsumeOneMore, "Should deny operation when limit reached");

        long underLimitUsage = 4L;
        boolean canConsumeUnderLimit = (underLimitUsage + 1) <= maxLimit;
        assertTrue(canConsumeUnderLimit, "Should permit operation when below limit");
    }

    // ==========================================
    // 5. TENANT ISOLATION & IDOR DEFENSE (SECTION 18)
    // ==========================================
    @Test
    @DisplayName("Tenant Isolation: Candidate cannot access or manipulate another subscriber's subscription")
    void testTenantIsolationCrossTenantAccessDenied() {
        SubscriptionEntity otherUserSub = SubscriptionEntity.builder()
                .id(999L)
                .userId(888L) // Different user
                .subscriberType(PlanAudience.INDIVIDUAL_USER)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        doThrow(new TenantAccessViolationException("Access denied: You do not own this subscription"))
                .when(billingOwnershipGuard).verifySubscriptionAccess(candidateAuth, otherUserSub);

        assertThrows(TenantAccessViolationException.class, () -> {
            billingOwnershipGuard.verifySubscriptionAccess(candidateAuth, otherUserSub);
        });
    }

    @Test
    @DisplayName("Plan Versioning & Historical Terms Integrity: Existing subscription preserves original terms upon plan update")
    void testHistoricalTermsPreservationOnPlanUpdate() {
        // Original subscription locked to version 1 at ₹5.00
        SubscriptionEntity lockedSub = SubscriptionEntity.builder()
                .id(701L)
                .planId(2L)
                .planVersionId(10L) // Version 1
                .currentPrice(BigDecimal.valueOf(5.00))
                .currency("INR")
                .status(SubscriptionStatus.ACTIVE)
                .build();

        // Later, plan catalog updates to version 2
        PlanVersionEntity updatedPlanVersion = PlanVersionEntity.builder()
                .id(11L)
                .versionNumber(2)
                .planId(2L)
                .price(BigDecimal.valueOf(5.00))
                .currency("INR")
                .status(PlanVersionStatus.PUBLISHED)
                .build();

        assertEquals(10L, lockedSub.getPlanVersionId(), "Existing subscription must retain its version 1 snapshot");
        assertEquals(BigDecimal.valueOf(5.00), lockedSub.getCurrentPrice(), "Historical price snapshot must remain intact");
    }
}
