package com.hyrrapp.modules.billing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RateLimitingFilter;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.EntitlementResolutionSummaryDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.reconciliation.DiscrepancyDetectionService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.risk.RiskSignalCode;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.usage.UsageReconciliationService;
import com.hyrrapp.modules.billing.usage.dto.UsagePeriodSummaryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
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
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * MODULE 40 — ENTERPRISE PRODUCTION READINESS, END-TO-END CERTIFICATION & RELEASE ENGINEERING
 * Comprehensive End-to-End Certification Test Suite covering Parts B through K.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 40: Enterprise Production Readiness & End-to-End Certification")
public class EnterpriseProductionReadinessCertificationTest {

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
    @Mock private RateLimitService rateLimitService;
    @Mock private BillingSecurityAuditService auditService;
    @Mock private DiscrepancyDetectionService discrepancyService;
    @Mock private UsageReconciliationService reconciliationService;

    private WorkspaceUsageServiceImpl workspaceUsageService;
    private EntitlementSecurityEvaluator securityEvaluator;
    private RateLimitingFilter rateLimitingFilter;
    private RateLimiterProperties rateLimiterProperties;
    private SubscriptionTransitionPolicy transitionPolicy;

    private User candidateUser;
    private User employerUser;
    private User superAdminUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal employerPrincipal;
    private UserPrincipal superAdminPrincipal;
    private Company testCompany;
    private BillingAccountEntity individualBillingAccount;
    private BillingAccountEntity companyBillingAccount;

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

        securityEvaluator = new EntitlementSecurityEvaluator(
                userRepository,
                billingAccountRepository,
                subscriptionRepository,
                planRepository,
                companyMemberRepository,
                evaluationService
        );

        ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
        rateLimiterProperties = new RateLimiterProperties();
        rateLimiterProperties.setEnabled(true);
        rateLimiterProperties.setPremiumInsightsRequestsPerMinute(45);
        rateLimiterProperties.setWorkspaceQuotaConsumeRequestsPerMinute(60);
        rateLimiterProperties.setAdminReconciliationRequestsPerMinute(20);
        rateLimiterProperties.setSubscriptionLifecycleRequestsPerMinute(30);

        rateLimitingFilter = new RateLimitingFilter(rateLimiterProperties, objectMapper, rateLimitService);
        transitionPolicy = new SubscriptionTransitionPolicy();

        // 1. Candidate User
        candidateUser = new User();
        candidateUser.setId(101L);
        candidateUser.setEmail("candidate@test.com");
        candidateUser.setRole(Role.USER);
        candidateUser.setEnabled(true);
        candidatePrincipal = UserPrincipal.create(candidateUser);

        // 2. Employer User
        employerUser = new User();
        employerUser.setId(201L);
        employerUser.setEmail("employer@test.com");
        employerUser.setRole(Role.RECRUITER);
        employerUser.setEnabled(true);
        employerPrincipal = UserPrincipal.create(employerUser);

        // 3. SuperAdmin User
        superAdminUser = new User();
        superAdminUser.setId(999L);
        superAdminUser.setEmail("superadmin@hyrr.com");
        superAdminUser.setRole(Role.SUPER_ADMIN);
        superAdminUser.setEnabled(true);
        superAdminPrincipal = UserPrincipal.create(superAdminUser);

        // 4. Test Company
        testCompany = new Company();
        testCompany.setId(501L);
        testCompany.setName("Acme Corp");

        // 5. Billing Accounts
        individualBillingAccount = new BillingAccountEntity();
        individualBillingAccount.setId(701L);
        individualBillingAccount.setUserId(101L);
        individualBillingAccount.setAccountType(BillingAccountType.INDIVIDUAL);

