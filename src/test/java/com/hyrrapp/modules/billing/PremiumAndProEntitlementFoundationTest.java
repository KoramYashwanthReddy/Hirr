package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.AccountEntitlementsSummaryDto;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 31: Premium & Pro Entitlement Foundation Comprehensive Tests")
public class PremiumAndProEntitlementFoundationTest {

    @Mock private UserRepository userRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private PlanVersionRepository planVersionRepository;
    @Mock private SubscriptionEntitlementRepository entitlementRepository;
    @Mock private EntitlementOverrideRepository overrideRepository;
    @Mock private EntitlementDefinitionRepository definitionRepository;
    @Mock private EntitlementEvaluationAuditRepository auditRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingOwnershipGuard billingOwnershipGuard;
    @Mock private SubscriptionCacheService subscriptionCacheService;
    @Mock private SecurityContext securityContext;

    private SubscriptionTransitionPolicy transitionPolicy;
    private EntitlementEvaluationServiceImpl evaluationService;
    private EntitlementProvisioningServiceImpl provisioningService;
    private EntitlementSecurityEvaluator entitlementSecurityEvaluator;

    private User candidateUser;
    private User recruiterUser;
    private User superAdminUser;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccount;

    private SubscriptionPlanEntity candidateFreePlan;
    private SubscriptionPlanEntity candidateProPlan;
    private SubscriptionPlanEntity candidatePremiumPlan;

    private SubscriptionPlanEntity companyFreePlan;
    private SubscriptionPlanEntity companyProPlan;
    private SubscriptionPlanEntity companyEnterprisePlan;

    private Company testCompany;

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();

        evaluationService = new EntitlementEvaluationServiceImpl(
                entitlementRepository,
                overrideRepository,
                subscriptionRepository,
                planRepository,
                planVersionRepository,
                null,
                billingAccountRepository,
                transitionPolicy,
                billingOwnershipGuard,
                definitionRepository,
                auditRepository,
                companyMemberRepository
        );
        evaluationService.setSubscriptionCacheService(subscriptionCacheService);

        provisioningService = new EntitlementProvisioningServiceImpl(
                entitlementRepository,
                subscriptionRepository,
                planRepository,
                planVersionRepository,
                null
        );
        provisioningService.setSubscriptionCacheService(subscriptionCacheService);

        entitlementSecurityEvaluator = new EntitlementSecurityEvaluator(
                userRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                companyMemberRepository,
                evaluationService
        );

        // Candidate User
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@hyrrapp.com")
                .name("Alex Candidate")
                .role(Role.USER)
                .enabled(true)
                .build();

        // Recruiter User
        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .name("Rachel Recruiter")
                .role(Role.USER)
                .enabled(true)
                .build();

        // Super Admin User
        superAdminUser = User.builder()
                .id(999L)
                .email("superadmin@hyrrapp.com")
                .name("System Super Admin")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        testCompany = Company.builder()
                .id(500L)
                .name("Acme Corp")
                .build();

        candidateAccount = BillingAccountEntity.builder()
                .id(1001L)
                .accountNumber("BA-CAND-101")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(candidateUser.getId())
                .status(BillingAccountStatus.ACTIVE)
                .build();

        companyAccount = BillingAccountEntity.builder()
                .id(2001L)
                .accountNumber("BA-COMP-500")
                .accountType(BillingAccountType.COMPANY)
                .companyId(testCompany.getId())
                .status(BillingAccountStatus.ACTIVE)
                .build();

        // Plans
        candidateFreePlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .code("CANDIDATE_FREE")
                .name("Free Candidate")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(BigDecimal.ZERO)
                .build();

        candidateProPlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .code("CANDIDATE_PRO_MONTHLY")
                .name("Candidate Pro Monthly")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("1590.00"))
                .featureLimitsJson("{\"AI_RESUME_INSIGHTS\":true,\"UNLIMITED_RECRUITER_MESSAGING\":true,\"PROFILE_VIEW_INSIGHTS\":true,\"RESUME_PARSING\":true}")
                .build();

        candidatePremiumPlan = SubscriptionPlanEntity.builder()
                .id(3L)
                .code("CANDIDATE_PREMIUM_ANNUAL")
                .name("Candidate Premium Annual")
                .audience(PlanAudience.INDIVIDUAL_USER)
                .price(new BigDecimal("15264.00"))
                .featureLimitsJson("{\"AI_RESUME_INSIGHTS\":true,\"UNLIMITED_RECRUITER_MESSAGING\":true,\"PROFILE_VIEW_INSIGHTS\":true,\"RESUME_PARSING\":true,\"CAREER_COACH\":true,\"DIRECT_HIRING_MANAGER_INTRO\":true,\"PRIORITY_APPLICATION\":true}")
                .build();

        companyFreePlan = SubscriptionPlanEntity.builder()
                .id(10L)
                .code("COMPANY_FREE")
                .name("Company Starter")
                .audience(PlanAudience.COMPANY)
                .price(BigDecimal.ZERO)
                .build();

        companyProPlan = SubscriptionPlanEntity.builder()
                .id(11L)
                .code("PRO_MONTHLY")
                .name("Company Pro Monthly")
                .audience(PlanAudience.COMPANY)
                .price(new BigDecimal("4999.00"))
                .featureLimitsJson("{\"CANDIDATE_SEARCH\":true,\"AI_MATCHING\":true,\"CUSTOM_BRANDING\":true,\"ADVANCED_ANALYTICS\":true,\"JOB_POSTINGS\":50,\"RECRUITER_SEATS\":10,\"RESUME_EXPORTS\":50}")
                .build();

        companyEnterprisePlan = SubscriptionPlanEntity.builder()
                .id(12L)
                .code("ENTERPRISE_ANNUAL")
                .name("Company Enterprise Scale")
                .audience(PlanAudience.COMPANY)
                .price(new BigDecimal("29999.00"))
                .featureLimitsJson("{\"CANDIDATE_SEARCH\":true,\"AI_MATCHING\":true,\"API_ACCESS\":true,\"DEDICATED_SUPPORT\":true,\"JOB_POSTINGS\":-1,\"RECRUITER_SEATS\":-1,\"RESUME_EXPORTS\":-1}")
                .build();

        // Repository Stubbing
        when(userRepository.findByEmail("candidate@hyrrapp.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findByEmail("superadmin@hyrrapp.com")).thenReturn(Optional.of(superAdminUser));

        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(500L, BillingAccountType.COMPANY))
                .thenReturn(Optional.of(companyAccount));
        when(billingAccountRepository.findById(1001L)).thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findById(2001L)).thenReturn(Optional.of(companyAccount));

        when(planRepository.findById(1L)).thenReturn(Optional.of(candidateFreePlan));
        when(planRepository.findById(2L)).thenReturn(Optional.of(candidateProPlan));
        when(planRepository.findById(3L)).thenReturn(Optional.of(candidatePremiumPlan));
        when(planRepository.findById(10L)).thenReturn(Optional.of(companyFreePlan));
        when(planRepository.findById(11L)).thenReturn(Optional.of(companyProPlan));
        when(planRepository.findById(12L)).thenReturn(Optional.of(companyEnterprisePlan));

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(1L)
                .company(testCompany)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        when(companyMemberRepository.findByCompanyIdAndUserId(500L, 201L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.findByUserId(201L)).thenReturn(List.of(recruiterMember));
        when(companyMemberRepository.findByUserId(101L)).thenReturn(Collections.emptyList());

        // Cache Mock Stubs
        when(subscriptionCacheService.getEntitlement(anyLong(), anyString())).thenReturn(Optional.empty());
        when(subscriptionCacheService.getGeneration(any())).thenReturn(100L);

        // Security Context
        SecurityContextHolder.setContext(securityContext);
    }

    private void authenticateAs(User user) {
        Authentication auth = new UsernamePasswordAuthenticationToken(
                user.getEmail(), "password", List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );
        when(securityContext.getAuthentication()).thenReturn(auth);
        when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(user);
    }

    // =========================================================================
    // 1. FREE PLAN ACCESS TESTS (Candidate & Company)
    // =========================================================================
    @Nested
    @DisplayName("1. Free Plan Entitlements")
    class FreePlanTests {

        @Test
        @DisplayName("Candidate Free Plan has basic features but lacks Pro/Premium features")
        void testCandidateFreePlanEntitlements() {
            SubscriptionEntity freeSub = SubscriptionEntity.builder()
                    .id(101L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateFreePlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(freeSub));

            authenticateAs(candidateUser);

            // Free features allowed
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("BASIC_APPLICATIONS"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("PUBLIC_PROFILE"));

            // Pro / Premium features denied
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"));
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("CAREER_COACH"));
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("DIRECT_HIRING_MANAGER_INTRO"));
        }

        @Test
        @DisplayName("Company Free Plan has limited job postings and no AI matching or search")
        void testCompanyFreePlanEntitlements() {
            SubscriptionEntity freeCompSub = SubscriptionEntity.builder()
                    .id(201L)
                    .billingAccountId(companyAccount.getId())
                    .companyId(testCompany.getId())
                    .planId(companyFreePlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(companyAccount.getId())).thenReturn(Optional.of(freeCompSub));

            authenticateAs(recruiterUser);

            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "AI_MATCHING"));
            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "API_ACCESS"));

            assertEquals(5L, evaluationService.getNumericLimit(companyAccount.getId(), "JOB_POSTINGS"));
            assertEquals(1L, evaluationService.getNumericLimit(companyAccount.getId(), "RECRUITER_SEATS"));
            assertEquals(2L, evaluationService.getNumericLimit(companyAccount.getId(), "RESUME_EXPORTS"));
        }
    }

    // =========================================================================
    // 2. PRO PLAN ACCESS TESTS (Candidate & Company)
    // =========================================================================
    @Nested
    @DisplayName("2. Pro Plan Entitlements")
    class ProPlanTests {

        @Test
        @DisplayName("Candidate Pro Plan grants AI Resume Insights, Recruiter Messaging, and Profile View Insights")
        void testCandidateProPlanEntitlements() {
            SubscriptionEntity proSub = SubscriptionEntity.builder()
                    .id(102L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(proSub));

            authenticateAs(candidateUser);

            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("UNLIMITED_RECRUITER_MESSAGING"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("PROFILE_VIEW_INSIGHTS"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("RESUME_PARSING"));

            // Premium-only features still denied
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("CAREER_COACH"));
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("DIRECT_HIRING_MANAGER_INTRO"));
            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("PRIORITY_APPLICATION"));
        }

        @Test
        @DisplayName("Company Pro Plan grants candidate search, AI matching, branding and 50 job postings")
        void testCompanyProPlanEntitlements() {
            SubscriptionEntity compProSub = SubscriptionEntity.builder()
                    .id(202L)
                    .billingAccountId(companyAccount.getId())
                    .companyId(testCompany.getId())
                    .planId(companyProPlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(companyAccount.getId())).thenReturn(Optional.of(compProSub));

            authenticateAs(recruiterUser);

            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "AI_MATCHING"));
            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "CUSTOM_BRANDING"));
            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "ADVANCED_ANALYTICS"));

            // Enterprise-only features denied
            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "API_ACCESS"));
            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "DEDICATED_SUPPORT"));

            assertEquals(50L, evaluationService.getNumericLimit(companyAccount.getId(), "JOB_POSTINGS"));
            assertEquals(10L, evaluationService.getNumericLimit(companyAccount.getId(), "RECRUITER_SEATS"));
            assertEquals(50L, evaluationService.getNumericLimit(companyAccount.getId(), "RESUME_EXPORTS"));
        }
    }

    // =========================================================================
    // 3. PREMIUM / ENTERPRISE PLAN ACCESS TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Premium & Enterprise Plan Entitlements")
    class PremiumPlanTests {

        @Test
        @DisplayName("Candidate Premium Plan unlocks all Pro features plus Career Coach & Direct Introductions")
        void testCandidatePremiumPlanEntitlements() {
            SubscriptionEntity premSub = SubscriptionEntity.builder()
                    .id(103L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidatePremiumPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(premSub));

            authenticateAs(candidateUser);

            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("UNLIMITED_RECRUITER_MESSAGING"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("CAREER_COACH"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("DIRECT_HIRING_MANAGER_INTRO"));
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("PRIORITY_APPLICATION"));
        }

        @Test
        @DisplayName("Company Enterprise Plan unlocks unlimited job postings, API access, and dedicated support")
        void testCompanyEnterprisePlanEntitlements() {
            SubscriptionEntity entSub = SubscriptionEntity.builder()
                    .id(203L)
                    .billingAccountId(companyAccount.getId())
                    .companyId(testCompany.getId())
                    .planId(companyEnterprisePlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(companyAccount.getId())).thenReturn(Optional.of(entSub));

            authenticateAs(recruiterUser);

            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "API_ACCESS"));
            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "DEDICATED_SUPPORT"));
            assertTrue(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "AI_MATCHING"));

            assertEquals(-1L, evaluationService.getNumericLimit(companyAccount.getId(), "JOB_POSTINGS"));
            assertEquals(-1L, evaluationService.getNumericLimit(companyAccount.getId(), "RECRUITER_SEATS"));
            assertEquals(-1L, evaluationService.getNumericLimit(companyAccount.getId(), "RESUME_EXPORTS"));
        }
    }

    // =========================================================================
    // 4. INVALID, EXPIRED & PAST DUE SUBSCRIPTIONS
    // =========================================================================
    @Nested
    @DisplayName("4. Lifecycle State Restrictions")
    class LifecycleRestrictionTests {

        @Test
        @DisplayName("Expired or Cancelled subscriptions deny paid entitlements")
        void testExpiredSubscriptionDeniesAccess() {
            SubscriptionEntity expiredSub = SubscriptionEntity.builder()
                    .id(104L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.EXPIRED)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(expiredSub));

            authenticateAs(candidateUser);

            assertFalse(entitlementSecurityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"));
            assertThrows(FeatureNotEntitledException.class, () ->
                    entitlementSecurityEvaluator.enforceCandidateEntitlement("AI_RESUME_INSIGHTS"));
        }

        @Test
        @DisplayName("Past due subscriptions restrict access immediately")
        void testPastDueSubscriptionRestrictsAccess() {
            SubscriptionEntity pastDueSub = SubscriptionEntity.builder()
                    .id(204L)
                    .billingAccountId(companyAccount.getId())
                    .companyId(testCompany.getId())
                    .planId(companyProPlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.PAST_DUE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(companyAccount.getId())).thenReturn(Optional.of(pastDueSub));

            authenticateAs(recruiterUser);

            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
            assertThrows(FeatureNotEntitledException.class, () ->
                    entitlementSecurityEvaluator.enforceCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
        }

        @Test
        @DisplayName("Subscriptions in GRACE PERIOD continue to provide entitlements during dunning window")
        void testGracePeriodRetainsAccess() {
            SubscriptionEntity graceSub = SubscriptionEntity.builder()
                    .id(105L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.IN_GRACE_PERIOD)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(graceSub));

            authenticateAs(candidateUser);

            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"));
            assertDoesNotThrow(() -> entitlementSecurityEvaluator.enforceCandidateEntitlement("AI_RESUME_INSIGHTS"));
        }
    }

    // =========================================================================
    // 5. UPGRADE AND DOWNGRADE BEHAVIOR WITH CACHE INVALIDATION
    // =========================================================================
    @Nested
    @DisplayName("5. Upgrade, Downgrade & Cache Invalidation")
    class UpgradeDowngradeTests {

        @Test
        @DisplayName("Upgrading from Pro to Premium provisions new features and invalidates cache")
        void testSubscriptionUpgradeInvalidatesCache() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(106L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            when(entitlementRepository.findBySubscriptionIdAndFeatureCodeAndSource(anyLong(), anyString(), any()))
                    .thenReturn(Optional.empty());

            // Execute upgrade hook
            provisioningService.onSubscriptionUpgradedOrDowngraded(sub, candidatePremiumPlan.getId(), null, "UPGRADE_TEST");

            assertEquals(candidatePremiumPlan.getId(), sub.getPlanId());
            // Verify cache was invalidated for this account
            verify(subscriptionCacheService, atLeastOnce()).invalidateEntitlements(eq(candidateAccount.getId()), anyString(), anyString());
        }

        @Test
        @DisplayName("Cancelling subscription invalidates cache immediately")
        void testSubscriptionCancellationInvalidatesCache() {
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(107L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();

            when(entitlementRepository.findBySubscriptionIdAndStatus(eq(107L), eq(EntitlementStatus.ACTIVE)))
                    .thenReturn(Collections.emptyList());

            provisioningService.onSubscriptionCancelled(sub, true);

            verify(subscriptionCacheService, atLeastOnce()).invalidateEntitlements(eq(candidateAccount.getId()), anyString(), anyString());
        }
    }

    // =========================================================================
    // 6. USER VS COMPANY ENTITLEMENT SEPARATION & TENANT ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("6. User vs Company Isolation")
    class IsolationTests {

        @Test
        @DisplayName("Candidate personal subscription cannot be used to access company-only features")
        void testCandidateSubscriptionDoesNotGrantCompanyFeatures() {
            SubscriptionEntity premCandidateSub = SubscriptionEntity.builder()
                    .id(108L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidatePremiumPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(premCandidateSub));

            authenticateAs(candidateUser);

            // Candidate has Career Coach
            assertTrue(entitlementSecurityEvaluator.hasCandidateEntitlement("CAREER_COACH"));

            // But hasEntitlement for company features evaluates to false because user has no company membership
            assertFalse(entitlementSecurityEvaluator.hasEntitlement("JOB_POSTINGS"));
            assertFalse(entitlementSecurityEvaluator.hasEntitlement("AI_MATCHING"));
        }

        @Test
        @DisplayName("User cannot access company entitlements for a company they do not belong to (IDOR Defense)")
        void testCompanyIsolationBlocksNonMembers() {
            authenticateAs(candidateUser); // Candidate is not a member of Acme Corp (id=500)

            assertFalse(entitlementSecurityEvaluator.hasCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
            assertThrows(AccessDeniedException.class, () ->
                    entitlementSecurityEvaluator.enforceCompanyEntitlement(testCompany.getId(), "CANDIDATE_SEARCH"));
        }
    }

    // =========================================================================
    // 7. ADMINISTRATIVE PERMISSIONS & INDEPENDENT AUTHORIZATION
    // =========================================================================
    @Nested
    @DisplayName("7. Administrative Authority")
    class AdminAuthorityTests {

        @Test
        @DisplayName("Platform Super Admin independently authorized for all feature operations")
        void testSuperAdminBypass() {
            authenticateAs(superAdminUser);

            assertTrue(entitlementSecurityEvaluator.hasEntitlement("AI_RESUME_INSIGHTS"));
            assertTrue(entitlementSecurityEvaluator.hasEntitlement("CANDIDATE_SEARCH"));
            assertTrue(entitlementSecurityEvaluator.hasEntitlement("API_ACCESS"));

            assertDoesNotThrow(() -> entitlementSecurityEvaluator.enforceCandidateEntitlement("CAREER_COACH"));
            assertDoesNotThrow(() -> entitlementSecurityEvaluator.enforceCompanyEntitlement(testCompany.getId(), "API_ACCESS"));
        }
    }

    // =========================================================================
    // 8. USAGE QUOTA LIMIT ENFORCEMENT
    // =========================================================================
    @Nested
    @DisplayName("8. Quota Limits")
    class QuotaLimitTests {

        @Test
        @DisplayName("Quota enforcement throws UsageLimitExceededException when usage equals or exceeds limit")
        void testEnforceQuotaThrowsExceptionWhenExceeded() {
            SubscriptionEntity proSub = SubscriptionEntity.builder()
                    .id(205L)
                    .billingAccountId(companyAccount.getId())
                    .companyId(testCompany.getId())
                    .planId(companyProPlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(companyAccount.getId())).thenReturn(Optional.of(proSub));

            authenticateAs(recruiterUser);

            // Limit for JOB_POSTINGS under PRO_MONTHLY is 50
            assertDoesNotThrow(() -> evaluationService.enforceQuota(companyAccount.getId(), "JOB_POSTINGS", 49L));

            assertThrows(UsageLimitExceededException.class, () ->
                    evaluationService.enforceQuota(companyAccount.getId(), "JOB_POSTINGS", 50L));
            assertThrows(UsageLimitExceededException.class, () ->
                    evaluationService.enforceQuota(companyAccount.getId(), "JOB_POSTINGS", 51L));
        }
    }

    // =========================================================================
    // 9. AUTHORITATIVE ENTITLEMENT RESOLUTION SUMMARY
    // =========================================================================
    @Nested
    @DisplayName("9. Entitlement Resolution Summary (6 Core Questions)")
    class ResolutionSummaryTests {

        @Test
        @DisplayName("resolveEntitlements answers all 6 core questions for candidate")
        void testResolveCandidateSummary() {
            SubscriptionEntity proSub = SubscriptionEntity.builder()
                    .id(109L)
                    .billingAccountId(candidateAccount.getId())
                    .userId(candidateUser.getId())
                    .planId(candidateProPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findActiveByBillingAccountId(candidateAccount.getId())).thenReturn(Optional.of(proSub));

            authenticateAs(candidateUser);

            EntitlementResolutionSummaryDto summary = entitlementSecurityEvaluator
                    .resolveEntitlementsForCurrentPrincipal(null, PlanAudience.INDIVIDUAL_USER);

            assertNotNull(summary);
            assertEquals(candidateUser.getId(), summary.getUserId());
            assertEquals("CANDIDATE_PRO_MONTHLY", summary.getPlanCode());
            assertEquals(SubscriptionStatus.ACTIVE, summary.getSubscriptionStatus());
            assertTrue(summary.isEligibleForPaidFeatures());
            assertEquals("INDIVIDUAL", summary.getEntitlementScope());
            assertFalse(summary.isAdministrativeBypass());

            assertTrue(summary.getFeaturesIncluded().get("AI_RESUME_INSIGHTS"));
            assertTrue(summary.getFeaturesIncluded().get("UNLIMITED_RECRUITER_MESSAGING"));
            assertFalse(summary.getFeaturesIncluded().get("CAREER_COACH"));
        }
    }
}
