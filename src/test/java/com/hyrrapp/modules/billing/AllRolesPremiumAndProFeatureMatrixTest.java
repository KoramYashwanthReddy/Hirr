package com.hyrrapp.modules.billing;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.matrix.*;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 32: All-Roles Premium & Pro Feature Matrix Comprehensive Verification Suite.
 * Validates the 4-tier security sequence:
 * Tier 1: Identity & Authentication
 * Tier 2: Role Permissions (RBAC across all 9 roles)
 * Tier 3: Resource Authorization (Company Tenant Isolation & Resource Ownership)
 * Tier 4: Subscription Entitlement & Quotas
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 32: All-Roles Premium & Pro Feature Matrix Comprehensive Tests")
class AllRolesPremiumAndProFeatureMatrixTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private EntitlementEvaluationService evaluationService;

    @InjectMocks
    private FeatureEntitlementMatrixServiceImpl matrixService;

    // Identities across all 9 roles
    private User candidateUser;
    private User recruiterUser;
    private User hiringManagerUser;
    private User interviewerUser;
    private User companyOwnerUser;
    private User companyAdminUser;
    private User moderatorUser;
    private User adminUser;
    private User superAdminUser;

    private Company testCompanyA;
    private Company testCompanyB;

    private BillingAccountEntity candidateAccount;
    private BillingAccountEntity companyAccountA;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        candidateUser = User.builder().id(101L).email("candidate@hyrrapp.com").role(Role.USER).enabled(true).build();
        recruiterUser = User.builder().id(102L).email("recruiter@hyrrapp.com").role(Role.RECRUITER).enabled(true).build();
        hiringManagerUser = User.builder().id(103L).email("hiring.mgr@hyrrapp.com").role(Role.HIRING_MANAGER).enabled(true).build();
        interviewerUser = User.builder().id(104L).email("interviewer@hyrrapp.com").role(Role.INTERVIEWER).enabled(true).build();
        companyOwnerUser = User.builder().id(105L).email("owner@hyrrapp.com").role(Role.COMPANY_OWNER).enabled(true).build();
        companyAdminUser = User.builder().id(106L).email("admin.co@hyrrapp.com").role(Role.COMPANY_ADMIN).enabled(true).build();
        moderatorUser = User.builder().id(107L).email("moderator@hyrrapp.com").role(Role.MODERATOR).enabled(true).build();
        adminUser = User.builder().id(108L).email("admin@hyrrapp.com").role(Role.ADMIN).enabled(true).build();
        superAdminUser = User.builder().id(109L).email("superadmin@hyrrapp.com").role(Role.SUPER_ADMIN).enabled(true).build();

        testCompanyA = Company.builder().id(501L).name("Acme Corp").build();
        testCompanyB = Company.builder().id(502L).name("Stark Enterprises").build();

        candidateAccount = BillingAccountEntity.builder()
                .id(1L).userId(candidateUser.getId()).accountType(BillingAccountType.INDIVIDUAL).build();
        companyAccountA = BillingAccountEntity.builder()
                .id(2L).companyId(testCompanyA.getId()).accountType(BillingAccountType.COMPANY).build();

        when(billingAccountRepository.findByUserIdAndAccountType(candidateUser.getId(), BillingAccountType.INDIVIDUAL))
                .thenReturn(Optional.of(candidateAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(testCompanyA.getId(), BillingAccountType.COMPANY))
                .thenReturn(Optional.of(companyAccountA));

        // Company A memberships
        when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyA.getId(), recruiterUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder().company(testCompanyA).user(recruiterUser).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyA.getId(), hiringManagerUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder().company(testCompanyA).user(hiringManagerUser).role(CompanyRole.HIRING_MANAGER).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyA.getId(), interviewerUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder().company(testCompanyA).user(interviewerUser).role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyA.getId(), companyOwnerUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder().company(testCompanyA).user(companyOwnerUser).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyA.getId(), companyAdminUser.getId()))
                .thenReturn(Optional.of(CompanyMember.builder().company(testCompanyA).user(companyAdminUser).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));
    }

    private void authenticate(User user) {
        UserPrincipal principal = UserPrincipal.create(user, null);
        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(token);
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    private void stubCapability(Long accountId, String featureCode, boolean allowed) {
        EntitlementDecisionDto decision = allowed
                ? EntitlementDecisionDto.builder().featureCode(featureCode).decision("ALLOWED").allowed(true).build()
                : EntitlementDecisionDto.builder().featureCode(featureCode).decision("DENIED").allowed(false)
                        .reasonCode("SUBSCRIPTION_ENTITLEMENT_REQUIRED").build();
        when(evaluationService.evaluateForTenant(eq(accountId), any(), eq(featureCode), anyLong(), any()))
                .thenReturn(decision);
    }

    // =========================================================================
    // 1. CANONICAL MATRIX REGISTRY TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Canonical Matrix Catalog & Query Tests")
    class MatrixCatalogTests {

        @Test
        @DisplayName("Matrix contains all canonical candidate and company features")
        void testMatrixCatalogEntries() {
            List<FeatureMatrixItemDto> allEntries = matrixService.getAllMatrixEntries();
            assertNotNull(allEntries);
            assertTrue(allEntries.size() >= 20, "Matrix should contain all canonical features");

            assertTrue(matrixService.getMatrixEntry("BASIC_APPLICATIONS").isPresent());
            assertTrue(matrixService.getMatrixEntry("AI_RESUME_INSIGHTS").isPresent());
            assertTrue(matrixService.getMatrixEntry("PROFILE_ANALYTICS_ADVANCED").isPresent());
            assertTrue(matrixService.getMatrixEntry("CANDIDATE_SEARCH").isPresent());
            assertTrue(matrixService.getMatrixEntry("COMPANY_ANALYTICS_ADVANCED").isPresent());
            assertTrue(matrixService.getMatrixEntry("WORKSPACE_FEATURES_ADVANCED").isPresent());
            assertTrue(matrixService.getMatrixEntry("INTERVIEW_EVALUATION").isPresent());
            assertTrue(matrixService.getMatrixEntry("CONTENT_MODERATION").isPresent());
            assertTrue(matrixService.getMatrixEntry("PLATFORM_GOVERNANCE").isPresent());
        }

        @Test
        @DisplayName("Filtering by audience correctly separates Candidate from Company features")
        void testAudienceFiltering() {
            List<FeatureMatrixItemDto> candidateFeats = matrixService.getEntriesByAudience(PlanAudience.INDIVIDUAL_USER);
            List<FeatureMatrixItemDto> companyFeats = matrixService.getEntriesByAudience(PlanAudience.COMPANY);

            assertTrue(candidateFeats.stream().anyMatch(f -> f.getFeatureCode().equals("AI_RESUME_INSIGHTS")));
            assertFalse(candidateFeats.stream().anyMatch(f -> f.getFeatureCode().equals("CANDIDATE_SEARCH")));

            assertTrue(companyFeats.stream().anyMatch(f -> f.getFeatureCode().equals("CANDIDATE_SEARCH")));
            assertFalse(companyFeats.stream().anyMatch(f -> f.getFeatureCode().equals("CAREER_COACH")));
        }

        @Test
        @DisplayName("Unknown feature code returns empty optional")
        void testUnknownFeature() {
            Optional<FeatureMatrixItemDto> result = matrixService.getMatrixEntry("NON_EXISTENT_FEATURE");
            assertTrue(result.isEmpty());
        }
    }

    // =========================================================================
    // 2. CANDIDATE ROLE (USER) TESTS: FREE, PRO, PREMIUM
    // =========================================================================
    @Nested
    @DisplayName("2. Candidate (USER) Role Tests")
    class CandidateRoleTests {

        @Test
        @DisplayName("Candidate on Free plan: core features allowed, Pro & Premium features denied")
        void testCandidateFreePlan() {
            stubCapability(candidateAccount.getId(), "BASIC_APPLICATIONS", true);
            stubCapability(candidateAccount.getId(), "AI_RESUME_INSIGHTS", false);
            stubCapability(candidateAccount.getId(), "CAREER_COACH", false);

            // Basic applications & Profile management allowed on Free
            FeatureAccessEvaluationDto basicApp = matrixService.evaluateAccess(candidateUser, "BASIC_APPLICATIONS", null, null, null);
            assertTrue(basicApp.isOverallAllowed());

            FeatureAccessEvaluationDto profMgmt = matrixService.evaluateAccess(candidateUser, "PROFILE_MANAGEMENT", null, candidateUser.getId(), null);
            assertTrue(profMgmt.isOverallAllowed());

            // Pro feature denied
            FeatureAccessEvaluationDto aiInsights = matrixService.evaluateAccess(candidateUser, "AI_RESUME_INSIGHTS", null, candidateUser.getId(), null);
            assertFalse(aiInsights.isOverallAllowed());
            assertEquals("SUBSCRIPTION_ENTITLEMENT_REQUIRED", aiInsights.getErrorCode());

            // Premium feature denied
            FeatureAccessEvaluationDto careerCoach = matrixService.evaluateAccess(candidateUser, "CAREER_COACH", null, null, null);
            assertFalse(careerCoach.isOverallAllowed());
            assertEquals("SUBSCRIPTION_ENTITLEMENT_REQUIRED", careerCoach.getErrorCode());
        }

        @Test
        @DisplayName("Candidate on Pro plan: Pro features allowed, Premium features denied")
        void testCandidateProPlan() {
            stubCapability(candidateAccount.getId(), "AI_RESUME_INSIGHTS", true);
            stubCapability(candidateAccount.getId(), "UNLIMITED_RECRUITER_MESSAGING", true);
            stubCapability(candidateAccount.getId(), "CAREER_COACH", false);

            FeatureAccessEvaluationDto aiInsights = matrixService.evaluateAccess(candidateUser, "AI_RESUME_INSIGHTS", null, candidateUser.getId(), null);
            assertTrue(aiInsights.isOverallAllowed());
            assertTrue(aiInsights.isSubscriptionEntitlementGranted());

            FeatureAccessEvaluationDto msg = matrixService.evaluateAccess(candidateUser, "UNLIMITED_RECRUITER_MESSAGING", null, null, null);
            assertTrue(msg.isOverallAllowed());

            FeatureAccessEvaluationDto coach = matrixService.evaluateAccess(candidateUser, "CAREER_COACH", null, null, null);
            assertFalse(coach.isOverallAllowed());
            assertEquals("SUBSCRIPTION_ENTITLEMENT_REQUIRED", coach.getErrorCode());
        }

        @Test
        @DisplayName("Candidate on Premium plan: all Candidate Pro & Premium features unlocked")
        void testCandidatePremiumPlan() {
            stubCapability(candidateAccount.getId(), "AI_RESUME_INSIGHTS", true);
            stubCapability(candidateAccount.getId(), "CAREER_COACH", true);
            stubCapability(candidateAccount.getId(), "DIRECT_HIRING_MANAGER_INTRO", true);
            stubCapability(candidateAccount.getId(), "PROFILE_ANALYTICS_ADVANCED", true);

            assertTrue(matrixService.evaluateAccess(candidateUser, "CAREER_COACH", null, null, null).isOverallAllowed());
            assertTrue(matrixService.evaluateAccess(candidateUser, "DIRECT_HIRING_MANAGER_INTRO", null, null, null).isOverallAllowed());
            assertTrue(matrixService.evaluateAccess(candidateUser, "PROFILE_ANALYTICS_ADVANCED", null, candidateUser.getId(), null).isOverallAllowed());
        }
    }

    // =========================================================================
    // 3. COMPANY ROLES: RECRUITER, HIRING MANAGER, INTERVIEWER, OWNER, ADMIN
    // =========================================================================
    @Nested
    @DisplayName("3. Company Role Tests")
    class CompanyRolesTests {

        @Test
        @DisplayName("Recruiter: can search candidates with company Pro plan, but cannot manage seats")
        void testRecruiterRole() {
            stubCapability(companyAccountA.getId(), "CANDIDATE_SEARCH", true);

            // Recruiter candidate search allowed
            FeatureAccessEvaluationDto searchDec = matrixService.evaluateAccess(recruiterUser, "CANDIDATE_SEARCH", testCompanyA.getId(), null, null);
            assertTrue(searchDec.isOverallAllowed());

            // Recruiter seat allocation denied by RBAC (seats require COMPANY_OWNER or COMPANY_ADMIN)
            FeatureAccessEvaluationDto seatDec = matrixService.evaluateAccess(recruiterUser, "RECRUITER_SEATS", testCompanyA.getId(), null, null);
            assertFalse(seatDec.isOverallAllowed());
            assertEquals("ACCESS_DENIED", seatDec.getErrorCode());
            assertFalse(seatDec.isRolePermissionGranted());
        }

        @Test
        @DisplayName("Hiring Manager: can review candidates & collaborate, but cannot post jobs")
        void testHiringManagerRole() {
            stubCapability(companyAccountA.getId(), "WORKSPACE_FEATURES_ADVANCED", true);

            // Workspace features allowed
            FeatureAccessEvaluationDto wsDec = matrixService.evaluateAccess(hiringManagerUser, "WORKSPACE_FEATURES_ADVANCED", testCompanyA.getId(), null, null);
            assertTrue(wsDec.isOverallAllowed());

            // Job postings denied by RBAC
            FeatureAccessEvaluationDto jobDec = matrixService.evaluateAccess(hiringManagerUser, "JOB_POSTINGS", testCompanyA.getId(), null, null);
            assertFalse(jobDec.isOverallAllowed());
            assertFalse(jobDec.isRolePermissionGranted());
        }

        @Test
        @DisplayName("Interviewer: can submit evaluations independently of paid subscription")
        void testInterviewerRole() {
            // Interview evaluation is a core duty, independent of paid plans
            FeatureAccessEvaluationDto evalDec = matrixService.evaluateAccess(interviewerUser, "INTERVIEW_EVALUATION", testCompanyA.getId(), null, null);
            assertTrue(evalDec.isOverallAllowed());
            assertTrue(evalDec.isSubscriptionEntitlementGranted());

            // Interviewer cannot search candidate database (RBAC restricted)
            FeatureAccessEvaluationDto searchDec = matrixService.evaluateAccess(interviewerUser, "CANDIDATE_SEARCH", testCompanyA.getId(), null, null);
            assertFalse(searchDec.isOverallAllowed());
            assertFalse(searchDec.isRolePermissionGranted());
        }

        @Test
        @DisplayName("Company Owner & Admin: have full company administrative capabilities")
        void testCompanyOwnerAndAdmin() {
            stubCapability(companyAccountA.getId(), "RECRUITER_SEATS", true);
            stubCapability(companyAccountA.getId(), "COMPANY_ANALYTICS_ADVANCED", true);

            assertTrue(matrixService.evaluateAccess(companyOwnerUser, "RECRUITER_SEATS", testCompanyA.getId(), null, null).isOverallAllowed());
            assertTrue(matrixService.evaluateAccess(companyAdminUser, "RECRUITER_SEATS", testCompanyA.getId(), null, null).isOverallAllowed());
            assertTrue(matrixService.evaluateAccess(companyOwnerUser, "COMPANY_ANALYTICS_ADVANCED", testCompanyA.getId(), null, null).isOverallAllowed());
        }
    }

    // =========================================================================
    // 4. GOVERNANCE & PLATFORM ROLES: MODERATOR, ADMIN, SUPER_ADMIN
    // =========================================================================
    @Nested
    @DisplayName("4. Governance & Platform Roles Tests")
    class PlatformRolesTests {

        @Test
        @DisplayName("Moderator: can access content moderation independently of paid subscriptions")
        void testModeratorRole() {
            FeatureAccessEvaluationDto modDec = matrixService.evaluateAccess(moderatorUser, "CONTENT_MODERATION", null, null, null);
            assertTrue(modDec.isOverallAllowed());
            assertTrue(modDec.isRolePermissionGranted());

            // Moderator cannot post company jobs without company membership
            FeatureAccessEvaluationDto jobDec = matrixService.evaluateAccess(moderatorUser, "JOB_POSTINGS", testCompanyA.getId(), null, null);
            assertFalse(jobDec.isOverallAllowed());
        }

        @Test
        @DisplayName("Admin & Super Admin: have platform authority and bypass subscription paywalls")
        void testAdminAndSuperAdmin() {
            FeatureAccessEvaluationDto adminDec = matrixService.evaluateAccess(adminUser, "PLATFORM_GOVERNANCE", null, null, null);
            assertTrue(adminDec.isOverallAllowed());

            FeatureAccessEvaluationDto superAdminDec = matrixService.evaluateAccess(superAdminUser, "CANDIDATE_SEARCH", testCompanyA.getId(), null, null);
            assertTrue(superAdminDec.isOverallAllowed());
            assertTrue(superAdminDec.isSubscriptionEntitlementGranted());
        }
    }

    // =========================================================================
    // 5. SECURITY & AUTHORIZATION BYPASS DEFENSES
    // =========================================================================
    @Nested
    @DisplayName("5. Authorization Bypass & RBAC Separation Defenses")
    class BypassDefenseTests {

        @Test
        @DisplayName("Security Defense: Candidate with Premium plan CANNOT access Recruiter features (RBAC enforcement)")
        void testPremiumUserCannotBypassRbac() {
            // Even if candidate has personal premium subscription
            stubCapability(candidateAccount.getId(), "CANDIDATE_SEARCH", true);

            FeatureAccessEvaluationDto decision = matrixService.evaluateAccess(candidateUser, "CANDIDATE_SEARCH", testCompanyA.getId(), null, null);
            assertFalse(decision.isOverallAllowed());
            assertFalse(decision.isRolePermissionGranted());
            assertEquals("ACCESS_DENIED", decision.getErrorCode());
        }

        @Test
        @DisplayName("Security Defense: Recruiter from Company A CANNOT access Company B features (Tenant Isolation)")
        void testTenantIsolationCrossCompanyDenied() {
            stubCapability(companyAccountA.getId(), "CANDIDATE_SEARCH", true);

            // Recruiter is NOT a member of Company B
            when(companyMemberRepository.findByCompanyIdAndUserId(testCompanyB.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.empty());

            FeatureAccessEvaluationDto decision = matrixService.evaluateAccess(recruiterUser, "CANDIDATE_SEARCH", testCompanyB.getId(), null, null);
            assertFalse(decision.isOverallAllowed());
            assertFalse(decision.isResourceAuthorizationGranted());
            assertEquals("ACCESS_DENIED", decision.getErrorCode());
            assertTrue(decision.getDenialReason().contains("membership"));
        }

        @Test
        @DisplayName("Security Defense: User CANNOT access/modify another user's private profile resource")
        void testResourceOwnershipEnforcement() {
            Long victimUserId = 999L;
            stubCapability(candidateAccount.getId(), "PROFILE_ANALYTICS_BASIC", true);

            // Candidate attempts to access victim's profile analytics
            FeatureAccessEvaluationDto decision = matrixService.evaluateAccess(candidateUser, "PROFILE_ANALYTICS_BASIC", null, victimUserId, null);
            assertFalse(decision.isOverallAllowed());
            assertFalse(decision.isResourceAuthorizationGranted());
            assertEquals("ACCESS_DENIED", decision.getErrorCode());
            assertTrue(decision.getDenialReason().contains("ownership"));
        }

        @Test
        @DisplayName("Security Defense: Disabled user account is rejected at Tier 1 (Identity)")
        void testDisabledUserAccountRejected() {
            User disabledUser = User.builder().id(999L).email("banned@hyrrapp.com").role(Role.USER).enabled(false).build();

            FeatureAccessEvaluationDto decision = matrixService.evaluateAccess(disabledUser, "BASIC_APPLICATIONS", null, null, null);
            assertFalse(decision.isOverallAllowed());
            assertFalse(decision.isIdentityEnabled());
            assertEquals("ACCOUNT_DISABLED", decision.getErrorCode());
        }

        @Test
        @DisplayName("Security Defense: Usage quota limit exceeded blocks execution at Tier 4")
        void testUsageLimitExceededEnforcement() {
            stubCapability(companyAccountA.getId(), "JOB_POSTINGS", true);
            when(evaluationService.getNumericLimit(companyAccountA.getId(), "JOB_POSTINGS")).thenReturn(5L);

            // Under limit (4 postings) -> Allowed
            FeatureAccessEvaluationDto allowed = matrixService.evaluateAccess(recruiterUser, "JOB_POSTINGS", testCompanyA.getId(), null, 4L);
            assertTrue(allowed.isOverallAllowed());
            assertTrue(allowed.isUsageLimitCompliant());

            // Limit reached (5 postings) -> Denied
            FeatureAccessEvaluationDto denied = matrixService.evaluateAccess(recruiterUser, "JOB_POSTINGS", testCompanyA.getId(), null, 5L);
            assertFalse(denied.isOverallAllowed());
            assertFalse(denied.isUsageLimitCompliant());
            assertEquals("USAGE_LIMIT_EXCEEDED", denied.getErrorCode());
        }
    }
}
