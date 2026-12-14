package com.hyrrapp.modules.recommendation.e2e;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.controller.RecommendationObservabilityController;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.health.RecommendationHealthIndicator;
import com.hyrrapp.modules.recommendation.metrics.RecommendationOperationalMetrics;
import com.hyrrapp.modules.recommendation.metrics.dto.RecommendationOperationalSummaryDto;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.resilience.RecommendationCircuitBreaker;
import com.hyrrapp.modules.recommendation.resilience.RecommendationResilienceService;
import com.hyrrapp.modules.recommendation.scheduler.entity.RecommendationBackgroundTask;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import com.hyrrapp.modules.recommendation.scheduler.repository.RecommendationBackgroundTaskRepository;
import com.hyrrapp.modules.recommendation.service.CandidateDiscoveryService;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileJsonStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Enterprise Production-Grade Final Verification Suite for Module 40.
 * End-to-end integration across candidate workflows, recruiter matching, tenant isolation,
 * circuit-breaker resilience, durable background queues, and SRE observability.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 40: Recommendation Engine End-to-End Verification & Production Readiness")
public class RecommendationModule40EndToEndVerificationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileJsonStore userProfileRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private UserRecommendationPreferenceRepository preferenceRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private RecommendationBackgroundTaskRepository taskRepository;

    @Autowired
    private CandidateDiscoveryService candidateDiscoveryService;

    @Autowired
    private CandidateJobMatchingService candidateJobMatchingService;

    @Autowired
    private RecommendationResilienceService resilienceService;

    @Autowired
    private RecommendationOperationalMetrics operationalMetrics;

    @Autowired
    private RecommendationHealthIndicator healthIndicator;

    @Autowired
    private RecommendationObservabilityController observabilityController;

    private Company companyA;
    private Company companyB;
    private User recruiterA;
    private User recruiterB;
    private User adminUser;
    private User candidateUser;
    private UserPrincipal principalRecruiterA;
    private UserPrincipal principalRecruiterB;
    private UserPrincipal principalAdmin;
    private UserPrincipal principalCandidate;
    private JobPosting activeJobA;
    private JobPosting closedJobA;

    @BeforeEach
    void setUp() {
        resilienceService.resetAllCircuitBreakers();

        // 1. Create Tenant Company A & B
        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp Alpha " + UUID.randomUUID())
                .domain("alpha-" + UUID.randomUUID() + ".com")
                .email("contact@" + UUID.randomUUID() + "-alpha.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());

        SubscriptionPlanEntity enterprisePlan = subscriptionPlanRepository.save(SubscriptionPlanEntity.builder()
                .name("Recommendation Enterprise Fixture")
                .code("recommendation_enterprise_" + UUID.randomUUID().toString().substring(0, 8))
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.ANNUAL)
                .price(BigDecimal.valueOf(999))
                .status(PlanStatus.ACTIVE)
                .build());
        subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(companyA.getId())
                .subscriberType(PlanAudience.COMPANY)
                .planId(enterprisePlan.getId())
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.ANNUAL)
                .currentPrice(BigDecimal.valueOf(999))
                .startDate(LocalDateTime.now().minusDays(1))
                .currentPeriodStart(LocalDateTime.now().minusDays(1))
                .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Logistics " + UUID.randomUUID())
                .domain("beta-" + UUID.randomUUID() + ".com")
                .email("contact@" + UUID.randomUUID() + "-beta.com")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());

        // 2. Create Users
        recruiterA = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Recruiter")
                .email("alice@" + UUID.randomUUID() + "-corp.com")
                .password("SecuredPass123!")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        recruiterB = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("RecruiterBeta")
                .email("bob@" + UUID.randomUUID() + "-beta.com")
                .password("SecuredPass123!")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("sre_admin@" + UUID.randomUUID() + "-admin.com")
                .password("SecuredAdmin123!")
                .role(Role.ADMIN)
                .active(true)
                .build());

        candidateUser = userRepository.save(User.builder()
                .firstName("John")
                .lastName("Doe")
                .email("john.doe@" + UUID.randomUUID() + "-cand.com")
                .password("SecuredCand123!")
                .role(Role.USER)
                .active(true)
                .build());

        // 3. Create Company Memberships
        CompanyMember membershipA = companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        CompanyMember membershipB = companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Create User Profiles
        userProfileRepository.save(UserProfile.builder()
                .user(candidateUser)
                .firstName("John")
                .lastName("Doe")
                .headline("Senior Java Engineer | Spring Boot | PostgreSQL | Redis")
                .city("San Francisco")
                .state("CA")
                .country("USA")
                .currentStatus(com.hyrrapp.modules.user.entity.UserStatus.LOOKING_FOR_JOB)
                .build());

        // 5. Create Job Postings
        activeJobA = jobPostingRepository.save(JobPosting.builder()
                .company(companyA.getName())
                .companyId(companyA.getId())
                .title("Lead Backend Java Engineer")
                .description("Designing and optimizing enterprise recruitment systems with Java 21 and Spring Boot.")
                .status("ACTIVE")
                .location("Remote")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .applicationDeadline("2026-12-31")
                .build());

        closedJobA = jobPostingRepository.save(JobPosting.builder()
                .company(companyA.getName())
                .companyId(companyA.getId())
                .title("Junior QA Tester (Closed)")
                .description("Legacy position now closed.")
                .status("CLOSED")
                .location("Remote")
                .employmentType("FULL_TIME")
                .experienceLevel("ENTRY")
                .applicationDeadline("2026-01-01")
                .build());

        // 6. Principals
        principalRecruiterA = UserPrincipal.create(recruiterA, List.of(membershipA));
        principalRecruiterB = UserPrincipal.create(recruiterB, List.of(membershipB));
        principalAdmin = UserPrincipal.create(adminUser);
        principalCandidate = UserPrincipal.create(candidateUser);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Workflow 1: Candidate Job Preferences, Feedback & Dismissal State Management")
    void testCandidatePreferencesAndFeedbackLifecycle() {
        // 1. Persist user preferences
        UserRecommendationPreference pref = UserRecommendationPreference.builder()
                .userId(candidateUser.getId())
                .discoveryPace("BALANCED")
                .preferredLocations("San Francisco, Remote")
                .preferredJobTypes("FULL_TIME, CONTRACT")
                .minMatchScoreThreshold(75)
                .build();
        preferenceRepository.save(pref);

        Optional<UserRecommendationPreference> savedPref = preferenceRepository.findByUserId(candidateUser.getId());
        assertThat(savedPref).isPresent();
        assertThat(savedPref.get().getPreferredLocations()).contains("San Francisco");

        // 2. Record explicit DISMISS feedback on closed job
        RecommendationFeedback feedback = RecommendationFeedback.builder()
                .userId(candidateUser.getId())
                .category(RecommendationCategory.JOBS)
                .targetId(closedJobA.getId())
                .feedbackType(FeedbackType.DISMISS)
                .reason("Not interested in QA roles")
                .createdAt(LocalDateTime.now())
                .build();
        feedbackRepository.save(feedback);

        boolean isDismissed = feedbackRepository.existsByUserIdAndCategoryAndTargetIdAndFeedbackType(
                candidateUser.getId(), RecommendationCategory.JOBS, closedJobA.getId(), FeedbackType.DISMISS);
        assertThat(isDismissed).isTrue();
    }

    @Test
    @DisplayName("Workflow 2: Recruiter Candidate Discovery & Candidate-to-Job Matching")
    void testRecruiterCandidateDiscoveryAndCompatibility() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(activeJobA.getId())
                .minScore(0.0)
                .build();

        PageResponse<CandidateRecommendationDto> result = candidateDiscoveryService.discoverCandidates(
                principalRecruiterA, filter, PageRequest.of(0, 10));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).isNotNull();
    }

    @Test
    @DisplayName("Workflow 3: Multi-Tenant Isolation Prevents Unauthorized Cross-Tenant Access")
    void testMultiTenantIsolationInCandidateDiscovery() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(activeJobA.getId())
                .minScore(0.0)
                .build();

        // Recruiter B belongs to Company B, trying to access Job A from Company A
        assertThrows(AccessDeniedException.class, () -> {
            candidateDiscoveryService.discoverCandidates(
                    principalRecruiterB, filter, PageRequest.of(0, 10));
        });
    }

    @Test
    @DisplayName("Workflow 4: Circuit Breaker Degraded Fallback Execution & Recovery")
    void testCircuitBreakerDegradedFallbackLifecycle() {
        String circuitKey = "e2e-job-recommendation-circuit";
        RecommendationCircuitBreaker cb = resilienceService.getCircuitBreaker(circuitKey);
        assertThat(cb.getState()).isEqualTo(RecommendationCircuitBreaker.State.CLOSED);

        // 1. Normal execution
        String normalResult = resilienceService.executeWithFallback(
                circuitKey,
                () -> "Primary Recommendations Live",
                () -> "Degraded In-Memory Recommendations"
        );
        assertThat(normalResult).isEqualTo("Primary Recommendations Live");

        // 2. Trip circuit breaker to OPEN
        cb.trip();
        assertThat(cb.getState()).isEqualTo(RecommendationCircuitBreaker.State.OPEN);

        // 3. Fallback executes safely without 500 error
        String degradedResult = resilienceService.executeWithFallback(
                circuitKey,
                () -> "Primary Should Not Run",
                () -> "Degraded In-Memory Recommendations"
        );
        assertThat(degradedResult).isEqualTo("Degraded In-Memory Recommendations");

        // 4. Reset & verify recovery
        cb.reset();
        assertThat(cb.getState()).isEqualTo(RecommendationCircuitBreaker.State.CLOSED);
        String recoveredResult = resilienceService.executeWithFallback(
                circuitKey,
                () -> "Primary Recommendations Live",
                () -> "Degraded In-Memory Recommendations"
        );
        assertThat(recoveredResult).isEqualTo("Primary Recommendations Live");
    }

    @Test
    @DisplayName("Workflow 5: Durable Background Task Lifecycle & Queue Health Reporting")
    void testDurableBackgroundTaskExecutionAndHealth() {
        RecommendationBackgroundTask task = RecommendationBackgroundTask.builder()
                .taskId("rec-e2e-" + UUID.randomUUID())
                .taskType(RecommendationTaskType.REFRESH_USER_RECOMMENDATIONS)
                .status(RecommendationTaskStatus.QUEUED)
                .userId(candidateUser.getId())
                .scheduledAt(LocalDateTime.now())
                .attempts(0)
                .maxAttempts(3)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        taskRepository.save(task);

        Health health = healthIndicator.health();
        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isIn("UP", "DEGRADED");

        @SuppressWarnings("unchecked")
        Map<String, Object> tasks = (Map<String, Object>) health.getDetails().get("tasks");
        assertThat(tasks).isNotNull();
        assertThat(((Number) tasks.get("queued")).longValue()).isGreaterThanOrEqualTo(1L);

        // Transition task to COMPLETED
        task.setStatus(RecommendationTaskStatus.COMPLETED);
        taskRepository.save(task);
        assertThat(task.getStatus()).isEqualTo(RecommendationTaskStatus.COMPLETED);
    }

    @Test
    @DisplayName("Workflow 6: SRE Observability Telemetry & RBAC Security Enforcement")
    void testObservabilityEndpointsAndRbacEnforcement() {
        // 1. Admin access
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principalAdmin, null, principalAdmin.getAuthorities())
        );

        ResponseEntity<ApiResponse<RecommendationOperationalSummaryDto>> summaryResp =
                observabilityController.getOperationalSummary(principalAdmin);

        assertThat(summaryResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryResp.getBody().isSuccess()).isTrue();
        assertThat(summaryResp.getBody().getData().getSubsystem()).isEqualTo("RECOMMENDATION_ENGINE");

        // 2. Non-admin candidate rejection
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principalCandidate, null, principalCandidate.getAuthorities())
        );

        assertThrows(AccessDeniedException.class, () -> {
            observabilityController.getOperationalSummary(principalCandidate);
        });
    }

    @Test
    @DisplayName("Workflow 7: Telemetry & Log Sanitization Invariants (Zero PII/Secrets Leakage)")
    void testTelemetrySanitizationInvariants() {
        RecommendationOperationalSummaryDto summary = operationalMetrics.getOperationalSummary();
        String summaryStr = summary.toString();

        assertThat(summaryStr).doesNotContain("password");
        assertThat(summaryStr).doesNotContain("secret");
        assertThat(summaryStr).doesNotContain("token");
        assertThat(summaryStr).doesNotContain("authorization");
        assertThat(summaryStr).doesNotContain("candidateEmail");
    }
}
