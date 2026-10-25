package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.billing.workspace.WorkspaceUsageService;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceFeatureQuotaDto;
import com.hyrrapp.modules.billing.workspace.dto.WorkspaceUsageSummaryDto;
import com.hyrrapp.modules.billing.workspace.impl.WorkspaceUsageServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Premium Workspace Features & Usage Limits Comprehensive Tests")
public class PremiumWorkspaceFeaturesAndUsageLimitsTest {

    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private SubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPlanRepository planRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanySeatAllocationRepository seatAllocationRepository;
    @Mock private UsageMeteringService usageMeteringService;
    @Mock private EntitlementEvaluationService evaluationService;
    @Mock private FeatureEntitlementMatrixService matrixService;

    private WorkspaceUsageServiceImpl workspaceUsageService;

    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private User recruiterUser;
    private UserPrincipal recruiterPrincipal;
    private User companyOwnerUser;
    private UserPrincipal companyOwnerPrincipal;

    private Company companyAcme;
    private CompanyMember activeRecruiterMember;
    private CompanyMember activeOwnerMember;

    private SubscriptionPlanEntity companyFreePlan;
    private SubscriptionPlanEntity companyProPlan;
    private SubscriptionPlanEntity companyEnterprisePlan;

    private SubscriptionPlanEntity candidateFreePlan;
    private SubscriptionPlanEntity candidatePremiumPlan;

    @BeforeEach
    void setUp() {
        workspaceUsageService = new WorkspaceUsageServiceImpl(
                userRepository,
                companyRepository,
                companyMemberRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                jobPostingRepository,
                seatAllocationRepository,
                usageMeteringService,
                evaluationService,
                matrixService
        );

        // Candidate User
        candidateUser = User.builder().id(101L).email("candidate@example.com").name("Alex Candidate").firstName("Alex").lastName("Candidate").role(Role.USER).enabled(true).build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        // Recruiter User
        recruiterUser = User.builder().id(102L).email("recruiter@acme.com").name("Rachel Recruiter").firstName("Rachel").lastName("Recruiter").role(Role.RECRUITER).enabled(true).build();
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        // Company Owner User
        companyOwnerUser = User.builder().id(103L).email("owner@acme.com").name("Oscar Owner").firstName("Oscar").lastName("Owner").role(Role.COMPANY_OWNER).enabled(true).build();
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);

        // Company Acme
        companyAcme = Company.builder().id(501L).name("Acme Corporation").build();

        // Active memberships
        activeRecruiterMember = CompanyMember.builder()
                .id(1L)
                .company(companyAcme)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        activeOwnerMember = CompanyMember.builder()
                .id(2L)
                .company(companyAcme)
                .user(companyOwnerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        // Plans
        companyFreePlan = SubscriptionPlanEntity.builder().id(1L).code("FREE").name("Company Free").audience(PlanAudience.COMPANY).price(BigDecimal.ZERO).build();
        companyProPlan = SubscriptionPlanEntity.builder().id(2L).code("PRO").name("Company Pro").audience(PlanAudience.COMPANY).price(BigDecimal.valueOf(199)).build();
        companyEnterprisePlan = SubscriptionPlanEntity.builder().id(3L).code("ENTERPRISE").name("Company Enterprise").audience(PlanAudience.COMPANY).price(BigDecimal.valueOf(999)).build();

        candidateFreePlan = SubscriptionPlanEntity.builder().id(10L).code("FREE").name("Candidate Free").audience(PlanAudience.INDIVIDUAL_USER).price(BigDecimal.ZERO).build();
        candidatePremiumPlan = SubscriptionPlanEntity.builder().id(11L).code("PREMIUM").name("Candidate Premium").audience(PlanAudience.INDIVIDUAL_USER).price(BigDecimal.valueOf(29)).build();
    }

    @Nested
    @DisplayName("1. Candidate Personal Workspace Quota Tests")
    class CandidatePersonalWorkspaceQuotaTests {

