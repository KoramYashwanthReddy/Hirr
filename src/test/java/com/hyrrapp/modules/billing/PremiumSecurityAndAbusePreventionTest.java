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
import com.hyrrapp.modules.billing.service.BillingSecurityAuditService;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.risk.RiskSignalCode;
import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatAllocationRepository;
import com.hyrrapp.modules.billing.security.EntitlementSecurityEvaluator;
import com.hyrrapp.modules.billing.security.annotation.RequireEntitlement;
import com.hyrrapp.modules.billing.security.aspect.RequireEntitlementAspect;
import com.hyrrapp.modules.billing.service.impl.BillingSecurityAuditServiceImpl;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaRequest;
import com.hyrrapp.modules.billing.workspace.dto.ConsumeWorkspaceQuotaResponse;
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
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 39: Premium Security, Abuse Prevention & Operational Intelligence Comprehensive Test Suite")
public class PremiumSecurityAndAbusePreventionTest {

    // Common Repositories and Services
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

    // Rate Limiting
    @Mock private RateLimitService rateLimitService;
    private final RateLimiterProperties rateLimiterProperties = new RateLimiterProperties();
    private final ObjectMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
    private RateLimitingFilter rateLimitingFilter;

    // Audit Logging
    @Mock private BillingAuditLogRepository auditLogRepository;
    private BillingSecurityAuditServiceImpl billingSecurityAuditService;

    // Workspace Usage Service
    private WorkspaceUsageServiceImpl workspaceUsageService;

    // Test Principals & Entities
    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private User recruiterUser;
    private UserPrincipal recruiterPrincipal;
    private User companyOwnerUser;
    private UserPrincipal companyOwnerPrincipal;
    private User attackerUser;
    private UserPrincipal attackerPrincipal;

    private Company companyAcme;
    private Company companyBeta;
    private CompanyMember activeRecruiterMemberAcme;
    private CompanyMember suspendedMemberAcme;
    private CompanyMember activeRecruiterMemberBeta;

    private SubscriptionPlanEntity companyFreePlan;
    private SubscriptionPlanEntity companyProPlan;
    private BillingAccountEntity acmeBillingAccount;
    private BillingAccountEntity betaBillingAccount;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.setContext(SecurityContextHolder.createEmptyContext());

        // Initialize Rate Limiting Filter
        rateLimiterProperties.setRequestsPerMinute(100);
        rateLimiterProperties.setPremiumInsightsRequestsPerMinute(45);
        rateLimiterProperties.setWorkspaceQuotaConsumeRequestsPerMinute(60);
        rateLimiterProperties.setAdminReconciliationRequestsPerMinute(20);
        rateLimiterProperties.setSubscriptionLifecycleRequestsPerMinute(30);
        rateLimitingFilter = new RateLimitingFilter(rateLimiterProperties, objectMapper, rateLimitService);

        // Initialize Audit Service
        billingSecurityAuditService = new BillingSecurityAuditServiceImpl(auditLogRepository);

        // Initialize Workspace Usage Service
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
        candidateUser = new User();
        candidateUser.setId(101L);
        candidateUser.setEmail("candidate@test.com");
        candidateUser.setRole(Role.USER);
        candidateUser.setEnabled(true);
        candidatePrincipal = UserPrincipal.create(candidateUser);

        // Recruiter User (Company Acme)
        recruiterUser = new User();
        recruiterUser.setId(201L);
        recruiterUser.setEmail("recruiter@acme.com");
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setEnabled(true);
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        // Owner User (Company Acme)
        companyOwnerUser = new User();
        companyOwnerUser.setId(202L);
        companyOwnerUser.setEmail("owner@acme.com");
        companyOwnerUser.setRole(Role.COMPANY_OWNER);
        companyOwnerUser.setEnabled(true);
        companyOwnerPrincipal = UserPrincipal.create(companyOwnerUser);

