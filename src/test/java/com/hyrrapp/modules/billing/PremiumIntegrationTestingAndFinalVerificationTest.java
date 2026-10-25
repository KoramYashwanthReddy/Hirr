package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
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
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.workspace.WorkspaceUsageController;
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
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 36: Premium Integration Testing & Final Verification Comprehensive Suite")
public class PremiumIntegrationTestingAndFinalVerificationTest {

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
    private WorkspaceUsageController workspaceUsageController;

    private User candidateUser;
    private User companyOwnerUser;
    private User recruiterUser;
    private User hiringManagerUser;
    private User attackerUser;

    private Company primaryCompany;
    private Company secondaryCompany;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal companyOwnerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal hiringManagerPrincipal;
    private UserPrincipal attackerPrincipal;

    private SubscriptionPlanEntity companyFreePlan;
    private SubscriptionPlanEntity companyProPlan;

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
        workspaceUsageController = new WorkspaceUsageController(workspaceUsageService);

        candidateUser = User.builder().id(101L).email("candidate@example.com").role(Role.USER).enabled(true).build();
        companyOwnerUser = User.builder().id(102L).email("owner@example.com").role(Role.COMPANY_OWNER).enabled(true).build();
        recruiterUser = User.builder().id(103L).email("recruiter@example.com").role(Role.RECRUITER).enabled(true).build();
        hiringManagerUser = User.builder().id(104L).email("hiring.manager@example.com").role(Role.HIRING_MANAGER).enabled(true).build();
        attackerUser = User.builder().id(999L).email("attacker@example.com").role(Role.USER).enabled(true).build();