        @Test
        @DisplayName("Candidate Free Tier: Core applications unblocked, premium AI features unentitled")
        void testCandidateFreeWorkspaceQuotas() {
            when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
            when(subscriptionRepository.findByUserIdAndStatus(candidateUser.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(null, candidatePrincipal);

            assertNotNull(summary);
            assertEquals("PERSONAL", summary.getScopeType());
            assertEquals(candidateUser.getId(), summary.getScopeId());
            assertEquals("FREE", summary.getPlanCode());

            // Core applications must be entitled and unlimited
            WorkspaceFeatureQuotaDto basicApps = summary.getQuotas().stream()
                    .filter(q -> "BASIC_APPLICATIONS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(basicApps.isEntitled());
            assertTrue(basicApps.isUnlimited());

            // AI Resume Insights must be unentitled
            WorkspaceFeatureQuotaDto aiInsights = summary.getQuotas().stream()
                    .filter(q -> "AI_RESUME_INSIGHTS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertFalse(aiInsights.isEntitled());
            assertTrue(aiInsights.isUpgradeRequired());

            // Career Coach must be unentitled
            WorkspaceFeatureQuotaDto coach = summary.getQuotas().stream()
                    .filter(q -> "CAREER_COACH".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertFalse(coach.isEntitled());

            // Resume parsing capped at 1 for Free
            WorkspaceFeatureQuotaDto parse = summary.getQuotas().stream()
                    .filter(q -> "RESUME_PARSING".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(parse.isEntitled());
            assertFalse(parse.isUnlimited());
            assertEquals(1L, parse.getLimit());
        }

        @Test
        @DisplayName("Candidate Premium Tier: AI Insights and Career Coach fully unlocked")
        void testCandidatePremiumWorkspaceQuotas() {
            when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
            SubscriptionEntity sub = SubscriptionEntity.builder()
                    .id(1001L)
                    .userId(candidateUser.getId())
                    .planId(candidatePremiumPlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .renewalDate(LocalDateTime.now().plusDays(25))
                    .build();
            when(subscriptionRepository.findByUserIdAndStatus(candidateUser.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(sub));
            when(planRepository.findById(candidatePremiumPlan.getId()))
                    .thenReturn(Optional.of(candidatePremiumPlan));

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(null, candidatePrincipal);

            assertNotNull(summary);
            assertEquals("PREMIUM", summary.getPlanCode());
            assertTrue(summary.isActiveSubscription());

            WorkspaceFeatureQuotaDto aiInsights = summary.getQuotas().stream()
                    .filter(q -> "AI_RESUME_INSIGHTS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(aiInsights.isEntitled());

            WorkspaceFeatureQuotaDto coach = summary.getQuotas().stream()
                    .filter(q -> "CAREER_COACH".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(coach.isEntitled());
            assertFalse(coach.isUpgradeRequired());
        }
    }

    @Nested
    @DisplayName("2. Company Workspace Usage & Quota Tests")
    class CompanyWorkspaceUsageTests {

        @Test
        @DisplayName("Company Free Tier: 5 active jobs, 1 seat, 2 exports; Advanced features unentitled")
        void testCompanyFreeWorkspaceQuotas() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback

            // 3 active jobs in Acme
            List<JobPosting> jobs = List.of(
                    JobPosting.builder().id(1L).companyId(companyAcme.getId()).status("ACTIVE").build(),
                    JobPosting.builder().id(2L).companyId(companyAcme.getId()).status("ACTIVE").build(),
                    JobPosting.builder().id(3L).companyId(companyAcme.getId()).status("ACTIVE").build()
            );
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);
            when(seatAllocationRepository.findByCompanyIdAndStatus(companyAcme.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(List.of(CompanySeatAllocationEntity.builder().id(1L).build()));

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(companyAcme.getId(), recruiterPrincipal);

            assertNotNull(summary);
            assertEquals("COMPANY", summary.getScopeType());
            assertEquals(companyAcme.getId(), summary.getScopeId());
            assertEquals("FREE", summary.getPlanCode());

            // Active Job Postings: used 3, limit 5, remaining 2
            WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                    .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(jobQuota.isEntitled());
            assertEquals(5L, jobQuota.getLimit());
            assertEquals(3L, jobQuota.getUsed());
            assertEquals(2L, jobQuota.getRemaining());

            // Recruiter Seats: used 1, limit 1, remaining 0 -> EXCEEDED / AT_CAPACITY
            WorkspaceFeatureQuotaDto seatQuota = summary.getQuotas().stream()
                    .filter(q -> "RECRUITER_SEATS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertEquals(1L, seatQuota.getLimit());
            assertEquals(1L, seatQuota.getUsed());
            assertEquals(0L, seatQuota.getRemaining());
            assertEquals("EXCEEDED", seatQuota.getStatus());

            // Candidate search unentitled on Free
            WorkspaceFeatureQuotaDto searchQuota = summary.getQuotas().stream()
                    .filter(q -> "CANDIDATE_SEARCH".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertFalse(searchQuota.isEntitled());

            // Custom branding unentitled on Free
            WorkspaceFeatureQuotaDto brandingQuota = summary.getQuotas().stream()
                    .filter(q -> "CUSTOM_BRANDING".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertFalse(brandingQuota.isEntitled());
        }

        @Test
        @DisplayName("Company Pro Tier: 50 active jobs, 10 seats, Candidate Search and Branding unlocked")
        void testCompanyProWorkspaceQuotas() {
            when(userRepository.findById(companyOwnerUser.getId())).thenReturn(Optional.of(companyOwnerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), companyOwnerUser.getId()))
                    .thenReturn(Optional.of(activeOwnerMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));

            SubscriptionEntity proSub = SubscriptionEntity.builder()
                    .id(2001L)
                    .companyId(companyAcme.getId())
                    .planId(companyProPlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(proSub));
            when(planRepository.findById(companyProPlan.getId())).thenReturn(Optional.of(companyProPlan));

            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(companyAcme.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(Collections.emptyList());

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(companyAcme.getId(), companyOwnerPrincipal);

            assertEquals("PRO", summary.getPlanCode());

            WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                    .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertEquals(50L, jobQuota.getLimit());

            WorkspaceFeatureQuotaDto seatQuota = summary.getQuotas().stream()
                    .filter(q -> "RECRUITER_SEATS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertEquals(10L, seatQuota.getLimit());

            WorkspaceFeatureQuotaDto searchQuota = summary.getQuotas().stream()
                    .filter(q -> "CANDIDATE_SEARCH".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(searchQuota.isEntitled());

            WorkspaceFeatureQuotaDto brandingQuota = summary.getQuotas().stream()
                    .filter(q -> "CUSTOM_BRANDING".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(brandingQuota.isEntitled());

            // ATS Integration remains Enterprise-only
            WorkspaceFeatureQuotaDto atsQuota = summary.getQuotas().stream()
                    .filter(q -> "ATS_INTEGRATION".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertFalse(atsQuota.isEntitled());
        }

        @Test
        @DisplayName("Company Enterprise Tier: Unlimited jobs, seats, ATS and API access unlocked")
        void testCompanyEnterpriseWorkspaceQuotas() {
            when(userRepository.findById(companyOwnerUser.getId())).thenReturn(Optional.of(companyOwnerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), companyOwnerUser.getId()))
                    .thenReturn(Optional.of(activeOwnerMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));

            SubscriptionEntity entSub = SubscriptionEntity.builder()
                    .id(3001L)
                    .companyId(companyAcme.getId())
                    .planId(companyEnterprisePlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(entSub));
            when(planRepository.findById(companyEnterprisePlan.getId())).thenReturn(Optional.of(companyEnterprisePlan));

            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(companyAcme.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(Collections.emptyList());

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(companyAcme.getId(), companyOwnerPrincipal);

            assertEquals("ENTERPRISE", summary.getPlanCode());

            WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                    .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(jobQuota.isUnlimited());

            WorkspaceFeatureQuotaDto atsQuota = summary.getQuotas().stream()
                    .filter(q -> "ATS_INTEGRATION".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(atsQuota.isEntitled());

            WorkspaceFeatureQuotaDto apiQuota = summary.getQuotas().stream()
                    .filter(q -> "API_ACCESS".equals(q.getFeatureCode())).findFirst().orElseThrow();
            assertTrue(apiQuota.isEntitled());
        }
    }

    @Nested
    @DisplayName("3. Quota Enforcement & Limit Reached Tests")
    class QuotaEnforcementAndLimitTests {

        @Test
        @DisplayName("Assert quota throws UsageLimitExceededException when job limit is reached")
        void testEnforceFeatureQuota_ThrowsWhenExceeded() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free = 5 jobs

            // 5 active jobs currently exist
            List<JobPosting> jobs = new ArrayList<>();
            for (long i = 1; i <= 5; i++) {
                jobs.add(JobPosting.builder().id(i).companyId(companyAcme.getId()).status("ACTIVE").build());
            }
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);

            // Matrix check passes role and company context
            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            // Attempting to post 1 more job (total = 6) must throw UsageLimitExceededException
            assertThrows(UsageLimitExceededException.class, () ->
                    workspaceUsageService.enforceFeatureQuota("JOB_POSTINGS", companyAcme.getId(), recruiterPrincipal, 1L));
        }

        @Test
        @DisplayName("EntitlementService enforceJobPostingQuota rejects 6th active job on Free")
        void testEntitlementService_EnforceJobPostingQuota() {
            EntitlementService entitlementService = new EntitlementService(
                    subscriptionRepository,
                    planRepository,
                    null,
                    null
            );

            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free plan

            // 4 jobs -> passes
            assertDoesNotThrow(() -> entitlementService.enforceJobPostingQuota(companyAcme.getId(), 4));

            // 5 jobs -> throws
            UsageLimitExceededException ex = assertThrows(UsageLimitExceededException.class, () ->
                    entitlementService.enforceJobPostingQuota(companyAcme.getId(), 5));

            assertEquals("ACTIVE_JOB_POSTINGS", ex.getFeature());
            assertEquals(5, ex.getCurrentUsage());
            assertEquals(5, ex.getConfiguredLimit());
        }
    }

    @Nested
    @DisplayName("4. Tenant Isolation & Resource Ownership Defenses")
    class TenantIsolationAndOwnershipTests {

        @Test
        @DisplayName("Tenant Isolation: Recruiter from Company 501 cannot access Company 999 workspace usage")
        void testCrossCompanyAccessDenied() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(999L, recruiterUser.getId()))
                    .thenReturn(Optional.empty()); // Not a member of 999

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(999L, recruiterPrincipal));

            assertTrue(ex.getMessage().contains("active membership"));
        }

        @Test
        @DisplayName("Platform SuperAdmin can access any company workspace usage")
        void testSuperAdminGlobalAccess() {
            User adminUser = User.builder().id(99L).email("superadmin@hyrrapp.com").role(Role.SUPER_ADMIN).enabled(true).build();
            UserPrincipal adminPrincipal = UserPrincipal.create(adminUser);

            when(userRepository.findById(adminUser.getId())).thenReturn(Optional.of(adminUser));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(companyAcme.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(Collections.emptyList());

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(companyAcme.getId(), adminPrincipal);
            assertNotNull(summary);
            assertEquals(companyAcme.getId(), summary.getScopeId());
        }
    }

    @Nested
    @DisplayName("5. Atomic Consumption & Idempotency Tests")
    class AtomicConsumptionAndIdempotencyTests {

        @Test
        @DisplayName("Atomic quota consumption succeeds for entitled feature and updates used/remaining")
        void testConsumeQuota_Success() {
            when(userRepository.findById(companyOwnerUser.getId())).thenReturn(Optional.of(companyOwnerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), companyOwnerUser.getId()))
                    .thenReturn(Optional.of(activeOwnerMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));

            SubscriptionEntity proSub = SubscriptionEntity.builder()
                    .id(2001L)
                    .companyId(companyAcme.getId())
                    .planId(companyProPlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .build();
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(proSub));
            when(planRepository.findById(companyProPlan.getId())).thenReturn(Optional.of(companyProPlan));
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(companyAcme.getId(), SeatAllocationStatus.ALLOCATED))
                    .thenReturn(Collections.emptyList());

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("RESUME_EXPORTS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .idempotencyKey("KEY-12345")
                    .build();

            ConsumeWorkspaceQuotaResponse response = workspaceUsageService.consumeQuota("RESUME_EXPORTS", request, companyOwnerPrincipal);

            assertNotNull(response);
            assertTrue(response.isSuccess());
            assertEquals("RESUME_EXPORTS", response.getFeatureCode());
            assertEquals(1L, response.getQuantityConsumed());
            assertEquals(1L, response.getNewTotalUsed());
            assertEquals(49L, response.getRemaining()); // Pro limit = 50, remaining = 49
        }

        @Test
        @DisplayName("Core operational duty INTERVIEW_EVALUATION is always unblocked across all plans")
        void testInterviewEvaluation_CoreIndependent() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMember));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free plan

            WorkspaceFeatureQuotaDto evalQuota = workspaceUsageService.getFeatureQuota("INTERVIEW_EVALUATION", companyAcme.getId(), recruiterPrincipal);

            assertNotNull(evalQuota);
            assertTrue(evalQuota.isEntitled());
            assertTrue(evalQuota.isUnlimited());
            assertFalse(evalQuota.isUpgradeRequired());
        }
    }
}