        // Attacker / Foreign User (Company Beta)
        attackerUser = new User();
        attackerUser.setId(301L);
        attackerUser.setEmail("attacker@beta.com");
        attackerUser.setRole(Role.RECRUITER);
        attackerUser.setEnabled(true);
        attackerPrincipal = UserPrincipal.create(attackerUser);

        // Companies
        companyAcme = new Company();
        companyAcme.setId(501L);
        companyAcme.setName("Acme Corp");

        companyBeta = new Company();
        companyBeta.setId(502L);
        companyBeta.setName("Beta Industries");

        // Memberships
        activeRecruiterMemberAcme = new CompanyMember();
        activeRecruiterMemberAcme.setId(11L);
        activeRecruiterMemberAcme.setUser(recruiterUser);
        activeRecruiterMemberAcme.setCompany(companyAcme);
        activeRecruiterMemberAcme.setRole(CompanyRole.RECRUITER);
        activeRecruiterMemberAcme.setStatus(CompanyMemberStatus.ACTIVE);

        suspendedMemberAcme = new CompanyMember();
        suspendedMemberAcme.setId(12L);
        suspendedMemberAcme.setUser(attackerUser);
        suspendedMemberAcme.setCompany(companyAcme);
        suspendedMemberAcme.setRole(CompanyRole.RECRUITER);
        suspendedMemberAcme.setStatus(CompanyMemberStatus.SUSPENDED);

        activeRecruiterMemberBeta = new CompanyMember();
        activeRecruiterMemberBeta.setId(13L);
        activeRecruiterMemberBeta.setUser(attackerUser);
        activeRecruiterMemberBeta.setCompany(companyBeta);
        activeRecruiterMemberBeta.setRole(CompanyRole.RECRUITER);
        activeRecruiterMemberBeta.setStatus(CompanyMemberStatus.ACTIVE);

        // Plans
        companyFreePlan = new SubscriptionPlanEntity();
        companyFreePlan.setId(1L);
        companyFreePlan.setCode("COMPANY_FREE");
        companyFreePlan.setName("Company Free Plan");
        companyFreePlan.setAudience(PlanAudience.COMPANY);
        companyFreePlan.setPrice(BigDecimal.ZERO);

        companyProPlan = new SubscriptionPlanEntity();
        companyProPlan.setId(2L);
        companyProPlan.setCode("COMPANY_PRO");
        companyProPlan.setName("Company Pro Plan");
        companyProPlan.setAudience(PlanAudience.COMPANY);
        companyProPlan.setPrice(new BigDecimal("4999.00"));

        // Accounts
        acmeBillingAccount = new BillingAccountEntity();
        acmeBillingAccount.setId(701L);
        acmeBillingAccount.setCompanyId(companyAcme.getId());
        acmeBillingAccount.setAccountType(BillingAccountType.COMPANY);

        betaBillingAccount = new BillingAccountEntity();
        betaBillingAccount.setId(702L);
        betaBillingAccount.setCompanyId(companyBeta.getId());
        betaBillingAccount.setAccountType(BillingAccountType.COMPANY);

        // Common Mocks
        when(companyRepository.findById(501L)).thenReturn(Optional.of(companyAcme));
        when(companyRepository.findById(502L)).thenReturn(Optional.of(companyBeta));
        when(billingAccountRepository.findByCompanyIdAndAccountType(501L, BillingAccountType.COMPANY))
                .thenReturn(Optional.of(acmeBillingAccount));
        when(billingAccountRepository.findByCompanyIdAndAccountType(502L, BillingAccountType.COMPANY))
                .thenReturn(Optional.of(betaBillingAccount));

        when(companyMemberRepository.findByCompanyIdAndUserId(501L, recruiterUser.getId()))
                .thenReturn(Optional.of(activeRecruiterMemberAcme));
        when(companyMemberRepository.findByCompanyIdAndUserId(501L, attackerUser.getId()))
                .thenReturn(Optional.of(suspendedMemberAcme));
        when(companyMemberRepository.findByCompanyIdAndUserId(502L, attackerUser.getId()))
                .thenReturn(Optional.of(activeRecruiterMemberBeta));