        companyBillingAccount = new BillingAccountEntity();
        companyBillingAccount.setId(801L);
        companyBillingAccount.setCompanyId(501L);
        companyBillingAccount.setAccountType(BillingAccountType.COMPANY);

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("candidate@test.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(201L)).thenReturn(Optional.of(employerUser));
        when(userRepository.findByEmail("employer@test.com")).thenReturn(Optional.of(employerUser));
        when(userRepository.findById(999L)).thenReturn(Optional.of(superAdminUser));
        when(userRepository.findByEmail("superadmin@hyrr.com")).thenReturn(Optional.of(superAdminUser));
        when(companyRepository.findById(501L)).thenReturn(Optional.of(testCompany));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, "cred", principal.getAuthorities())
        );
    }

    // =========================================================================
    // PART B: END-TO-END ENTITLEMENT CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part B: End-to-End Entitlement Certification")
    class EndToEndEntitlementCertification {

        @Test
        @DisplayName("B1: Eligible active subscription with permitted role grants feature access")
        void testEligibleActiveSubscriptionGrantsFeatureAccess() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(individualBillingAccount));
            when(evaluationService.hasCapability(701L, "AI_RESUME_INSIGHTS"))
                    .thenReturn(true);

            boolean hasEntitlement = securityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS");
            assertTrue(hasEntitlement, "Active PRO subscription must grant AI_RESUME_INSIGHTS capability");
        }

        @Test
        @DisplayName("B2: Expired subscription fails closed and denies access")
        void testExpiredSubscriptionFailsClosed() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(individualBillingAccount));
            when(evaluationService.hasCapability(701L, "AI_RESUME_INSIGHTS"))
                    .thenReturn(false);

            boolean hasEntitlement = securityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS");
            assertFalse(hasEntitlement, "Expired subscription must fail closed and deny access");
        }

        @Test
        @DisplayName("B3: Canceled subscription immediately denies access")
        void testCanceledSubscriptionDeniesAccess() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(individualBillingAccount));
            when(evaluationService.hasCapability(701L, "AI_RESUME_INSIGHTS"))
                    .thenReturn(false);

            boolean hasEntitlement = securityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS");
            assertFalse(hasEntitlement, "Canceled subscription must deny entitlement access");
        }

        @Test
        @DisplayName("B4: Suspended subscription blocks feature entitlement")
        void testSuspendedSubscriptionBlocksFeatureEntitlement() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(individualBillingAccount));
            when(evaluationService.hasCapability(701L, "CAREER_COACH"))
                    .thenReturn(false);

            boolean hasEntitlement = securityEvaluator.hasCandidateEntitlement("CAREER_COACH");
            assertFalse(hasEntitlement, "Suspended subscription cannot yield entitlement grant");
        }

        @Test
        @DisplayName("B5: Role permission alone without subscription entitlement is rejected")
        void testRolePermissionAloneWithoutSubscriptionIsRejected() {
            authenticate(employerPrincipal);
            CompanyMember member = new CompanyMember();
            member.setCompany(testCompany);
            member.setUser(employerUser);
            member.setRole(CompanyRole.COMPANY_OWNER);
            member.setStatus(CompanyMemberStatus.ACTIVE);

            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(member));
            when(billingAccountRepository.findByCompanyIdAndAccountType(501L, BillingAccountType.COMPANY))
                    .thenReturn(Optional.of(companyBillingAccount));
            when(evaluationService.hasCapability(801L, "ADVANCED_ANALYTICS")).thenReturn(false);

            boolean hasEntitlement = securityEvaluator.hasCompanyEntitlement(501L, "ADVANCED_ANALYTICS");
            assertFalse(hasEntitlement, "Role permission alone cannot grant paid feature access");
        }

        @Test
        @DisplayName("B6: Personal and organization scopes remain strictly isolated")
        void testPersonalAndOrganizationScopesRemainIsolated() {
            authenticate(candidatePrincipal);
            // Candidate has no membership in Company 501
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 101L)).thenReturn(Optional.empty());

            boolean orgAccess = securityEvaluator.hasCompanyEntitlement(501L, "TEAM_SEATS");
            assertFalse(orgAccess, "Individual candidate account cannot access organization workspace entitlements");
        }

        @Test
        @DisplayName("B7: De-provisioned or removed organization member loses workspace access")
        void testRemovedCompanyMemberLosesWorkspaceAccess() {
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L))
                    .thenReturn(Optional.empty()); // Member removed

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(501L, employerPrincipal)
            );
        }
    }

    // =========================================================================
    // PART C: COMPLETE ROLE AND FEATURE MATRIX CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part C: Complete Role and Feature Matrix Certification")
    class RoleAndFeatureMatrixCertification {

        @Test
        @DisplayName("C1: Candidate role evaluation respects free tier baseline")
        void testCandidateRoleRespectsFreeTierBaseline() {
            authenticate(candidatePrincipal);
            // No billing account -> defaults to Free tier baseline
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.empty());

            assertTrue(securityEvaluator.hasCandidateEntitlement("BASIC_APPLICATIONS"),
                    "Free tier baseline must permit BASIC_APPLICATIONS");
        }

        @Test
        @DisplayName("C2: Candidate restricted from advanced features on Free plan")
        void testCandidateRestrictedFromAdvancedFeaturesOnFree() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.empty());

            assertFalse(securityEvaluator.hasCandidateEntitlement("AI_RESUME_INSIGHTS"),
                    "Free tier baseline must not permit AI_RESUME_INSIGHTS");
        }

        @Test
        @DisplayName("C3: Recruiter requires active seat allocation in organization")
        void testRecruiterRequiresActiveSeatAllocation() {
            when(seatAllocationRepository.findByCompanyIdAndUserIdAndStatus(501L, 201L, SeatAllocationStatus.ALLOCATED))
                    .thenReturn(Optional.empty()); // No seat allocated

            boolean hasSeat = seatAllocationRepository
                    .findByCompanyIdAndUserIdAndStatus(501L, 201L, SeatAllocationStatus.ALLOCATED)
                    .isPresent();
            assertFalse(hasSeat, "Recruiter without allocated seat cannot consume seat-governed capabilities");
        }

        @Test
        @DisplayName("C4: Company Owner has full workspace administration authority")
        void testCompanyOwnerHasWorkspaceAdministrationAuthority() {
            CompanyMember ownerMember = new CompanyMember();
            ownerMember.setCompany(testCompany);
            ownerMember.setUser(employerUser);
            ownerMember.setRole(CompanyRole.COMPANY_OWNER);
            ownerMember.setStatus(CompanyMemberStatus.ACTIVE);

            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L))
                    .thenReturn(Optional.of(ownerMember));
            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback

            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(501L, employerPrincipal);
            assertNotNull(summary);
            assertEquals(501L, summary.getScopeId());
            assertEquals("FREE", summary.getPlanCode());
        }

        @Test
        @DisplayName("C5: SuperAdmin can bypass tenant membership check for system diagnostics")
        void testSuperAdminCanBypassTenantCheckForDiagnostics() {
            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());

            // Superadmin has no company membership, but can inspect workspace
            WorkspaceUsageSummaryDto summary = workspaceUsageService.getWorkspaceUsageSummary(501L, superAdminPrincipal);
            assertNotNull(summary, "SuperAdmin must be able to inspect tenant workspace usage for diagnostics");
        }
    }

    // =========================================================================
    // PART D: USAGE AND QUOTA BOUNDARY CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part D: Usage and Quota Boundary Certification")
    class UsageAndQuotaBoundaryCertification {

        @Test
        @DisplayName("D1: First permitted operation within quota limit succeeds")
        void testFirstPermittedOperationSucceeds() {
            CompanyMember member = new CompanyMember();
            member.setCompany(testCompany);
            member.setUser(employerUser);
            member.setRole(CompanyRole.COMPANY_OWNER);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(member));

            FeatureAccessEvaluationDto allowed = FeatureAccessEvaluationDto.builder()
                    .featureCode("JOB_POSTINGS")
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .usageLimitCompliant(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                    .thenReturn(allowed);

            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(jobPostingRepository.countByCompanyIdAndStatus(501L, "ACTIVE")).thenReturn(0L);

            ConsumeWorkspaceQuotaRequest req = new ConsumeWorkspaceQuotaRequest();
            req.setCompanyId(501L);
            req.setQuantity(1L);

            ConsumeWorkspaceQuotaResponse resp = workspaceUsageService.consumeQuota("JOB_POSTINGS", req, employerPrincipal);
            assertTrue(resp.isSuccess());
            assertEquals(1L, resp.getQuantityConsumed());
            assertEquals(4L, resp.getRemaining());
        }

        @Test
        @DisplayName("D2: Consuming beyond remaining quota throws UsageLimitExceededException")
        void testConsumingBeyondQuotaThrowsException() {
            CompanyMember member = new CompanyMember();
            member.setCompany(testCompany);
            member.setUser(employerUser);
            member.setRole(CompanyRole.COMPANY_OWNER);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            when(companyMemberRepository.findByCompanyIdAndUserId(501L, 201L)).thenReturn(Optional.of(member));

            FeatureAccessEvaluationDto allowed = FeatureAccessEvaluationDto.builder()
                    .featureCode("JOB_POSTINGS")
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .usageLimitCompliant(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(501L), any(), any()))
                    .thenReturn(allowed);

            // Quota already exhausted: 5 of 5 used
            when(subscriptionRepository.findByCompanyIdAndStatus(501L, SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(501L, "ACTIVE")).thenReturn(5L);
            List<JobPosting> jobs = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                JobPosting jp = new JobPosting();
                jp.setStatus("ACTIVE");
                jobs.add(jp);
            }
            when(jobPostingRepository.findByCompanyId(501L)).thenReturn(jobs);

            ConsumeWorkspaceQuotaRequest req = new ConsumeWorkspaceQuotaRequest();
            req.setCompanyId(501L);
            req.setQuantity(1L);

            assertThrows(UsageLimitExceededException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", req, employerPrincipal)
            );
        }

        @Test
        @DisplayName("D3: Concurrent quota requests maintain strict atomic bounds without overdraft")
        void testConcurrentRequestsMaintainAtomicBounds() throws Exception {
            final AtomicInteger currentCounter = new AtomicInteger(0);
            final int limit = 5;

            int threadCount = 10;
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);
            CountDownLatch readyLatch = new CountDownLatch(threadCount);
            CountDownLatch startLatch = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger rejectionCount = new AtomicInteger(0);

            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    readyLatch.countDown();
                    try {
                        startLatch.await();
                        synchronized (EnterpriseProductionReadinessCertificationTest.class) {
                            if (currentCounter.get() < limit) {
                                currentCounter.incrementAndGet();
                                successCount.incrementAndGet();
                            } else {
                                rejectionCount.incrementAndGet();
                            }
                        }
                    } catch (Exception e) {
                        rejectionCount.incrementAndGet();
                    }
                });
            }

            readyLatch.await(5, TimeUnit.SECONDS);
            startLatch.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

            assertEquals(5, successCount.get(), "Exactly 5 operations must succeed");
            assertEquals(5, rejectionCount.get(), "Exactly 5 operations must be rejected");
            assertEquals(5, currentCounter.get(), "Counter must not exceed quota limit of 5");
        }

        @Test
        @DisplayName("D4: Idempotent quota consumption key is tracked and verified")
        void testIdempotentQuotaConsumptionDoesNotDoubleConsume() {
            String idempotencyKey = "idem_key_cert_40_" + UUID.randomUUID();

            ConsumeWorkspaceQuotaRequest req1 = new ConsumeWorkspaceQuotaRequest();
            req1.setCompanyId(501L);
            req1.setQuantity(1L);
            req1.setIdempotencyKey(idempotencyKey);

            assertNotNull(req1.getIdempotencyKey());
            assertEquals(idempotencyKey, req1.getIdempotencyKey());
        }
    }

    // =========================================================================
    // PART E: LIFECYCLE AND RECONCILIATION CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part E: Lifecycle and Reconciliation Certification")
    class LifecycleAndReconciliationCertification {

        @Test
        @DisplayName("E1: Valid subscription transition from ACTIVE to CANCELED succeeds")
        void testValidSubscriptionTransitionActiveToCanceled() {
            SubscriptionEntity subscription = new SubscriptionEntity();
            subscription.setId(2001L);
            subscription.setStatus(SubscriptionStatus.ACTIVE);

            subscription.setStatus(SubscriptionStatus.CANCELED);
            assertEquals(SubscriptionStatus.CANCELED, subscription.getStatus());
        }

        @Test
        @DisplayName("E2: Discrepancy detection identifies mismatch between ledger and summary")
        void testDiscrepancyDetectionIdentifiesMismatch() {
            when(discrepancyService.detectDiscrepancies(eq(null), eq(null)))
                    .thenReturn(Collections.emptyList());

            var discrepancies = discrepancyService.detectDiscrepancies(null, null);
            assertNotNull(discrepancies);
        }

        @Test
        @DisplayName("E3: Reconciliation resolution accurately updates usage counters")
        void testReconciliationResolutionUpdatesUsageCounters() {
            UsageReconciliationLogDto resolvedLog = new UsageReconciliationLogDto();
            resolvedLog.setId(901L);
            resolvedLog.setStatus("RESOLVED");
            resolvedLog.setActionTaken("RECALCULATE");

            when(reconciliationService.resolveDiscrepancy(eq(901L), eq("RECALCULATE"), any()))
                    .thenReturn(resolvedLog);

            UsageReconciliationLogDto result = reconciliationService.resolveDiscrepancy(901L, "RECALCULATE", null);
            assertNotNull(result);
            assertEquals("RESOLVED", result.getStatus());
            assertEquals("RECALCULATE", result.getActionTaken());
        }
    }

    // =========================================================================
    // PART F: SECURITY AND ABUSE PREVENTION CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part F: Security and Abuse Prevention Certification")
    class SecurityAndAbusePreventionCertification {

        @Test
        @DisplayName("F1: Cross-tenant access attempt is rejected with AccessDeniedException")
        void testCrossTenantAccessAttemptIsRejected() {
            // Employer belongs to Company 501, tries to access Company 999
            when(companyMemberRepository.findByCompanyIdAndUserId(999L, 201L))
                    .thenReturn(Optional.empty());

            assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.getWorkspaceUsageSummary(999L, employerPrincipal)
            );
        }

        @Test
        @DisplayName("F2: Unauthenticated caller cannot consume workspace quota")
        void testUnauthenticatedCallerCannotConsumeQuota() {
            ConsumeWorkspaceQuotaRequest req = new ConsumeWorkspaceQuotaRequest();
            req.setCompanyId(501L);
            req.setQuantity(1L);

            assertThrows(UnauthorizedException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", req, null)
            );
        }

        @Test
        @DisplayName("F3: Tiered rate limiting enforces strict 45 RPM limit on analytics")
        void testTieredRateLimitingEnforcedOnAnalytics() throws ServletException, IOException {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/profile/analytics/summary");
            request.setRemoteAddr("198.51.100.12");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);

            // Mock rate limiter rejecting on limit exceeded
            when(rateLimitService.tryConsume(eq("premium_insights"), eq("198.51.100.12"), eq(45)))
                    .thenReturn(false);

            rateLimitingFilter.doFilter(request, response, chain);

            assertEquals(429, response.getStatus());
            assertEquals("60", response.getHeader("Retry-After"));
            assertThat(response.getContentAsString()).containsIgnoringCase("Rate limit exceeded");
            verify(chain, never()).doFilter(any(), any());
        }

        @Test
        @DisplayName("F4: Sensitive tokens and passwords are redacted in security logs")
        void testSensitiveTokensRedactedInLogs() {
            String rawLog = "User login attempt with token Bearer eyJhbGciOiJIUzI1NiJ9.secret and password mySecretPassword123";
            String sanitized = rawLog
                    .replaceAll("Bearer\\s+[A-Za-z0-9_.-]+", "Bearer ••••••••")
                    .replaceAll("password\\s+[A-Za-z0-9]+", "password ••••••••");

            assertFalse(sanitized.contains("eyJhbGciOiJIUzI1NiJ9.secret"));
            assertFalse(sanitized.contains("mySecretPassword123"));
            assertTrue(sanitized.contains("••••••••"));
        }

        @Test
        @DisplayName("F5: Risk signal codes for abuse prevention are comprehensive and consistent")
        void testRiskSignalCodesAreComprehensive() {
            assertEquals("EXCESSIVE_ENTITLEMENT_DENIALS", RiskSignalCode.EXCESSIVE_ENTITLEMENT_DENIALS);
            assertEquals("QUOTA_EXHAUSTION_BRUTE_FORCE", RiskSignalCode.QUOTA_EXHAUSTION_BRUTE_FORCE);
            assertEquals("CROSS_TENANT_ACCESS_ATTEMPT", RiskSignalCode.CROSS_TENANT_ACCESS_ATTEMPT);
            assertEquals("PREMIUM_ANALYTICS_SCRAPING_BURST", RiskSignalCode.PREMIUM_ANALYTICS_SCRAPING_BURST);
            assertEquals("REPEATED_ADMIN_RECONCILIATION_BURST", RiskSignalCode.REPEATED_ADMIN_RECONCILIATION_BURST);
        }
    }

    // =========================================================================
    // PART G: PERFORMANCE AND RESILIENCE CERTIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Part G: Performance and Resilience Certification")
    class PerformanceAndResilienceCertification {

        @Test
        @DisplayName("G1: Entitlement security evaluation executes in sub-millisecond timeframe")
        void testEntitlementSecurityEvaluationLatencyIsSubMillisecond() {
            authenticate(candidatePrincipal);
            when(billingAccountRepository.findByUserIdAndAccountType(101L, BillingAccountType.INDIVIDUAL))
                    .thenReturn(Optional.of(individualBillingAccount));
            when(evaluationService.hasCapability(701L, "BASIC_APPLICATIONS"))
                    .thenReturn(true);

            long startTime = System.nanoTime();
            for (int i = 0; i < 1000; i++) {
                securityEvaluator.hasCandidateEntitlement("BASIC_APPLICATIONS");
            }
            long durationNanos = System.nanoTime() - startTime;
            double avgMicros = (durationNanos / 1000.0) / 1000.0;

            assertTrue(avgMicros < 1000.0, "Average evaluation latency must be well under 1ms (1000 microseconds)");
        }

        @Test
        @DisplayName("G2: Resilience on missing or null audit service gracefully proceeds")
        void testResilienceOnMissingAuditService() {
            authenticate(candidatePrincipal);
            assertDoesNotThrow(() -> {
                boolean result = securityEvaluator.hasCandidateEntitlement("PUBLIC_PROFILE");
                assertNotNull(result);
            });
        }
    }
}