        primaryCompany = Company.builder().id(501L).name("Acme Corp").build();
        secondaryCompany = Company.builder().id(502L).name("Beta Industries").build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);
        recruiterPrincipal = UserPrincipal.create(recruiterUser);
        hiringManagerPrincipal = UserPrincipal.create(hiringManagerUser);
        attackerPrincipal = UserPrincipal.create(attackerUser);

        companyFreePlan = SubscriptionPlanEntity.builder()
                .id(1L).code("FREE").name("Company Free").audience(PlanAudience.COMPANY).price(BigDecimal.ZERO).build();
        companyProPlan = SubscriptionPlanEntity.builder()
                .id(2L).code("PRO").name("Pro Recruiter Tier").audience(PlanAudience.COMPANY).price(BigDecimal.valueOf(99.00)).build();

        lenient().when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        lenient().when(userRepository.findById(102L)).thenReturn(Optional.of(companyOwnerUser));
        lenient().when(userRepository.findById(103L)).thenReturn(Optional.of(recruiterUser));
        lenient().when(userRepository.findById(104L)).thenReturn(Optional.of(hiringManagerUser));
        lenient().when(userRepository.findById(999L)).thenReturn(Optional.of(attackerUser));

        lenient().when(companyRepository.findById(501L)).thenReturn(Optional.of(primaryCompany));
        lenient().when(companyRepository.findById(502L)).thenReturn(Optional.of(secondaryCompany));
        lenient().when(planRepository.findById(2L)).thenReturn(Optional.of(companyProPlan));
        lenient().when(planRepository.findById(1L)).thenReturn(Optional.of(companyFreePlan));
    }

    // =========================================================================
    // SECTION 1: END-TO-END LIFECYCLE FLOW VERIFICATION
    // =========================================================================
    @Nested
    @DisplayName("1. Complete Subscription & Entitlement Lifecycle Flow")
    class CompleteLifecycleFlowTests {

        @Test
        @DisplayName("Trace: Subscription -> Plan -> Entitlement -> Role Auth -> Scope -> Usage Enforcement -> API Response")
        void testCompleteLifecycleTrace_Success() {
            SubscriptionEntity activeSub = SubscriptionEntity.builder()
                    .id(301L).planId(2L).status(SubscriptionStatus.ACTIVE).renewalDate(java.time.LocalDateTime.now().plusMonths(1)).build();

            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(activeSub));

            CompanyMember ownerMember = CompanyMember.builder()
                    .id(601L).company(primaryCompany).user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 102L))
                    .thenReturn(Optional.of(ownerMember));

            when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<WorkspaceUsageSummaryDto>> response =
                    workspaceUsageController.getWorkspaceUsage(501L, companyOwnerPrincipal);

            assertNotNull(response.getBody());
            assertTrue(response.getBody().isSuccess());
            WorkspaceUsageSummaryDto summary = response.getBody().getData();

            assertEquals("PRO", summary.getPlanCode());
            assertEquals("COMPANY", summary.getScopeType());
            assertEquals(501L, summary.getScopeId());

            WorkspaceFeatureQuotaDto jobQuota = summary.getQuotas().stream()
                    .filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode()))
                    .findFirst().orElseThrow();
            assertEquals(50L, jobQuota.getLimit());
            assertEquals(0L, jobQuota.getUsed());
            assertEquals(50L, jobQuota.getRemaining());
            assertEquals("NORMAL", jobQuota.getStatus());
            assertTrue(jobQuota.isEntitled());
        }
    }

    // =========================================================================
    // SECTION 2: CROSS-ROLE & CROSS-PLAN SCENARIOS (A THROUGH J)
    // =========================================================================
    @Nested
    @DisplayName("2. Cross-Role and Cross-Plan Scenarios (A - J)")
    class CrossRoleAndPlanScenariosTests {

        @Test
        @DisplayName("Scenario A: Correct Entitlement & Permission -> Succeeds")
        void testScenarioA_CorrectEntitlementAndPermission_Succeeds() {
            CompanyMember recruiterMember = CompanyMember.builder()
                    .id(602L).company(primaryCompany).user(recruiterUser)
                    .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 103L))
                    .thenReturn(Optional.of(recruiterMember));

            SubscriptionEntity activeSub = SubscriptionEntity.builder()
                    .id(301L).planId(2L).status(SubscriptionStatus.ACTIVE).build();
            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(activeSub));

            when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("JOB_POSTINGS")
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .overallAllowed(true)
                    .build();
            when(matrixService.evaluateAccess(eq(recruiterUser), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(501L).quantity(1L).idempotencyKey("job-001").build();

            ConsumeWorkspaceQuotaResponse resp = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", req, recruiterPrincipal
            );

            assertNotNull(resp);
            assertTrue(resp.isSuccess());
            assertEquals("JOB_POSTINGS", resp.getFeatureCode());
            assertEquals(1L, resp.getNewTotalUsed());
        }

        @Test
        @DisplayName("Scenario B: Missing Entitlement -> Denied")
        void testScenarioB_MissingEntitlement_Fails() {
            FeatureAccessEvaluationDto deniedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("CUSTOM_BRANDING")
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(false)
                    .overallAllowed(false)
                    .denialReason("Feature requires PRO plan tier")
                    .build();
            when(matrixService.evaluateAccess(eq(companyOwnerUser), eq("CUSTOM_BRANDING"), eq(501L), any(), any()))
                    .thenReturn(deniedEval);

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(501L).quantity(1L).build();

            assertThrows(FeatureNotEntitledException.class, () ->
                    workspaceUsageService.consumeQuota("CUSTOM_BRANDING", req, companyOwnerPrincipal)
            );
        }

        @Test
        @DisplayName("Scenario C: Missing Role Permission -> Denied")
        void testScenarioC_MissingRolePermission_Fails() {
            FeatureAccessEvaluationDto deniedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("CANDIDATE_SEARCH")
                    .rolePermissionGranted(false)
                    .resourceAuthorizationGranted(false)
                    .subscriptionEntitlementGranted(true)
                    .overallAllowed(false)
                    .denialReason("Role USER is not authorized to execute CANDIDATE_SEARCH")
                    .build();
            when(matrixService.evaluateAccess(eq(candidateUser), eq("CANDIDATE_SEARCH"), any(), any(), any()))
                    .thenReturn(deniedEval);

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder().quantity(1L).build();

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.consumeQuota("CANDIDATE_SEARCH", req, candidatePrincipal)
            );
        }

        @Test
        @DisplayName("Scenario D: Unauthorized Resource / Tenant Isolation -> Blocked")
        void testScenarioD_UnauthorizedResource_TenantIsolation_Blocked() {
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 999L)).thenReturn(Optional.empty());

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(501L, attackerPrincipal)
            );
        }

        @Test
        @DisplayName("Scenario E: Expired or Inactive Subscription -> Entitlement Denied")
        void testScenarioE_ExpiredSubscription_Denied() {
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(null, candidatePrincipal);

            assertEquals("FREE", summary.getPlanCode());
        }

        @Test
        @DisplayName("Scenario F: Usage Limit Reached -> Throws UsageLimitExceededException")
        void testScenarioF_UsageLimitReached_Fails() {
            CompanyMember ownerMember = CompanyMember.builder()
                    .id(601L).company(primaryCompany).user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 102L))
                    .thenReturn(Optional.of(ownerMember));

            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free Tier has 5 active jobs limit

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("JOB_POSTINGS").rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true).subscriptionEntitlementGranted(true)
                    .overallAllowed(true).build();
            when(matrixService.evaluateAccess(eq(companyOwnerUser), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                    .thenReturn(allowedEval);

            // Simulate 5 active job postings already in database
            List<com.hyrrapp.modules.superadmin.entity.JobPosting> activeJobs = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                activeJobs.add(com.hyrrapp.modules.superadmin.entity.JobPosting.builder().id((long) i).status("ACTIVE").build());
            }
            when(jobPostingRepository.findByCompanyId(501L)).thenReturn(activeJobs);
            when(seatAllocationRepository.findByCompanyIdAndStatus(501L, SeatAllocationStatus.ALLOCATED)).thenReturn(Collections.emptyList());

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(501L).quantity(1L).build();

            assertThrows(UsageLimitExceededException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", req, companyOwnerPrincipal)
            );
        }

        @Test
        @DisplayName("Scenario G: Inactive Company Membership -> Access Revoked Immediately")
        void testScenarioG_InactiveCompanyMembership_AccessRevoked() {
            CompanyMember suspendedMember = CompanyMember.builder()
                    .id(603L).company(primaryCompany).user(recruiterUser)
                    .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.SUSPENDED).build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 103L))
                    .thenReturn(Optional.of(suspendedMember));

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(501L, recruiterPrincipal)
            );
        }

        @Test
        @DisplayName("Scenario H: Frontend Manipulation -> Backend Authorization Remains Authoritative")
        void testScenarioH_FrontendManipulation_BackendRemainsAuthoritative() {
            FeatureAccessEvaluationDto deniedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("CUSTOM_BRANDING")
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(false)
                    .overallAllowed(false)
                    .denialReason("Requires Enterprise Tier")
                    .build();
            when(matrixService.evaluateAccess(eq(companyOwnerUser), eq("CUSTOM_BRANDING"), eq(501L), any(), any()))
                    .thenReturn(deniedEval);

            ConsumeWorkspaceQuotaRequest forgedRequest = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(501L).quantity(0L).build();

            assertThrows(FeatureNotEntitledException.class, () ->
                    workspaceUsageService.consumeQuota("CUSTOM_BRANDING", forgedRequest, companyOwnerPrincipal)
            );
        }

        @Test
        @DisplayName("Scenario I: Multiple Company Memberships -> Quotas Isolated Independently")
        void testScenarioI_MultipleCompanyMemberships_QuotasIsolated() {
            CompanyMember ownerInCompany1 = CompanyMember.builder()
                    .id(601L).company(primaryCompany).user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
            CompanyMember ownerInCompany2 = CompanyMember.builder()
                    .id(602L).company(secondaryCompany).user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();

            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 102L))
                    .thenReturn(Optional.of(ownerInCompany1));
            when(companyMemberRepository.findByCompanyIdAndUserId(502L, 102L))
                    .thenReturn(Optional.of(ownerInCompany2));

            SubscriptionEntity proSub = SubscriptionEntity.builder().id(301L).planId(2L).status(SubscriptionStatus.ACTIVE).build();
            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.of(proSub));
            when(subscriptionRepository.findByCompanyIdAndStatus(502L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free

            when(jobPostingRepository.findByCompanyId(501L)).thenReturn(Collections.emptyList());
            when(jobPostingRepository.findByCompanyId(502L)).thenReturn(Collections.emptyList());
            when(seatAllocationRepository.findByCompanyIdAndStatus(anyLong(), any())).thenReturn(Collections.emptyList());

            WorkspaceUsageSummaryDto usage1 = workspaceUsageService.getWorkspaceUsageSummary(501L, companyOwnerPrincipal);
            WorkspaceUsageSummaryDto usage2 = workspaceUsageService.getWorkspaceUsageSummary(502L, companyOwnerPrincipal);

            assertEquals("PRO", usage1.getPlanCode());
            assertEquals(50L, usage1.getQuotas().stream().filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode())).findFirst().get().getLimit());

            assertEquals("FREE", usage2.getPlanCode());
            assertEquals(5L, usage2.getQuotas().stream().filter(q -> "JOB_POSTINGS".equals(q.getFeatureCode())).findFirst().get().getLimit());
        }

        @Test
        @DisplayName("Scenario J: Unlimited or Unmetered Features -> Consistently Allowed Without Gate")
        void testScenarioJ_UnlimitedOrUnmeteredFeatures_ConsistentlyAllowed() {
            when(subscriptionRepository.findByUserIdAndStatus(101L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());

            WorkspaceFeatureQuotaDto quota = workspaceUsageService.getFeatureQuota("BASIC_APPLICATIONS", null, candidatePrincipal);

            assertTrue(quota.isUnlimited());
            assertTrue(quota.isEntitled());
            assertEquals(-1L, quota.getLimit());
            assertEquals("NORMAL", quota.getStatus());
        }
    }

    // =========================================================================
    // SECTION 3: CONCURRENCY STRESS & STRICT QUOTA ACCOUNTING
    // =========================================================================
    @Nested
    @DisplayName("3. Concurrency Stress & Strict Quota Accounting Tests")
    class ConcurrencyStressTests {

        @Test
        @DisplayName("Concurrency: 10 Simultaneous Requests Compete for 3 Remaining Quota Allowance")
        void testConcurrency_SimultaneousRequestsCompetingForRemainingAllowance() throws Exception {
            CompanyMember ownerMember = CompanyMember.builder()
                    .id(601L).company(primaryCompany).user(companyOwnerUser)
                    .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 102L))
                    .thenReturn(Optional.of(ownerMember));

            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free Plan limit is 5

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .featureCode("JOB_POSTINGS").rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true).subscriptionEntitlementGranted(true)
                    .overallAllowed(true).build();
            lenient().when(matrixService.evaluateAccess(eq(companyOwnerUser), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                    .thenReturn(allowedEval);

            // Free limit is 5. We start with 2 active jobs in database, leaving exactly 3 available slots.
            List<com.hyrrapp.modules.superadmin.entity.JobPosting> activeJobsList = new CopyOnWriteArrayList<>();
            activeJobsList.add(com.hyrrapp.modules.superadmin.entity.JobPosting.builder().id(1L).status("ACTIVE").build());
            activeJobsList.add(com.hyrrapp.modules.superadmin.entity.JobPosting.builder().id(2L).status("ACTIVE").build());

            when(jobPostingRepository.findByCompanyId(501L)).thenAnswer(inv -> new ArrayList<>(activeJobsList));
            when(seatAllocationRepository.findByCompanyIdAndStatus(eq(501L), any())).thenReturn(Collections.emptyList());

            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch readyLatch = new CountDownLatch(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);

            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger quotaExceededCount = new AtomicInteger(0);
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < threadCount; i++) {
                final int reqId = i;
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await();
                        ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder()
                                .companyId(501L).quantity(1L).idempotencyKey("concurrent-job-" + reqId).build();
                        workspaceUsageService.consumeQuota("JOB_POSTINGS", req, companyOwnerPrincipal);
                        // If successfully consumed, add job to active list so next check sees it
                        activeJobsList.add(com.hyrrapp.modules.superadmin.entity.JobPosting.builder().id((long) (100 + reqId)).status("ACTIVE").build());
                        successCount.incrementAndGet();
                    } catch (UsageLimitExceededException e) {
                        quotaExceededCount.incrementAndGet();
                    } catch (Exception e) {
                        fail("Unexpected exception during concurrency test: " + e.getMessage());
                    }
                }));
            }

            readyLatch.await(5, TimeUnit.SECONDS);
            startLatch.countDown(); // Fire all 10 threads concurrently

            for (Future<?> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }
            executor.shutdown();

            // Exactly 3 requests must succeed before reaching limit of 5; remaining 7 must be rejected
            assertEquals(3, successCount.get(), "Exactly 3 requests must succeed before reaching limit of 5");
            assertEquals(7, quotaExceededCount.get(), "Remaining 7 requests must be rejected with UsageLimitExceededException");
            assertEquals(5, activeJobsList.size(), "Active job count must strictly cap at 5");
        }
    }

    // =========================================================================
    // SECTION 4: SECURITY REGRESSION & THREAT DEFENSE AUDIT
    // =========================================================================
    @Nested
    @DisplayName("4. Security Regression & Threat Defense Audit Tests")
    class SecurityRegressionAuditTests {

        @Test
        @DisplayName("Security: Direct API Access Without Principal Is Rejected")
        void testSecurity_DirectApiAccessWithoutPrincipal_Rejected() {
            assertThrows(Exception.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(501L, null)
            );
        }

        @Test
        @DisplayName("Security: Plan Tier Cannot Escalate Core User Role Permissions")
        void testSecurity_PlanTierCannotEscalateRolePermissions() {
            when(matrixService.evaluateAccess(eq(candidateUser), eq("RECRUITER_SEATS"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder()
                            .featureCode("RECRUITER_SEATS")
                            .rolePermissionGranted(false)
                            .overallAllowed(false)
                            .denialReason("Candidate role USER cannot allocate recruiter seats")
                            .build());

            ConsumeWorkspaceQuotaRequest req = ConsumeWorkspaceQuotaRequest.builder().quantity(1L).build();

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.consumeQuota("RECRUITER_SEATS", req, candidatePrincipal)
            );
        }

        @Test
        @DisplayName("Security: Static Asset Integrity & Strict Company Owner Folder Rules")
        void testSecurity_StaticAssetIntegrityAnd4FileRule() {
            java.io.File cssFile = new java.io.File("src/main/resources/static/css/entitlement.css");
            java.io.File jsHelperFile = new java.io.File("src/main/resources/static/js/components/entitlement-ui.js");

            assertTrue(cssFile.exists(), "entitlement.css must be present");
            assertTrue(jsHelperFile.exists(), "entitlement-ui.js must be present");

            java.io.File coFolder = new java.io.File("src/main/resources/static/app/company-owner/business/usage-limits");
            assertTrue(coFolder.exists() && coFolder.isDirectory());

            String[] files = coFolder.list((dir, name) -> !name.startsWith("."));
            assertNotNull(files);
            assertEquals(4, files.length, "Company Owner feature folder must strictly contain exactly 4 files");

            Set<String> expectedFiles = Set.of(
                    "usage-limits.html",
                    "usage-limits.css",
                    "usage-limits.js",
                    "usage-limits.api.js"
            );
            assertEquals(expectedFiles, Set.of(files));
        }
    }
}