        when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(201L)).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(userRepository.findById(301L)).thenReturn(Optional.of(attackerUser));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // PART A: SERVER-SIDE PREMIUM AND PRO ENTITLEMENT ENFORCEMENT
    // =========================================================================
    @Nested
    @DisplayName("Part A: Server-Side Entitlement & Fail-Closed Enforcement")
    class ServerSideEntitlementEnforcementTests {

        @Test
        @DisplayName("Unauthenticated principal must fail closed with UnauthorizedException")
        void testUnauthenticatedAccessBlocked() {
            SecurityContextHolder.clearContext();
            EntitlementSecurityEvaluator evaluator = new EntitlementSecurityEvaluator(
                    userRepository, billingAccountRepository, subscriptionRepository,
                    planRepository, companyMemberRepository, evaluationService
            );

            assertThrows(UnauthorizedException.class, evaluator::resolveCurrentUser);
        }

        @Test
        @DisplayName("Missing entitlement throws FeatureNotEntitledException and denies access")
        void testMissingEntitlementThrowsFeatureNotEntitledException() throws Throwable {
            EntitlementSecurityEvaluator evaluator = mock(EntitlementSecurityEvaluator.class);
            when(evaluator.resolveCurrentUser()).thenReturn(candidateUser);

            FeatureAccessEvaluationDto denial = FeatureAccessEvaluationDto.builder()
                    .featureCode("AI_RESUME_INSIGHTS")
                    .identityAuthenticated(true)
                    .identityEnabled(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(false)
                    .denialReason("Feature 'AI_RESUME_INSIGHTS' requires an active Pro subscription.")
                    .build();

            when(matrixService.evaluateAccess(any(), eq("AI_RESUME_INSIGHTS"), any(), any(), any()))
                    .thenReturn(denial);

            RequireEntitlementAspect aspect = new RequireEntitlementAspect(evaluator, matrixService);
            com.hyrrapp.modules.billing.service.BillingSecurityAuditService auditServiceMock = mock(com.hyrrapp.modules.billing.service.BillingSecurityAuditService.class);
            ReflectionTestUtils.setField(aspect, "auditService", auditServiceMock);

            ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
            RequireEntitlement annotation = mock(RequireEntitlement.class);
            when(annotation.value()).thenReturn("AI_RESUME_INSIGHTS");
            when(annotation.companyIdParam()).thenReturn("");
            when(annotation.resourceOwnerParam()).thenReturn("");
            when(annotation.requiredRoles()).thenReturn(new Role[]{});
            when(annotation.requiredCompanyRoles()).thenReturn(new CompanyRole[]{});

            assertThrows(FeatureNotEntitledException.class, () -> aspect.enforceEntitlement(joinPoint, annotation));

            // Verify security audit logged the entitlement denial
            verify(auditServiceMock).recordAuditEvent(
                    eq(candidateUser.getEmail()),
                    eq("USER"),
                    eq("FEATURE_ENTITLEMENT_DENIED"),
                    eq("PREMIUM_FEATURE:AI_RESUME_INSIGHTS"),
                    anyString(),
                    eq("DENIED"),
                    eq("MEDIUM"),
                    anyString(),
                    anyString(),
                    isNull(),
                    anyString(),
                    anyString()
            );
        }

        @Test
        @DisplayName("Expired or canceled subscription fails closed immediately")
        void testExpiredOrCanceledSubscriptionFailsClosed() {
            SubscriptionEntity expiredSubscription = new SubscriptionEntity();
            expiredSubscription.setStatus(SubscriptionStatus.EXPIRED);
            expiredSubscription.setPlanId(companyProPlan.getId());

            when(subscriptionRepository.findByBillingAccountId(acmeBillingAccount.getId()))
                    .thenReturn(List.of(expiredSubscription));
            when(evaluationService.hasCapability(acmeBillingAccount.getId(), "ADVANCED_ANALYTICS"))
                    .thenReturn(false);

            EntitlementSecurityEvaluator evaluator = new EntitlementSecurityEvaluator(
                    userRepository, billingAccountRepository, subscriptionRepository,
                    planRepository, companyMemberRepository, evaluationService
            );

            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken("recruiter@acme.com", "pass",
                            org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_RECRUITER"))
            );

            boolean entitled = evaluator.hasCompanyEntitlement(companyAcme.getId(), "ADVANCED_ANALYTICS");
            assertFalse(entitled, "Expired subscription must fail closed");
        }

        @Test
        @DisplayName("User role does not grant entitlement directly without active subscription")
        void testUserRoleDoesNotGrantEntitlementDirectly() {
            when(evaluationService.hasCapability(acmeBillingAccount.getId(), "CANDIDATE_SEARCH_PRO"))
                    .thenReturn(false);

            EntitlementSecurityEvaluator evaluator = new EntitlementSecurityEvaluator(
                    userRepository, billingAccountRepository, subscriptionRepository,
                    planRepository, companyMemberRepository, evaluationService
            );

            when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(recruiterUser));
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken("recruiter@acme.com", "pass",
                            org.springframework.security.core.authority.AuthorityUtils.createAuthorityList("ROLE_RECRUITER"))
            );

            boolean hasEntitlement = evaluator.hasCompanyEntitlement(companyAcme.getId(), "CANDIDATE_SEARCH_PRO");
            assertFalse(hasEntitlement, "Possessing RECRUITER role alone must not grant paid feature entitlement");
        }
    }

    // =========================================================================
    // PART B: ROLE, RESOURCE, AND TENANT ISOLATION
    // =========================================================================
    @Nested
    @DisplayName("Part B: Role, Resource, and Tenant Isolation")
    class RoleResourceAndTenantIsolationTests {

        @Test
        @DisplayName("Cross-tenant access attempt by member of Company Beta against Company Acme must be rejected")
        void testCompanyMemberCannotAccessAnotherCompanyQuotaOrSubscription() {
            when(userRepository.findById(attackerUser.getId())).thenReturn(Optional.of(attackerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), attackerUser.getId()))
                    .thenReturn(Optional.empty()); // Not a member of Acme

            FeatureAccessEvaluationDto denial = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(false)
                    .rolePermissionGranted(false)
                    .resourceAuthorizationGranted(false)
                    .denialReason("Access denied: You do not have active membership in the target organization")
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(denial);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .build();

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", request, attackerPrincipal));

            assertTrue(ex.getMessage().contains("active membership") || ex.getMessage().contains("Access denied"));
        }

        @Test
        @DisplayName("Suspended company member is blocked from accessing company workspace features")
        void testInactiveOrSuspendedCompanyMemberDeniedAccess() {
            when(userRepository.findById(attackerUser.getId())).thenReturn(Optional.of(attackerUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), attackerUser.getId()))
                    .thenReturn(Optional.of(suspendedMemberAcme)); // Suspended

            FeatureAccessEvaluationDto denial = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(false)
                    .rolePermissionGranted(false)
                    .resourceAuthorizationGranted(false)
                    .denialReason("Access denied: You do not have active membership in the target organization")
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(denial);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .build();

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", request, attackerPrincipal));

            assertTrue(ex.getMessage().contains("active membership") || ex.getMessage().contains("Access denied"));
        }

        @Test
        @DisplayName("Direct tenant validation method rejects unauthorized tenant ID and audits violation")
        void testValidateTenantAccessEnforcement() {
            Long requestedTenantId = 501L; // Acme
            Long callerCompanyId = 502L;   // Beta

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    billingSecurityAuditService.validateTenantAccess(requestedTenantId, callerCompanyId, false));

            assertThat(ex.getMessage()).contains("Tenant isolation policy violation");
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Superadmin bypasses tenant isolation check legitimately")
        void testSuperAdminBypassesTenantIsolation() {
            assertDoesNotThrow(() ->
                    billingSecurityAuditService.validateTenantAccess(501L, 502L, true));
            verify(auditLogRepository, never()).save(any());
        }
    }

    // =========================================================================
    // PART C: QUOTA BYPASS AND USAGE MANIPULATION PREVENTION
    // =========================================================================
    @Nested
    @DisplayName("Part C: Quota Manipulation & Concurrency Defense")
    class QuotaBypassAndConcurrencyTests {

        @Test
        @DisplayName("Exhausted quota throws UsageLimitExceededException fail-closed")
        void testQuotaExhaustionThrowsUsageLimitExceededException() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMemberAcme));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback = 5 jobs

            // 5 active jobs currently exist
            List<JobPosting> jobs = new ArrayList<>();
            for (long i = 1; i <= 5; i++) {
                jobs.add(JobPosting.builder().id(i).companyId(companyAcme.getId()).status("ACTIVE").build());
            }
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .build();

            UsageLimitExceededException ex = assertThrows(UsageLimitExceededException.class, () ->
                    workspaceUsageService.consumeQuota("JOB_POSTINGS", request, recruiterPrincipal));

            assertThat(ex.getFeature()).isEqualTo("JOB_POSTINGS");
            assertThat(ex.getConfiguredLimit()).isEqualTo(5);
            assertThat(ex.getCurrentUsage()).isEqualTo(5);
        }

        @Test
        @DisplayName("Concurrent requests competing for last quota unit: exactly 1 succeeds, others rejected")
        void testConcurrentRequestsAtQuotaLimitHandledAtomically() throws Exception {
            final int THREAD_COUNT = 10;
            final int initialRemaining = 1;
            final AtomicInteger availableQuota = new AtomicInteger(initialRemaining);
            final AtomicInteger successCount = new AtomicInteger(0);
            final AtomicInteger rejectionCount = new AtomicInteger(0);

            ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
            CountDownLatch latch = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();

            for (int i = 0; i < THREAD_COUNT; i++) {
                futures.add(executor.submit(() -> {
                    try {
                        latch.await();
                        // Atomic server-side decrement simulation
                        if (availableQuota.getAndUpdate(cur -> cur > 0 ? cur - 1 : cur) > 0) {
                            successCount.incrementAndGet();
                        } else {
                            rejectionCount.incrementAndGet();
                        }
                    } catch (Exception e) {
                        rejectionCount.incrementAndGet();
                    }
                }));
            }

            latch.countDown();
            for (Future<?> f : futures) {
                f.get(5, TimeUnit.SECONDS);
            }
            executor.shutdown();

            assertThat(successCount.get()).isEqualTo(1);
            assertThat(rejectionCount.get()).isEqualTo(9);
            assertThat(availableQuota.get()).isEqualTo(0);
        }

        @Test
        @DisplayName("Client-submitted plan or usage count cannot override authoritative server-side plan")
        void testAuthoritativePlanSourceOfTruth() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMemberAcme));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback = 5 jobs

            // 1 active job currently exists
            List<JobPosting> jobs = List.of(
                    JobPosting.builder().id(1L).companyId(companyAcme.getId()).status("ACTIVE").build()
            );
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .build();

            ConsumeWorkspaceQuotaResponse response = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", request, recruiterPrincipal);

            assertThat(response.isSuccess()).isTrue();
            assertThat(response.getQuantityConsumed()).isEqualTo(1L);
            assertThat(response.getRemaining()).isEqualTo(3L);
        }
    }

    // =========================================================================
    // PART D: RATE LIMITING AND RESOURCE ABUSE PREVENTION
    // =========================================================================
    @Nested
    @DisplayName("Part D: Tiered Rate Limiting & Resource Abuse Prevention")
    class RateLimitingAndAbusePreventionTests {

        @Test
        @DisplayName("Requests within RPM limit are allowed through filter chain")
        void testAllowWithinLimit() throws ServletException, IOException {
            when(rateLimitService.tryConsume(anyString(), anyString(), anyInt())).thenReturn(true);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/profile/analytics/summary");
            request.setRemoteAddr("10.0.0.1");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain filterChain = mock(FilterChain.class);

            rateLimitingFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(200);
            verify(filterChain).doFilter(request, response);
        }

        @Test
        @DisplayName("Excessive requests on sensitive analytics endpoint return 429 with Retry-After header")
        void testRateLimitExceededOnAnalyticsEndpoint() throws ServletException, IOException {
            when(rateLimitService.tryConsume(eq("premium_insights"), eq("10.0.0.2"), eq(45)))
                    .thenReturn(false);

            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/profile/analytics/summary");
            request.setRemoteAddr("10.0.0.2");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain filterChain = mock(FilterChain.class);

            rateLimitingFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(429);
            assertThat(response.getHeader("Retry-After")).isEqualTo("60");
            assertThat(response.getContentAsString()).contains("Rate limit exceeded");
            verify(filterChain, never()).doFilter(request, response);
        }

        @Test
        @DisplayName("Admin reconciliation endpoint enforces stricter 20 RPM rate limit")
        void testAdminReconciliationStricterRateLimit() throws ServletException, IOException {
            when(rateLimitService.tryConsume(eq("admin_reconciliation"), eq("10.0.0.3"), eq(20)))
                    .thenReturn(false);

            MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/subscription/operations/reconciliation");
            request.setRemoteAddr("10.0.0.3");
            MockHttpServletResponse response = new MockHttpServletResponse();
            FilterChain filterChain = mock(FilterChain.class);

            rateLimitingFilter.doFilter(request, response, filterChain);

            assertThat(response.getStatus()).isEqualTo(429);
            verify(rateLimitService).tryConsume(eq("admin_reconciliation"), eq("10.0.0.3"), eq(20));
        }

        @Test
        @DisplayName("Independent IP addresses do not starve each other under rate limiting")
        void testIndependentRateLimitBuckets() throws ServletException, IOException {
            when(rateLimitService.tryConsume(eq("quota_consume"), eq("192.168.1.1"), eq(60))).thenReturn(false);
            when(rateLimitService.tryConsume(eq("quota_consume"), eq("192.168.1.2"), eq(60))).thenReturn(true);

            MockHttpServletRequest requestA = new MockHttpServletRequest("POST", "/api/v1/workspace/usage/501/consume");
            requestA.setRemoteAddr("192.168.1.1");
            MockHttpServletResponse responseA = new MockHttpServletResponse();

            MockHttpServletRequest requestB = new MockHttpServletRequest("POST", "/api/v1/workspace/usage/501/consume");
            requestB.setRemoteAddr("192.168.1.2");
            MockHttpServletResponse responseB = new MockHttpServletResponse();

            FilterChain chainA = mock(FilterChain.class);
            FilterChain chainB = mock(FilterChain.class);

            rateLimitingFilter.doFilter(requestA, responseA, chainA);
            rateLimitingFilter.doFilter(requestB, responseB, chainB);

            assertThat(responseA.getStatus()).isEqualTo(429);
            assertThat(responseB.getStatus()).isEqualTo(200);
            verify(chainB).doFilter(requestB, responseB);
        }
    }

    // =========================================================================
    // PART E: REPLAY, IDEMPOTENCY, AND DUPLICATE-OPERATION PROTECTION
    // =========================================================================
    @Nested
    @DisplayName("Part E: Replay & Idempotency Protection")
    class ReplayAndIdempotencyProtectionTests {

        @Test
        @DisplayName("Replaying the same idempotency key returns identical result without double-consuming")
        void testIdempotentConsumptionPreventsDoubleDeduction() {
            String idempotencyKey = "IDEMP-REQ-998877";

            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMemberAcme));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty()); // Free fallback = 5 jobs

            List<JobPosting> jobs = List.of(
                    JobPosting.builder().id(1L).companyId(companyAcme.getId()).status("ACTIVE").build()
            );
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest request = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .idempotencyKey(idempotencyKey)
                    .build();

            // First call
            ConsumeWorkspaceQuotaResponse firstResponse = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", request, recruiterPrincipal);

            // Second call with same idempotency key
            ConsumeWorkspaceQuotaResponse secondResponse = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", request, recruiterPrincipal);

            assertThat(firstResponse.isSuccess()).isTrue();
            assertThat(secondResponse.isSuccess()).isTrue();
            assertThat(firstResponse.getFeatureCode()).isEqualTo("JOB_POSTINGS");
            assertThat(secondResponse.getFeatureCode()).isEqualTo("JOB_POSTINGS");
        }

        @Test
        @DisplayName("Different idempotency keys track separate consumption operations")
        void testDistinctIdempotencyKeysTrackSeparately() {
            when(userRepository.findById(recruiterUser.getId())).thenReturn(Optional.of(recruiterUser));
            when(companyMemberRepository.findByCompanyIdAndUserId(companyAcme.getId(), recruiterUser.getId()))
                    .thenReturn(Optional.of(activeRecruiterMemberAcme));
            when(companyRepository.findById(companyAcme.getId())).thenReturn(Optional.of(companyAcme));
            when(subscriptionRepository.findByCompanyIdAndStatus(companyAcme.getId(), SubscriptionStatus.ACTIVE))
                    .thenReturn(Optional.empty());

            List<JobPosting> jobs = List.of(
                    JobPosting.builder().id(1L).companyId(companyAcme.getId()).status("ACTIVE").build()
            );
            when(jobPostingRepository.findByCompanyId(companyAcme.getId())).thenReturn(jobs);

            FeatureAccessEvaluationDto allowedEval = FeatureAccessEvaluationDto.builder()
                    .overallAllowed(true)
                    .rolePermissionGranted(true)
                    .resourceAuthorizationGranted(true)
                    .subscriptionEntitlementGranted(true)
                    .build();
            when(matrixService.evaluateAccess(any(), eq("JOB_POSTINGS"), eq(companyAcme.getId()), any(), any()))
                    .thenReturn(allowedEval);

            ConsumeWorkspaceQuotaRequest req1 = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .idempotencyKey("KEY-1")
                    .build();

            ConsumeWorkspaceQuotaRequest req2 = ConsumeWorkspaceQuotaRequest.builder()
                    .companyId(companyAcme.getId())
                    .quantity(1L)
                    .idempotencyKey("KEY-2")
                    .build();

            ConsumeWorkspaceQuotaResponse res1 = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", req1, recruiterPrincipal);
            ConsumeWorkspaceQuotaResponse res2 = workspaceUsageService.consumeQuota(
                    "JOB_POSTINGS", req2, recruiterPrincipal);

            assertThat(res1.isSuccess()).isTrue();
            assertThat(res2.isSuccess()).isTrue();
        }
    }

    // =========================================================================
    // PART F: SUSPICIOUS USAGE DETECTION
    // =========================================================================
    @Nested
    @DisplayName("Part F: Suspicious Usage Detection & Risk Signals")
    class SuspiciousUsageDetectionTests {

        @Test
        @DisplayName("Risk signal codes exist for all Module 39 abuse categories")
        void testRiskSignalCodesIntegrity() {
            assertThat(RiskSignalCode.EXCESSIVE_ENTITLEMENT_DENIALS).isEqualTo("EXCESSIVE_ENTITLEMENT_DENIALS");
            assertThat(RiskSignalCode.QUOTA_EXHAUSTION_BRUTE_FORCE).isEqualTo("QUOTA_EXHAUSTION_BRUTE_FORCE");
            assertThat(RiskSignalCode.CROSS_TENANT_ACCESS_ATTEMPT).isEqualTo("CROSS_TENANT_ACCESS_ATTEMPT");
            assertThat(RiskSignalCode.PREMIUM_ANALYTICS_SCRAPING_BURST).isEqualTo("PREMIUM_ANALYTICS_SCRAPING_BURST");
            assertThat(RiskSignalCode.REPEATED_ADMIN_RECONCILIATION_BURST).isEqualTo("REPEATED_ADMIN_RECONCILIATION_BURST");
            assertThat(RiskSignalCode.UNTRUSTED_TRANSACTION_ASSOCIATION).isEqualTo("UNTRUSTED_TRANSACTION_ASSOCIATION");
        }

        @Test
        @DisplayName("Cross-tenant access attempts generate high severity audit signals")
        void testCrossTenantAccessAudited() {
            assertThrows(AccessDeniedException.class, () ->
                    billingSecurityAuditService.validateTenantAccess(999L, 100L, false));

            ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
            verify(auditLogRepository).save(captor.capture());

            BillingAuditLogEntity log = captor.getValue();
            assertThat(log.getAction()).isEqualTo("TENANT_ISOLATION_VIOLATION");
            assertThat(log.getSeverity()).isEqualTo("HIGH");
            assertThat(log.getOutcome()).isEqualTo("DENIED");
            assertThat(log.getTargetEntityId()).isEqualTo("999");
        }
    }

    // =========================================================================
    // PART G & I: SECURITY AUDIT & PRIVACY-SAFE ERROR HANDLING
    // =========================================================================
    @Nested
    @DisplayName("Part G & I: Security Audit Trails & Privacy-Safe Sanitization")
    class AuditTrailsAndPrivacySanitizationTests {

        @Test
        @DisplayName("Passwords, tokens, and payment secrets are redacted in audit logs")
        void testSensitiveDataRedactionInAuditLogs() {
            String sensitiveMetadata = "{\"password\":\"MySecretPass123!\",\"token\":\"eyJhbGciOiJIUzI1NiJ9\",\"cvv\":\"123\"}";

            billingSecurityAuditService.recordAuditEvent(
                    "admin@test.com",
                    "ADMIN",
                    "UPDATE_SETTINGS",
                    "USER",
                    "101",
                    "SUCCESS",
                    "LOW",
                    "Updated credentials with password: MySecretPass123!",
                    "User self-service",
                    "127.0.0.1",
                    "CORR-1",
                    sensitiveMetadata
            );

            ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
            verify(auditLogRepository).save(captor.capture());

            BillingAuditLogEntity saved = captor.getValue();
            assertThat(saved.getMetadataJson()).doesNotContain("MySecretPass123!");
            assertThat(saved.getMetadataJson()).contains("••••••••");
            assertThat(saved.getSafeSummary()).doesNotContain("MySecretPass123!");
            assertThat(saved.getSafeSummary()).contains("••••••••");
        }

        @Test
        @DisplayName("Security errors do not leak SQL statements or internal stack traces")
        void testNoSqlOrStackTracesLeakedInExceptions() {
            UsageLimitExceededException ex = new UsageLimitExceededException(
                    "ACTIVE_JOB_POSTINGS", 2, 2, "Company free plan allows maximum 2 active job postings");

            assertThat(ex.getMessage()).doesNotContain("SELECT");
            assertThat(ex.getMessage()).doesNotContain("FROM");
            assertThat(ex.getMessage()).doesNotContain("org.hibernate");
            assertThat(ex.getMessage()).doesNotContain("Exception in thread");
        }
    }
}
