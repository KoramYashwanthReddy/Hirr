package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.*;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 26: Centralized Subscription Entitlement Engine Security Tests")
public class SubscriptionEntitlementEngineSecurityTest {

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
    private AddonPurchaseRepository addonPurchaseRepository;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private EntitlementDefinitionRepository definitionRepository;

    @Mock
    private EntitlementEvaluationAuditRepository auditRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private Authentication auth;

    private SubscriptionTransitionPolicy transitionPolicy;
    private EntitlementEvaluationServiceImpl evaluationService;

    private User companyOwnerUser;
    private User companyMemberUser;
    private User outsiderUser;
    private User superAdminUser;

    private Company testCompanyA;
    private BillingAccountEntity companyAccountA;
    private BillingAccountEntity companyAccountB;
    private BillingAccountEntity individualAccountUser;

    private SubscriptionPlanEntity proPlan;
    private SubscriptionEntity activeSub;

    @BeforeEach
    void setUp() {
        transitionPolicy = new SubscriptionTransitionPolicy();

        evaluationService = new EntitlementEvaluationServiceImpl(
                entitlementRepository,
                overrideRepository,
                subscriptionRepository,
                planRepository,
                planVersionRepository,
                addonPurchaseRepository,
                billingAccountRepository,
                transitionPolicy,
                billingOwnershipGuard,
                definitionRepository,
                auditRepository,
                companyMemberRepository
        );

        companyOwnerUser = User.builder().id(101L).email("owner@companya.com").role(Role.USER).build();
        companyMemberUser = User.builder().id(102L).email("recruiter@companya.com").role(Role.USER).build();
        outsiderUser = User.builder().id(999L).email("hacker@other.com").role(Role.USER).build();
        superAdminUser = User.builder().id(1L).email("admin@hyrrapp.com").role(Role.SUPER_ADMIN).build();

        testCompanyA = Company.builder().id(10L).name("Company A").build();

        companyAccountA = BillingAccountEntity.builder()
                .id(501L)
                .accountNumber("BA-COMP-A-01")
                .accountType(BillingAccountType.COMPANY)
                .companyId(10L)
                .status(BillingAccountStatus.ACTIVE)
                .build();

        companyAccountB = BillingAccountEntity.builder()
                .id(502L)
                .accountNumber("BA-COMP-B-02")
                .accountType(BillingAccountType.COMPANY)
                .companyId(20L)
                .status(BillingAccountStatus.ACTIVE)
                .build();

        individualAccountUser = BillingAccountEntity.builder()
                .id(601L)
                .accountNumber("BA-IND-101")
                .accountType(BillingAccountType.INDIVIDUAL)
                .userId(101L)
                .status(BillingAccountStatus.ACTIVE)
                .build();

        proPlan = SubscriptionPlanEntity.builder()
                .id(201L)
                .code("COMPANY_PRO")
                .name("Company Professional")
                .price(new BigDecimal("9999.00"))
                .build();

        activeSub = SubscriptionEntity.builder()
                .id(301L)
                .billingAccountId(501L)
                .companyId(10L)
                .planId(201L)
                .planVersionId(401L)
                .status(SubscriptionStatus.ACTIVE)
                .subscriberType(PlanAudience.COMPANY)
                .startDate(LocalDateTime.now().minusDays(10))
                .renewalDate(LocalDateTime.now().plusDays(20))
                .build();

        when(billingAccountRepository.findById(501L)).thenReturn(Optional.of(companyAccountA));
        when(billingAccountRepository.findById(502L)).thenReturn(Optional.of(companyAccountB));
        when(billingAccountRepository.findById(601L)).thenReturn(Optional.of(individualAccountUser));

        when(billingAccountRepository.findByCompanyIdAndAccountType(10L, BillingAccountType.COMPANY)).thenReturn(Optional.of(companyAccountA));
        when(billingAccountRepository.findByCompanyIdAndAccountType(20L, BillingAccountType.COMPANY)).thenReturn(Optional.of(companyAccountB));
        when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL)).thenReturn(Optional.of(individualAccountUser));

        when(subscriptionRepository.findActiveByBillingAccountId(501L)).thenReturn(Optional.of(activeSub));
        when(subscriptionRepository.findById(301L)).thenReturn(Optional.of(activeSub));
        when(planRepository.findById(201L)).thenReturn(Optional.of(proPlan));

        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("testuser@hyrrapp.com");

        // Company A memberships
        CompanyMember ownerMember = CompanyMember.builder()
                .id(1L)
                .company(testCompanyA)
                .user(companyOwnerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        CompanyMember recruiterMember = CompanyMember.builder()
                .id(2L)
                .company(testCompanyA)
                .user(companyMemberUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 101L)).thenReturn(Optional.of(ownerMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 102L)).thenReturn(Optional.of(recruiterMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(10L), eq(999L))).thenReturn(Optional.empty());
        when(companyMemberRepository.findByCompanyIdAndUserId(eq(20L), anyLong())).thenReturn(Optional.empty());

        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(ownerMember));
        when(companyMemberRepository.findByUserId(102L)).thenReturn(List.of(recruiterMember));
        when(companyMemberRepository.findByUserId(999L)).thenReturn(List.of());

        // Default mock definitions
        when(definitionRepository.findByFeatureCode("JOB_POSTINGS")).thenReturn(Optional.of(
                EntitlementDefinitionEntity.builder()
                        .featureCode("JOB_POSTINGS")
                        .featureName("Active Job Postings")
                        .valueType(EntitlementValueType.NUMERIC)
                        .defaultNumeric(5L)
                        .isActive(true)
                        .build()
        ));

        when(definitionRepository.findByFeatureCode("AI_MATCHING")).thenReturn(Optional.of(
                EntitlementDefinitionEntity.builder()
                        .featureCode("AI_MATCHING")
                        .featureName("AI Candidate Match Scoring")
                        .valueType(EntitlementValueType.BOOLEAN)
                        .defaultBoolean(false)
                        .isActive(true)
                        .build()
        ));

        when(definitionRepository.findByFeatureCode("API_ACCESS")).thenReturn(Optional.of(
                EntitlementDefinitionEntity.builder()
                        .featureCode("API_ACCESS")
                        .featureName("REST API & Webhooks Access")
                        .valueType(EntitlementValueType.BOOLEAN)
                        .defaultBoolean(false)
                        .isActive(true)
                        .build()
        ));
    }

    @Nested
    @DisplayName("Scenario A: Active Paid Subscription Plan Entitlements")
    class ActiveSubscriptionPlanEntitlementTests {

        @Test
        @DisplayName("Allows boolean feature included in plan")
        void testAllowsBooleanFeatureIncludedInPlan() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("AI_MATCHING")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("AI_MATCHING"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals("ENTITLED_BY_PLAN", decision.getReasonCode());
            assertTrue(decision.getEffectiveBoolean());
            assertEquals("PLAN", decision.getSource());
        }

        @Test
        @DisplayName("Allows numeric limit when current usage is below quota")
        void testAllowsNumericLimitWhenUsageBelowQuota() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(50L)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "JOB_POSTINGS", 20L, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals("ENTITLED_BY_PLAN", decision.getReasonCode());
            assertEquals(50L, decision.getEffectiveLimit());
            assertEquals(20L, decision.getCurrentUsage());
        }

        @Test
        @DisplayName("Allows unlimited quota features regardless of high usage count")
        void testAllowsUnlimitedQuota() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.UNLIMITED)
                    .numericValue(-1L)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "JOB_POSTINGS", 99999L, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals(-1L, decision.getEffectiveLimit());
        }
    }

    @Nested
    @DisplayName("Scenario B: Feature Not Included in Plan")
    class FeatureNotIncludedTests {

        @Test
        @DisplayName("Denies boolean feature not included in plan")
        void testDeniesFeatureNotIncludedInPlan() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("API_ACCESS")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(false)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("API_ACCESS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "API_ACCESS", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("PLAN_NOT_INCLUDED", decision.getReasonCode());
        }

        @Test
        @DisplayName("enforceFeatureAccess throws FeatureNotEntitledException when capability missing")
        void testEnforceFeatureAccessThrowsException() {
            when(entitlementRepository.findCurrentlyEffectiveByFeature(any(), eq("API_ACCESS"), any(), any()))
                    .thenReturn(List.of());

            assertThrows(FeatureNotEntitledException.class, () ->
                    evaluationService.enforceFeatureAccess(501L, "API_ACCESS")
            );
        }
    }

    @Nested
    @DisplayName("Scenario C: Quota Exceeded Enforcement")
    class QuotaExceededEnforcementTests {

        @Test
        @DisplayName("Denies numeric feature when current usage reaches quota limit")
        void testDeniesWhenUsageReachesLimit() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(50L)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "JOB_POSTINGS", 50L, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("QUOTA_EXCEEDED", decision.getReasonCode());
            assertEquals(50L, decision.getEffectiveLimit());
            assertEquals(50L, decision.getCurrentUsage());
        }

        @Test
        @DisplayName("enforceQuota throws UsageLimitExceededException when usage reaches limit")
        void testEnforceQuotaThrowsException() {
            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("JOB_POSTINGS")
                    .valueType(EntitlementValueType.NUMERIC)
                    .numericValue(50L)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("JOB_POSTINGS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(ent));

            assertThrows(UsageLimitExceededException.class, () ->
                    evaluationService.enforceQuota(501L, "JOB_POSTINGS", 50L)
            );
        }
    }

    @Nested
    @DisplayName("Scenario D: Administrative Overrides Precedence")
    class AdministrativeOverrideTests {

        @Test
        @DisplayName("Active override granting feature overrides plan exclusion")
        void testActiveOverrideTakesPrecedenceOverPlan() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            // Plan has API_ACCESS = false
            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("API_ACCESS")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(false)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("API_ACCESS"), any(), any()))
                    .thenReturn(List.of(ent));

            // Admin granted active override
            EntitlementOverrideEntity override = EntitlementOverrideEntity.builder()
                    .id(701L)
                    .billingAccountId(501L)
                    .featureCode("API_ACCESS")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .reason("Enterprise pilot trial")
                    .grantedBy("superadmin@hyrrapp.com")
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(1))
                    .effectiveTo(LocalDateTime.now().plusDays(14))
                    .build();
            when(overrideRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("API_ACCESS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(override));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "API_ACCESS", null, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals("ACTIVE_OVERRIDE_GRANTED", decision.getReasonCode());
            assertEquals("OVERRIDE", decision.getSource());
        }

        @Test
        @DisplayName("Expired override is ignored and falls back to normal plan evaluation")
        void testExpiredOverrideIgnored() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            // Override is expired in database
            EntitlementOverrideEntity expiredOverride = EntitlementOverrideEntity.builder()
                    .id(702L)
                    .billingAccountId(501L)
                    .featureCode("API_ACCESS")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .reason("Expired trial")
                    .status(EntitlementStatus.ACTIVE)
                    .effectiveFrom(LocalDateTime.now().minusDays(10))
                    .effectiveTo(LocalDateTime.now().minusDays(1)) // Expired yesterday
                    .build();

            // When queried with effective date, repository returns empty (or isCurrentlyEffective returns false)
            when(overrideRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("API_ACCESS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(expiredOverride));

            SubscriptionEntitlementEntity planEnt = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("API_ACCESS")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(false)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("API_ACCESS"), eq(EntitlementStatus.ACTIVE), any()))
                    .thenReturn(List.of(planEnt));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "API_ACCESS", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("PLAN_NOT_INCLUDED", decision.getReasonCode());
        }
    }

    @Nested
    @DisplayName("Scenario E: Subscription Lifecycle States")
    class SubscriptionLifecycleTests {

        @Test
        @DisplayName("Permits access when subscription is in temporary payment IN_GRACE_PERIOD")
        void testAllowsAccessDuringGracePeriod() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);
            activeSub.setStatus(SubscriptionStatus.IN_GRACE_PERIOD);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("AI_MATCHING")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("AI_MATCHING"), any(), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
            assertEquals(SubscriptionStatus.IN_GRACE_PERIOD, decision.getSubscriptionStatus());
        }

        @Test
        @DisplayName("Denies access when subscription is EXPIRED")
        void testDeniesAccessWhenExpired() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);
            activeSub.setStatus(SubscriptionStatus.EXPIRED);

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("SUBSCRIPTION_EXPIRED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Denies access when subscription is PAST_DUE")
        void testDeniesAccessWhenPastDue() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);
            activeSub.setStatus(SubscriptionStatus.PAST_DUE);

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("SUBSCRIPTION_PAST_DUE", decision.getReasonCode());
        }

        @Test
        @DisplayName("Denies access when subscription is CANCELED")
        void testDeniesAccessWhenCanceled() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);
            activeSub.setStatus(SubscriptionStatus.CANCELED);

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("SUBSCRIPTION_CANCELED", decision.getReasonCode());
        }
    }

    @Nested
    @DisplayName("Scenario F: Tenant Isolation and IDOR Defenses")
    class TenantIsolationTests {

        @Test
        @DisplayName("Denies access when user from Company A attempts to evaluate Company B billing account")
        void testDeniesCrossCompanyBillingAccountAccess() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser); // member of Company A

            // Request for Company B's account (502L)
            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(502L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("TENANT_ACCESS_DENIED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Denies access when outsider user attempts to query Company A by companyId")
        void testDeniesOutsiderCompanyQuery() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(outsiderUser);

            // Outsider queries companyId 10L
            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(null, 10L, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("TENANT_ACCESS_DENIED", decision.getReasonCode());
        }

        @Test
        @DisplayName("Allows Super Admin universal diagnostic evaluation across any tenant")
        void testSuperAdminUniversalAccess() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(superAdminUser);

            SubscriptionEntitlementEntity ent = SubscriptionEntitlementEntity.builder()
                    .subscriptionId(301L)
                    .billingAccountId(501L)
                    .featureCode("AI_MATCHING")
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .status(EntitlementStatus.ACTIVE)
                    .build();
            when(entitlementRepository.findCurrentlyEffectiveByFeature(eq(501L), eq("AI_MATCHING"), any(), any()))
                    .thenReturn(List.of(ent));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertTrue(decision.isAllowed());
            assertEquals("ALLOWED", decision.getDecision());
        }
    }

    @Nested
    @DisplayName("Scenario G: Platform-Level Feature Policy")
    class PlatformFeaturePolicyTests {

        @Test
        @DisplayName("Denies feature when platform definition has isActive = false")
        void testFeatureDisabledByPlatform() {
            when(billingOwnershipGuard.resolvePrincipal(auth)).thenReturn(companyMemberUser);

            when(definitionRepository.findByFeatureCode("AI_MATCHING")).thenReturn(Optional.of(
                    EntitlementDefinitionEntity.builder()
                            .featureCode("AI_MATCHING")
                            .featureName("AI Candidate Match Scoring")
                            .valueType(EntitlementValueType.BOOLEAN)
                            .isActive(false) // Disabled across platform
                            .build()
            ));

            EntitlementDecisionDto decision = evaluationService.evaluateForTenant(501L, null, "AI_MATCHING", null, auth);

            assertNotNull(decision);
            assertFalse(decision.isAllowed());
            assertEquals("DENIED", decision.getDecision());
            assertEquals("FEATURE_DISABLED_BY_PLATFORM", decision.getReasonCode());
        }
    }

    @Nested
    @DisplayName("Scenario H: Entitlement Definition Catalog Management")
    class CatalogManagementTests {

        @Test
        @DisplayName("Creates new entitlement definition in catalog")
        void testCreateEntitlementDefinition() {
            CreateEntitlementDefinitionRequest req = CreateEntitlementDefinitionRequest.builder()
                    .featureCode("RESUME_PARSING")
                    .featureName("Automated Resume Parsing")
                    .description("Parses uploaded PDF resumes")
                    .category(EntitlementCategory.CANDIDATE_SOURCING)
                    .valueType(EntitlementValueType.BOOLEAN)
                    .defaultBoolean(false)
                    .isActive(true)
                    .build();

            when(definitionRepository.findByFeatureCode("RESUME_PARSING")).thenReturn(Optional.empty());
            when(definitionRepository.save(any())).thenAnswer(inv -> {
                EntitlementDefinitionEntity e = inv.getArgument(0);
                e.setId(88L);
                return e;
            });

            EntitlementDefinitionDto result = evaluationService.createOrUpdateDefinition(req, "admin@hyrrapp.com");

            assertNotNull(result);
            assertEquals("RESUME_PARSING", result.getFeatureCode());
            assertEquals(EntitlementCategory.CANDIDATE_SOURCING, result.getCategory());
            verify(definitionRepository).save(any());
        }
    }
}
