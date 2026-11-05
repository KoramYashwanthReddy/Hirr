package com.hyrrapp.modules.billing.policy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.policy.controller.SubscriptionPolicyController;
import com.hyrrapp.modules.billing.policy.dto.*;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideAuditEntity;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideEntity;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import com.hyrrapp.modules.billing.policy.repository.CompanyPolicyOverrideAuditRepository;
import com.hyrrapp.modules.billing.policy.repository.CompanyPolicyOverrideRepository;
import com.hyrrapp.modules.billing.policy.service.impl.SubscriptionAwarePolicyServiceImpl;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Module 30: Subscription-Aware Notification & Recommendation Policies,
 * Company Overrides & Feature Eligibility.
 * Comprehensive 22-Case Verification Test Suite.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module30SubscriptionPolicyTest {

    @Mock
    private RecruitmentEntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private CompanyPolicyOverrideRepository overrideRepository;

    @Mock
    private CompanyPolicyOverrideAuditRepository auditRepository;

    @Mock
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    private ObjectMapper objectMapper;
    private SubscriptionAwarePolicyServiceImpl policyService;
    private SubscriptionPolicyController policyController;

    private static final Long TEST_COMPANY_ID = 2001L;
    private static final Long TEST_USER_ID = 501L;
    private static final Long OTHER_COMPANY_ID = 9999L;

    private User companyAdminUser;
    private User superAdminUser;
    private RecruitmentEntitlementEvaluationContractDto proPlanEvaluation;
    private RecruitmentEntitlementEvaluationContractDto expiredPlanEvaluation;
    private RecruitmentEntitlementEvaluationContractDto freePlanEvaluation;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();

        policyService = new SubscriptionAwarePolicyServiceImpl(
                entitlementEvaluationService,
                overrideRepository,
                auditRepository,
                notificationPreferenceRepository,
                objectMapper
        );
        org.springframework.test.util.ReflectionTestUtils.setField(policyService, "redisTemplate", redisTemplate);

        policyController = new SubscriptionPolicyController(
                policyService,
                companyMemberRepository
        );

        // Test User Fixtures
        companyAdminUser = new User();
        companyAdminUser.setId(TEST_USER_ID);
        companyAdminUser.setEmail("admin@enterprise.acme");
        companyAdminUser.setRole(Role.COMPANY_ADMIN);
        companyAdminUser.setEnabled(true);

        superAdminUser = new User();
        superAdminUser.setId(1L);
        superAdminUser.setEmail("superadmin@hyrrapp.internal");
        superAdminUser.setRole(Role.SUPER_ADMIN);
        superAdminUser.setEnabled(true);

        Company company = new Company();
        company.setId(TEST_COMPANY_ID);
        company.setName("Enterprise Acme Corp");

        CompanyMember membership = new CompanyMember();
        membership.setUser(companyAdminUser);
        membership.setCompany(company);
        membership.setRole(CompanyRole.COMPANY_ADMIN);
        membership.setStatus(CompanyMemberStatus.ACTIVE);

        when(companyMemberRepository.findByCompanyIdAndUserId(TEST_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Optional.of(membership));
        when(companyMemberRepository.findByCompanyIdAndUserId(OTHER_COMPANY_ID, TEST_USER_ID))
                .thenReturn(Optional.empty());

        // Entitlement Plan Fixtures
        Map<String, FeatureEntitlementDetailDto> proEntitlements = new HashMap<>();
        proEntitlements.put("APPLICATION_PIPELINE", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("ADVANCED_SCREENING", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("INTERVIEW_SCHEDULING", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("INTERVIEW_EVALUATION_SCORECARDS", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("HIRING_DECISION_WORKFLOW", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("OFFER_MANAGEMENT", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        proEntitlements.put("CANDIDATE_RECRUITER_MESSAGING", FeatureEntitlementDetailDto.builder().enabled(true).type("numeric_limit").numericLimit(500L).build());
        proEntitlements.put("RECRUITMENT_ANALYTICS", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());

        proPlanEvaluation = RecruitmentEntitlementEvaluationContractDto.builder()
                .companyId(TEST_COMPANY_ID)
                .planId("COMPANY_PRO")
                .planVersion(1)
                .subscriptionStatus("ACTIVE")
                .isEntitled(true)
                .entitlements(proEntitlements)
                .build();

        expiredPlanEvaluation = RecruitmentEntitlementEvaluationContractDto.builder()
                .companyId(TEST_COMPANY_ID)
                .planId("COMPANY_PRO")
                .planVersion(1)
                .subscriptionStatus("EXPIRED")
                .isEntitled(false)
                .entitlements(proEntitlements)
                .build();

        Map<String, FeatureEntitlementDetailDto> freeEntitlements = new HashMap<>();
        freeEntitlements.put("APPLICATION_PIPELINE", FeatureEntitlementDetailDto.builder().enabled(true).type("boolean").build());
        freeEntitlements.put("ADVANCED_SCREENING", FeatureEntitlementDetailDto.builder().enabled(false).type("boolean").build());
        freeEntitlements.put("INTERVIEW_SCHEDULING", FeatureEntitlementDetailDto.builder().enabled(false).type("boolean").build());
        freeEntitlements.put("OFFER_MANAGEMENT", FeatureEntitlementDetailDto.builder().enabled(false).type("boolean").build());
        freeEntitlements.put("RECRUITMENT_ANALYTICS", FeatureEntitlementDetailDto.builder().enabled(false).type("boolean").build());

        freePlanEvaluation = RecruitmentEntitlementEvaluationContractDto.builder()
                .companyId(TEST_COMPANY_ID)
                .planId("FREE")
                .planVersion(1)
                .subscriptionStatus("ACTIVE")
                .isEntitled(true)
                .entitlements(freeEntitlements)
                .build();

        when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(proPlanEvaluation);
    }

    // =========================================================================
    // 1. Subscription-Aware Notification Policies
    // =========================================================================
    @Nested
    @DisplayName("1. Subscription-Aware Notification Policies")
    class NotificationPolicyTests {

        @Test
        @DisplayName("Case 1: Essential notifications are ALWAYS permitted regardless of subscription status")
        void case01_essentialNotification_alwaysPermitted_regardlessOfSubscription() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(expiredPlanEvaluation);

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "EMAIL_VERIFICATION_COMPLETED", null, "corr-01"
            );

            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getSubscriptionStatus()).isEqualTo("EXEMPT");
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.PERMITTED);
        }

        @Test
        @DisplayName("Case 2: Recruitment notification permitted when subscription is active and feature is entitled")
        void case02_recruitmentNotification_permitted_whenSubscriptionActiveAndEntitled() {
            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "INTERVIEW_REMINDER", null, "corr-02"
            );

            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getFeatureKey()).isEqualTo("INTERVIEW_SCHEDULING");
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.PERMITTED);
        }

        @Test
        @DisplayName("Case 3: Recruitment notification denied when subscription is expired")
        void case03_recruitmentNotification_denied_whenSubscriptionExpired() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(expiredPlanEvaluation);

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "OFFER_DELIVERED", null, "corr-03"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE);
            assertThat(result.getReasonCode()).isEqualTo("SUBSCRIPTION_INACTIVE");
        }

        @Test
        @DisplayName("Case 4: Recruitment notification denied when feature is not included in plan")
        void case04_recruitmentNotification_denied_whenFeatureNotInPlan() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(freePlanEvaluation);

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "HIRING_DECISION_APPROVED", null, "corr-04"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED);
            assertThat(result.getReasonCode()).isEqualTo("FEATURE_NOT_ENTITLED");
        }

        @Test
        @DisplayName("Case 5: Notification denied when recipient user opted out of all notifications")
        void case05_notification_denied_whenUserConsentOptOut() {
            NotificationPreference optOutPref = NotificationPreference.builder()
                    .enabled(false)
                    .build();
            when(notificationPreferenceRepository.findByUserId(TEST_USER_ID)).thenReturn(Optional.of(optOutPref));

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "APPLICATION_CREATED", TEST_USER_ID, "corr-05"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_USER_CONSENT);
            assertThat(result.getReasonCode()).isEqualTo("USER_CONSENT_OPT_OUT");
        }

        @Test
        @DisplayName("Case 6: Notification denied when recipient user disabled specific category")
        void case06_notification_denied_whenCategoryDisabledByUser() {
            NotificationPreference categoryPref = NotificationPreference.builder()
                    .enabled(true)
                    .interviewNotificationsEnabled(false)
                    .build();
            when(notificationPreferenceRepository.findByUserId(TEST_USER_ID)).thenReturn(Optional.of(categoryPref));

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "INTERVIEW_REMINDER", TEST_USER_ID, "corr-06"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_USER_CONSENT);
            assertThat(result.getReasonCode()).isEqualTo("NOTIFICATION_CATEGORY_DISABLED");
        }
    }

    // =========================================================================
    // 2. Subscription-Aware Recommendation Eligibility
    // =========================================================================
    @Nested
    @DisplayName("2. Subscription-Aware Recommendation Eligibility")
    class RecommendationPolicyTests {

        @Test
        @DisplayName("Case 7: Recommendation feature permitted when entitled in active Pro plan")
        void case07_recommendationFeature_permitted_whenEntitledInProPlan() {
            PolicyEvaluationResult result = policyService.evaluateRecommendationEligibility(
                    TEST_COMPANY_ID, "RECRUITMENT_ANALYTICS", TEST_USER_ID, "corr-07"
            );

            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.PERMITTED);
            assertThat(result.getPlanCode()).isEqualTo("COMPANY_PRO");
        }

        @Test
        @DisplayName("Case 8: Recommendation feature denied when not included in plan")
        void case08_recommendationFeature_denied_whenNotInPlan() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(freePlanEvaluation);

            PolicyEvaluationResult result = policyService.evaluateRecommendationEligibility(
                    TEST_COMPANY_ID, "ADVANCED_SCREENING", TEST_USER_ID, "corr-08"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED);
            assertThat(result.getReasonCode()).isEqualTo("FEATURE_NOT_ENTITLED");
        }

        @Test
        @DisplayName("Case 9: Recommendation feature denied when subscription is past-due or expired")
        void case09_recommendationFeature_denied_whenSubscriptionPastDue() {
            RecruitmentEntitlementEvaluationContractDto pastDue = RecruitmentEntitlementEvaluationContractDto.builder()
                    .companyId(TEST_COMPANY_ID)
                    .planId("COMPANY_PRO")
                    .subscriptionStatus("PAST_DUE")
                    .isEntitled(false)
                    .build();
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(pastDue);

            PolicyEvaluationResult result = policyService.evaluateRecommendationEligibility(
                    TEST_COMPANY_ID, "RECRUITMENT_ANALYTICS", TEST_USER_ID, "corr-09"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE);
        }
    }

    // =========================================================================
    // 3. Company Policy Overrides & Strict Precedence Model
    // =========================================================================
    @Nested
    @DisplayName("3. Company Policy Overrides & Strict Precedence Model")
    class CompanyOverrideTests {

        @Test
        @DisplayName("Case 10: Company policy override can successfully disable an entitled feature")
        void case10_companyOverride_canDisableEntitledFeature() {
            CompanyPolicyOverrideEntity override = CompanyPolicyOverrideEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("CANDIDATE_RECRUITER_MESSAGING")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .enabled(false)
                    .version(1)
                    .build();

            when(overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    TEST_COMPANY_ID, "CANDIDATE_RECRUITER_MESSAGING", PolicyCategory.FEATURE_AVAILABILITY
            )).thenReturn(Optional.of(override));

            PolicyEvaluationRequest req = PolicyEvaluationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("CANDIDATE_RECRUITER_MESSAGING")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .build();

            PolicyEvaluationResult result = policyService.evaluatePolicy(req);

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE);
            assertThat(result.getReasonCode()).isEqualTo("COMPANY_POLICY_DISABLED");
        }

        @Test
        @DisplayName("Case 11: Company override CANNOT grant an unentitled feature (fails closed with AccessDeniedException)")
        void case11_companyOverride_cannotGrantUnentitledFeature_throwsAccessDenied() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(freePlanEvaluation);

            CompanyPolicyOverrideRequest req = CompanyPolicyOverrideRequest.builder()
                    .featureKey("OFFER_MANAGEMENT")
                    .enabled(true)
                    .reason("Attempting to self-grant Pro feature")
                    .build();

            assertThatThrownBy(() -> policyService.setCompanyPolicyOverride(TEST_COMPANY_ID, req, "admin@acme.com", "corr-11"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Cannot enable company policy override for feature 'OFFER_MANAGEMENT'")
                    .hasMessageContaining("not entitled by your current subscription plan");

            verify(overrideRepository, never()).save(any());
        }

        @Test
        @DisplayName("Case 12: Precedence Engine strictly enforces canonical entitlement over DB override record")
        void case12_policyPrecedence_canonicalPlanEntitlementOverridesCompanyOverride() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID)).thenReturn(freePlanEvaluation);

            // Synthetic rogue DB record claiming enabled=true for unentitled feature
            CompanyPolicyOverrideEntity rogueOverride = CompanyPolicyOverrideEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("OFFER_MANAGEMENT")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .enabled(true)
                    .build();

            when(overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    TEST_COMPANY_ID, "OFFER_MANAGEMENT", PolicyCategory.FEATURE_AVAILABILITY
            )).thenReturn(Optional.of(rogueOverride));

            PolicyEvaluationRequest req = PolicyEvaluationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("OFFER_MANAGEMENT")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .build();

            PolicyEvaluationResult result = policyService.evaluatePolicy(req);

            // Tier 2 evaluates first: denied despite rogue override record!
            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED);
        }

        @Test
        @DisplayName("Case 13: Precedence Engine enforces user consent over company enablement")
        void case13_policyPrecedence_userConsentOverridesCompanyEnablement() {
            NotificationPreference optOutPref = NotificationPreference.builder()
                    .enabled(false)
                    .build();
            when(notificationPreferenceRepository.findByUserId(TEST_USER_ID)).thenReturn(Optional.of(optOutPref));

            PolicyEvaluationResult result = policyService.evaluateNotificationEligibility(
                    TEST_COMPANY_ID, "APPLICATION_CREATED", TEST_USER_ID, "corr-13"
            );

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_USER_CONSENT);
        }
    }

    // =========================================================================
    // 4. Summary Dashboard, Auditing & Cache Invalidation
    // =========================================================================
    @Nested
    @DisplayName("4. Summary Dashboard, Auditing & Cache Invalidation")
    class OperationalTests {

        @Test
        @DisplayName("Case 14: Company eligibility summary aggregates all 8 canonical features and overrides")
        void case14_companyEligibilitySummary_aggregatesAllFeaturesAndOverrides() {
            CompanyPolicyOverrideEntity disabledMessaging = CompanyPolicyOverrideEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("CANDIDATE_RECRUITER_MESSAGING")
                    .policyCategory(PolicyCategory.COMPANY_POLICY)
                    .enabled(false)
                    .build();
            when(overrideRepository.findByCompanyId(TEST_COMPANY_ID)).thenReturn(List.of(disabledMessaging));

            CompanyEligibilitySummaryDto summary = policyService.getCompanyEligibilitySummary(TEST_COMPANY_ID, "corr-14");

            assertThat(summary.getCompanyId()).isEqualTo(TEST_COMPANY_ID);
            assertThat(summary.isSubscriptionActive()).isTrue();
            assertThat(summary.getFeatures()).hasSize(8);

            // APPLICATION_PIPELINE should be entitled and permitted
            assertThat(summary.getFeatures().get("APPLICATION_PIPELINE").isEffectiveAllowed()).isTrue();

            // CANDIDATE_RECRUITER_MESSAGING entitled in plan, but disabled by company policy
            FeatureEligibilityDetailDto messaging = summary.getFeatures().get("CANDIDATE_RECRUITER_MESSAGING");
            assertThat(messaging.isEntitledInPlan()).isTrue();
            assertThat(messaging.isEnabledByCompany()).isFalse();
            assertThat(messaging.isEffectiveAllowed()).isFalse();
            assertThat(messaging.getStatusReason()).isEqualTo("DISABLED_BY_COMPANY_POLICY");
        }

        @Test
        @DisplayName("Case 15: Removing company override reverts to plan default and creates audit entry")
        void case15_removeCompanyOverride_revertsToPlanDefault() {
            CompanyPolicyOverrideEntity override = CompanyPolicyOverrideEntity.builder()
                    .id(11L)
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("ADVANCED_SCREENING")
                    .policyCategory(PolicyCategory.COMPANY_POLICY)
                    .enabled(false)
                    .version(1)
                    .build();

            when(overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    TEST_COMPANY_ID, "ADVANCED_SCREENING", PolicyCategory.COMPANY_POLICY
            )).thenReturn(Optional.of(override));

            policyService.removeCompanyPolicyOverride(TEST_COMPANY_ID, "ADVANCED_SCREENING", PolicyCategory.COMPANY_POLICY, "admin@acme.com", "corr-15");

            verify(overrideRepository).delete(override);
            ArgumentCaptor<CompanyPolicyOverrideAuditEntity> auditCaptor =
                    ArgumentCaptor.forClass(CompanyPolicyOverrideAuditEntity.class);
            verify(auditRepository).save(auditCaptor.capture());

            CompanyPolicyOverrideAuditEntity audit = auditCaptor.getValue();
            assertThat(audit.getAction()).isEqualTo("DELETED");
            assertThat(audit.getFeatureKey()).isEqualTo("ADVANCED_SCREENING");
            assertThat(audit.getNewValue()).isEqualTo("REVERTED_TO_PLAN_DEFAULT");
        }

        @Test
        @DisplayName("Case 16: Override audit lineage records modification versions and actors")
        void case16_overrideAuditLineage_recordsAllModifications() {
            CompanyPolicyOverrideEntity existing = CompanyPolicyOverrideEntity.builder()
                    .id(12L)
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("INTERVIEW_SCHEDULING")
                    .policyCategory(PolicyCategory.COMPANY_POLICY)
                    .enabled(true)
                    .version(1)
                    .build();

            when(overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    TEST_COMPANY_ID, "INTERVIEW_SCHEDULING", PolicyCategory.COMPANY_POLICY
            )).thenReturn(Optional.of(existing));
            when(overrideRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            CompanyPolicyOverrideRequest updateReq = CompanyPolicyOverrideRequest.builder()
                    .featureKey("INTERVIEW_SCHEDULING")
                    .enabled(false)
                    .reason("Executive restriction on interview rounds")
                    .build();

            policyService.setCompanyPolicyOverride(TEST_COMPANY_ID, updateReq, "admin@enterprise.acme", "corr-16");

            ArgumentCaptor<CompanyPolicyOverrideAuditEntity> captor =
                    ArgumentCaptor.forClass(CompanyPolicyOverrideAuditEntity.class);
            verify(auditRepository).save(captor.capture());

            CompanyPolicyOverrideAuditEntity savedAudit = captor.getValue();
            assertThat(savedAudit.getAction()).isEqualTo("UPDATED");
            assertThat(savedAudit.getVersion()).isEqualTo(2);
            assertThat(savedAudit.getActor()).isEqualTo("admin@enterprise.acme");
            assertThat(savedAudit.getReason()).isEqualTo("Executive restriction on interview rounds");
        }

        @Test
        @DisplayName("Case 17: SUBSCRIPTION_ACTIVATED domain event triggers policy cache invalidation")
        void case17_eventDrivenPolicyCacheInvalidation_onSubscriptionActivated() {
            DomainEvent event = DomainEvent.builder()
                    .eventType(EventType.SUBSCRIPTION_ACTIVATED)
                    .tenantId("company_" + TEST_COMPANY_ID)
                    .build();

            when(redisTemplate.keys(anyString())).thenReturn(Set.of("hirr:billing:policy:v1:" + TEST_COMPANY_ID + ":eval"));

            policyService.onDomainEventCommitted(event);

            verify(redisTemplate).delete(any(Set.class));
        }

        @Test
        @DisplayName("Case 18: SUBSCRIPTION_EXPIRED domain event triggers policy cache invalidation")
        void case18_eventDrivenPolicyCacheInvalidation_onSubscriptionExpired() {
            DomainEvent event = DomainEvent.builder()
                    .eventType(EventType.SUBSCRIPTION_EXPIRED)
                    .tenantId("company_" + TEST_COMPANY_ID)
                    .build();

            when(redisTemplate.keys(anyString())).thenReturn(Set.of("hirr:billing:policy:v1:" + TEST_COMPANY_ID + ":eval"));

            policyService.onDomainEventCommitted(event);

            verify(redisTemplate).delete(any(Set.class));
        }

        @Test
        @DisplayName("Case 19: Tenant isolation denies cross-tenant policy override management")
        void case19_tenantIsolation_crossTenantOverrideAccessDenied() {
            CompanyPolicyOverrideRequest req = CompanyPolicyOverrideRequest.builder()
                    .featureKey("APPLICATION_PIPELINE")
                    .enabled(false)
                    .build();

            assertThatThrownBy(() -> policyController.setCompanyOverride(OTHER_COMPANY_ID, req, "corr-19", companyAdminUser))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Not an active member of company 9999");
        }

        @Test
        @DisplayName("Case 20: Super admin can manage policies across any company")
        void case20_superAdmin_canAccessAnyCompanyPolicy() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(OTHER_COMPANY_ID)).thenReturn(proPlanEvaluation);
            when(overrideRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            CompanyPolicyOverrideRequest req = CompanyPolicyOverrideRequest.builder()
                    .featureKey("APPLICATION_PIPELINE")
                    .enabled(false)
                    .reason("SuperAdmin policy adjustment")
                    .build();

            ResponseEntity<ApiResponse<CompanyPolicyOverrideDto>> response =
                    policyController.setCompanyOverride(OTHER_COMPANY_ID, req, "corr-20", superAdminUser);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getCompanyId()).isEqualTo(OTHER_COMPANY_ID);
        }

        @Test
        @DisplayName("Case 21: Fail-closed behavior on entitlement service dependency failure")
        void case21_failClosed_onEntitlementServiceOutage() {
            when(entitlementEvaluationService.evaluateCompanyEntitlements(TEST_COMPANY_ID))
                    .thenThrow(new RuntimeException("Database connection timeout"));

            PolicyEvaluationRequest req = PolicyEvaluationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("OFFER_MANAGEMENT")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .build();

            PolicyEvaluationResult result = policyService.evaluatePolicy(req);

            assertThat(result.isAllowed()).isFalse();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.DENIED_DEPENDENCY_FAILURE);
            assertThat(result.getReasonCode()).isEqualTo("ENTITLEMENT_SERVICE_UNAVAILABLE");
        }

        @Test
        @DisplayName("Case 22: Effective time window respected for company overrides")
        void case22_effectiveTimeWindow_respectedForOverrides() {
            // Override expired yesterday
            CompanyPolicyOverrideEntity expiredOverride = CompanyPolicyOverrideEntity.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("ADVANCED_SCREENING")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .enabled(false)
                    .effectiveFrom(LocalDateTime.now().minusDays(10))
                    .effectiveUntil(LocalDateTime.now().minusDays(1))
                    .build();

            when(overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    TEST_COMPANY_ID, "ADVANCED_SCREENING", PolicyCategory.FEATURE_AVAILABILITY
            )).thenReturn(Optional.of(expiredOverride));

            PolicyEvaluationRequest req = PolicyEvaluationRequest.builder()
                    .companyId(TEST_COMPANY_ID)
                    .featureKey("ADVANCED_SCREENING")
                    .policyCategory(PolicyCategory.FEATURE_AVAILABILITY)
                    .build();

            PolicyEvaluationResult result = policyService.evaluatePolicy(req);

            // Because the override expired yesterday, it is inactive; canonical Pro plan permits the feature!
            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getDecisionOutcome()).isEqualTo(PolicyDecisionOutcome.PERMITTED);
        }
    }
}

