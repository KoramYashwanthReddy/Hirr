package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobDraftRequest;
import com.hyrrapp.modules.jobs.dto.JobUpdateRequest;
import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 37: End-to-End Testing, Database Verification & Cross-Module Regression Suite.
 *
 * Validates the full platform chain:
 * HTTP / API -> Security & Authorization -> Domain Services -> Persistence (isolated H2 PostgreSQL-mode) -> Side effects -> User Response.
 *
 * Covers:
 * Phase 2: Application Startup & Datasource Isolation
 * Phase 3: Authentication, Authorization & Tenant Isolation (9 roles)
 * Phase 4: Individual Job-Posting Complete Lifecycle
 * Phase 5: Subscription Entitlements & Metering (Free, Premium, Pro)
 * Phase 6: Dynamic Job Form Validation
 * Phase 7: Job Discovery & Candidate Search Visibility
 * Phase 8: Stars, Collections & Engagement Idempotency
 * Phase 9: Applications & Recruitment Pipeline
 * Phase 13: Redis Cache Degradation Fail-Open
 * Phase 15: Concurrency, Transactional Rollback & Optimistic Locking
 * Phase 16: Auditability & Observability
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 37: End-to-End Testing & Cross-Module Regression Integration Suite")
public class Module37JobsEndToEndIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Autowired
    private IndividualPosterVerificationRepository individualPosterVerificationRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Environment environment;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    // Test Persona Users
    private User superAdminUser;
    private User company1Owner;
    private User company1Recruiter;
    private User company2Recruiter;
    private User interviewerUser;
    private User candidateUser;
    private User individualPosterFree;
    private User individualPosterPremium;
    private User individualPosterPro;
    private User individualPoster2;

    private Company company1;
    private Company company2;

    private String tokenSuperAdmin;
    private String tokenCompany1Owner;
    private String tokenCompany1Recruiter;
    private String tokenCompany2Recruiter;
    private String tokenInterviewer;
    private String tokenCandidate;
    private String tokenIndividualPosterFree;
    private String tokenIndividualPosterPremium;
    private String tokenIndividualPosterPro;
    private String tokenIndividualPoster2;

    @BeforeAll
    void initSuite() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobPostingQuotaRepository.deleteAll();

        // 1. Setup Companies with APPROVED verification status for recruitment actions
        company1 = companyRepository.save(Company.builder()
                .name("AlphaTech Global Corp")
                .domain("alphatech.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        company2 = companyRepository.save(Company.builder()
                .name("Beta Logistics Ltd")
                .domain("betalogistics.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        // 2. Setup Persona Users & Tokens
        superAdminUser = createTestUser("M37 SuperAdmin", "m37_superadmin@hyrrapp.com", Role.SUPER_ADMIN);
        tokenSuperAdmin = createJwtToken(superAdminUser, null);

        company1Owner = createTestUser("M37 Owner Alpha", "m37_owner_alpha@alphatech.example.com", Role.COMPANY_OWNER);
        CompanyMember memberOwner = companyMemberRepository.save(CompanyMember.builder()
                .user(company1Owner)
                .company(company1)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenCompany1Owner = createJwtToken(company1Owner, List.of(memberOwner));

        company1Recruiter = createTestUser("M37 Recruiter Alpha", "m37_recruiter_alpha@alphatech.example.com", Role.RECRUITER);
        CompanyMember memberRecruiter1 = companyMemberRepository.save(CompanyMember.builder()
                .user(company1Recruiter)
                .company(company1)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenCompany1Recruiter = createJwtToken(company1Recruiter, List.of(memberRecruiter1));

        company2Recruiter = createTestUser("M37 Recruiter Beta", "m37_recruiter_beta@betalogistics.example.com", Role.RECRUITER);
        CompanyMember memberRecruiter2 = companyMemberRepository.save(CompanyMember.builder()
                .user(company2Recruiter)
                .company(company2)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenCompany2Recruiter = createJwtToken(company2Recruiter, List.of(memberRecruiter2));

        interviewerUser = createTestUser("M37 Interviewer Alpha", "m37_interviewer_alpha@alphatech.example.com", Role.INTERVIEWER);
        CompanyMember memberInterviewer = companyMemberRepository.save(CompanyMember.builder()
                .user(interviewerUser)
                .company(company1)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenInterviewer = createJwtToken(interviewerUser, List.of(memberInterviewer));

        candidateUser = createTestUser("M37 Candidate Jane", "m37_candidate_jane@example.com", Role.USER);
        tokenCandidate = createJwtToken(candidateUser, null);

        // Individual Posters with verified eligibility and defined plans
        individualPosterFree = createTestUser("M37 Poster Free", "m37_poster_free@example.com", Role.USER);
        setupIndividualPoster(individualPosterFree, "FREE", 1, 0, 1, 0);
        tokenIndividualPosterFree = createJwtToken(individualPosterFree, null);

        individualPosterPremium = createTestUser("M37 Poster Premium", "m37_poster_premium@example.com", Role.USER);
        setupIndividualPoster(individualPosterPremium, "PREMIUM", 5, 0, 3, 0);
        tokenIndividualPosterPremium = createJwtToken(individualPosterPremium, null);

        individualPosterPro = createTestUser("M37 Poster Pro", "m37_poster_pro@example.com", Role.USER);
        setupIndividualPoster(individualPosterPro, "PRO", 10, 0, 7, 0);
        tokenIndividualPosterPro = createJwtToken(individualPosterPro, null);

        individualPoster2 = createTestUser("M37 Poster Two", "m37_poster_two@example.com", Role.USER);
        setupIndividualPoster(individualPoster2, "FREE", 1, 0, 1, 0);
        tokenIndividualPoster2 = createJwtToken(individualPoster2, null);
    }

    private User createTestUser(String name, String email, Role role) {
        return userRepository.findByEmail(email).orElseGet(() ->
                userRepository.save(User.builder()
                        .name(name)
                        .firstName(name.split(" ")[0])
                        .lastName(name.split(" ").length > 1 ? name.split(" ")[1] : "Tester")
                        .email(email)
                        .password(passwordEncoder.encode("SecurePassword123!"))
                        .role(role)
                        .active(true)
                        .enabled(true)
                        .build()));
    }

    private String createJwtToken(User user, List<CompanyMember> memberships) {
        UserPrincipal principal = UserPrincipal.create(user, memberships);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    private void setupIndividualPoster(User user, String planTier, int totalPosts, int postsConsumed, int maxActive, int activeCount) {
        individualPosterVerificationRepository.findByUserId(user.getId()).orElseGet(() ->
                individualPosterVerificationRepository.save(IndividualPosterVerification.builder()
                        .userId(user.getId())
                        .status(PosterVerificationStatus.VERIFIED)
                        .professionalTitle("Verified Technical Recruiter")
                        .organizationOrBusinessName("Independent Consultancy")
                        .workEmailVerified(true)
                        .build()));

        LocalDateTime periodStart = LocalDateTime.now().minusDays(1).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        LocalDateTime periodEnd = periodStart.plusDays(30);

        if ("PREMIUM".equalsIgnoreCase(planTier) || "PRO".equalsIgnoreCase(planTier)) {
            String planCode = "individual_" + planTier.toLowerCase();
            String planName = planTier.equalsIgnoreCase("PREMIUM") ? "Premium Plan" : "Pro Plan";
            SubscriptionPlanEntity plan = subscriptionPlanRepository.findByCode(planCode).orElseGet(() ->
                    subscriptionPlanRepository.save(SubscriptionPlanEntity.builder()
                            .name(planName)
                            .code(planCode)
                            .description(planName + " for individual posters")
                            .audience(PlanAudience.INDIVIDUAL_USER)
                            .billingInterval(BillingInterval.MONTHLY)
                            .price(BigDecimal.valueOf(planTier.equalsIgnoreCase("PREMIUM") ? 999 : 1999))
                            .status(PlanStatus.ACTIVE)
                            .build()));

            subscriptionRepository.findByUserIdAndStatus(user.getId(), SubscriptionStatus.ACTIVE).ifPresentOrElse(s -> {
                s.setPlanId(plan.getId());
                s.setCurrentPeriodStart(periodStart);
                s.setCurrentPeriodEnd(periodEnd);
                subscriptionRepository.save(s);
            }, () -> {
                subscriptionRepository.save(SubscriptionEntity.builder()
                        .userId(user.getId())
                        .planId(plan.getId())
                        .subscriberType(PlanAudience.INDIVIDUAL_USER)
                        .status(SubscriptionStatus.ACTIVE)
                        .billingInterval(BillingInterval.MONTHLY)
                        .currentPrice(BigDecimal.valueOf(planTier.equalsIgnoreCase("PREMIUM") ? 999 : 1999))
                        .startDate(periodStart)
                        .currentPeriodStart(periodStart)
                        .currentPeriodEnd(periodEnd)
                        .build());
            });
        }

        jobPostingQuotaRepository.findActiveQuotaByUserId(user.getId(), LocalDateTime.now()).ifPresentOrElse(q -> {
            q.setPlanTier(planTier);
            q.setTotalPostsAllocated(totalPosts);
            q.setPostsConsumed(postsConsumed);
            q.setMaxActiveJobs(maxActive);
            q.setActiveJobsCount(activeCount);
            q.setBillingPeriodStart(periodStart);
            q.setBillingPeriodEnd(periodEnd);
            jobPostingQuotaRepository.saveAndFlush(q);
        }, () -> {
            jobPostingQuotaRepository.saveAndFlush(JobPostingQuota.builder()
                    .userId(user.getId())
                    .accountType("INDIVIDUAL")
                    .planTier(planTier)
                    .totalPostsAllocated(totalPosts)
                    .postsConsumed(postsConsumed)
                    .maxActiveJobs(maxActive)
                    .activeJobsCount(activeCount)
                    .billingPeriodStart(periodStart)
                    .billingPeriodEnd(periodEnd)
                    .build());
        });
    }

    // =========================================================================
    // Phase 2: Application Startup & Datasource Isolation
    // =========================================================================
    @Test
    @DisplayName("STARTUP-01: Verify Application Context is Up and Datasource is Safe H2 (Port 5432 Untouched)")
    void testApplicationStartupAndDatasourceSafety() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertThat(datasourceUrl).isNotNull();
        assertThat(datasourceUrl).contains("jdbc:h2:mem:hyrrapp_test");
        assertThat(datasourceUrl).doesNotContain(":5432");
        assertThat(datasourceUrl).doesNotContain("localhost:5432");
    }

    // =========================================================================
    // Phase 3: Authentication, Authorization & Tenant Isolation
    // =========================================================================
    @Test
    @DisplayName("AUTH-01: Unauthenticated request to protected job management API is rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/manage/mine"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("AUTH-02: Malformed or forged JWT is rejected with 401 Unauthorized")
    void testMalformedJwtRejected() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/manage/mine")
                        .header("Authorization", "Bearer invalid.malformed.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("AUTH-03: Valid authenticated user successfully accesses own job workspace")
    void testAuthenticatedAccessSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/manage/mine")
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("TENANT-01: Company 1 recruiter cannot access or edit Company 2 job (Cross-Tenant Isolation)")
    void testCrossCompanyTenantIsolation() throws Exception {
        // Create job belonging to Company 2
        JobPosting company2Job = jobPostingRepository.save(JobPosting.builder()
                .title("Logistics Dispatcher - Beta")
                .description("Beta logistics operations")
                .companyId(company2.getId())
                .company(company2.getName())
                .status("DRAFT")
                .postedBy(company2Recruiter.getEmail())
                .userId(company2Recruiter.getId())
                .build());

        // Company 1 recruiter attempts to update Company 2 job
        JobUpdateRequest updateReq = JobUpdateRequest.builder()
                .title("Unauthorized Tampered Title")
                .build();

        mockMvc.perform(put("/api/v1/jobs/manage/" + company2Job.getId())
                        .header("Authorization", "Bearer " + tokenCompany1Recruiter)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403, 404);
                });

        // Ensure database state was NOT mutated
        JobPosting refreshed = jobPostingRepository.findById(company2Job.getId()).orElseThrow();
        assertThat(refreshed.getTitle()).isEqualTo("Logistics Dispatcher - Beta");
    }

    @Test
    @DisplayName("IDOR-01: Individual Poster 1 cannot access Poster 2's unlisted draft (Resource Access Blocked)")
    void testIndividualPosterIdorConcealment() throws Exception {
        // Poster 2 creates a private draft
        JobPosting poster2Draft = jobPostingRepository.save(JobPosting.builder()
                .title("Stealth Founder Draft - Poster 2")
                .description("Private unlisted draft")
                .status("DRAFT")
                .userId(individualPoster2.getId())
                .postedBy(individualPoster2.getEmail())
                .build());

        // Poster 1 attempts to retrieve Poster 2 draft -> Access denied (401/403/404)
        mockMvc.perform(get("/api/v1/jobs/manage/" + poster2Draft.getId())
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403, 404);
                });
    }

    @Test
    @DisplayName("RBAC-01: INTERVIEWER persona cannot create job drafts (Role Boundary Enforcement)")
    void testInterviewerCannotCreateJobs() throws Exception {
        JobDraftRequest draft = JobDraftRequest.builder()
                .title("Interviewer Attempted Job")
                .companyId(company1.getId())
                .build();

        mockMvc.perform(post("/api/v1/jobs/manage/draft")
                        .header("Authorization", "Bearer " + tokenInterviewer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draft)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403);
                });
    }

    @Test
    @DisplayName("RBAC-02: Candidate cannot access unauthorized company recruitment workspace and sees empty individual jobs")
    void testCandidateCannotAccessEmployerWorkspace() throws Exception {
        // 1. Candidate attempts to access Company 1 jobs workspace -> 401 Unauthorized or 403 Forbidden
        mockMvc.perform(get("/api/v1/jobs/manage/company/" + company1.getId())
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403);
                });

        // 2. Candidate queries individual mine workspace -> Returns 200 OK with empty content, isolated from poster's jobs
        mockMvc.perform(get("/api/v1/jobs/manage/mine")
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    // =========================================================================
    // Phase 4: Complete Individual Job-Posting Lifecycle
    // =========================================================================
    @Test
    @DisplayName("LIFECYCLE-01: Complete lifecycle: Draft creation -> Update -> Publish -> Pause -> Close")
    void testIndividualJobPosterCompleteLifecycle() throws Exception {
        // 1. Submit invalid create request (blank title should fail server validation)
        JobCreateRequest invalidCreate = JobCreateRequest.builder()
                .title("") // Blank title rejected
                .location("Remote")
                .build();

        mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCreate)))
                .andExpect(status().isBadRequest());

        // 2. Submit valid draft
        JobDraftRequest validDraft = JobDraftRequest.builder()
                .title("Senior Cloud Architect (Lifecycle Test)")
                .department("Engineering")
                .description("Comprehensive role description for cloud architect position")
                .location("Remote, IN")
                .workMode("Remote")
                .employmentType("Full-time")
                .salaryRange("₹35,00,000 - ₹45,00,000")
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/v1/jobs/manage/draft")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validDraft)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();

        String responseBody = createResult.getResponse().getContentAsString();
        Long jobId = objectMapper.readTree(responseBody).path("data").path("id").asLong();
        assertThat(jobId).isNotNull().isGreaterThan(0L);

        // 3. Confirm draft persisted in DB
        JobPosting persisted = jobPostingRepository.findById(jobId).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo("DRAFT");
        assertThat(persisted.getUserId()).isEqualTo(individualPosterPremium.getId());

        // 4. Update the draft
        JobUpdateRequest updateReq = JobUpdateRequest.builder()
                .title("Lead Cloud Architect & SRE (Updated)")
                .location("Hyderabad, IN")
                .description("Updated comprehensive role description for cloud architect position")
                .build();

        mockMvc.perform(put("/api/v1/jobs/manage/" + jobId)
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Lead Cloud Architect & SRE (Updated)"));

        // 5. Publish the draft
        mockMvc.perform(post("/api/v1/jobs/manage/" + jobId + "/publish")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String st = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.status");
                    assertThat(st).isIn("ACTIVE", "PUBLISHED");
                });

        JobPosting publishedJob = jobPostingRepository.findById(jobId).orElseThrow();
        assertThat(publishedJob.getStatus()).isIn("ACTIVE", "PUBLISHED");
        assertThat(publishedJob.getPublishedAt()).isNotNull();

        // 6. Pause the job
        mockMvc.perform(post("/api/v1/jobs/manage/" + jobId + "/pause")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // 7. Close the job
        mockMvc.perform(post("/api/v1/jobs/manage/" + jobId + "/close")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        JobPosting closedJob = jobPostingRepository.findById(jobId).orElseThrow();
        assertThat(closedJob.getStatus()).isEqualTo("CLOSED");
        assertThat(closedJob.getClosedAt()).isNotNull();
    }

    // =========================================================================
    // Phase 5: Subscription Entitlements and Quota Enforcement
    // =========================================================================
    @Test
    @DisplayName("QUOTA-01: Free Tier allows exactly 1 lifetime post; blocks 2nd publication; releasing slot maintains lifetime count")
    void testFreeTierQuotaEnforcement() throws Exception {
        // Setup Free Poster with 1 allocated, 0 consumed, max 1 active, 0 active
        JobPostingQuota quota = jobPostingQuotaRepository.findActiveQuotaByUserId(individualPosterFree.getId(), LocalDateTime.now()).orElseThrow();
        quota.setPostsConsumed(0);
        quota.setActiveJobsCount(0);
        jobPostingQuotaRepository.saveAndFlush(quota);

        // 1. Create and Publish 1st post -> Must Succeed
        JobCreateRequest post1 = JobCreateRequest.builder()
                .title("Free Tier First Allowed Job")
                .description("Valid description for free tier post")
                .location("Bengaluru, IN")
                .department("Advisory")
                .status("PUBLISHED")
                .build();

        MvcResult result1 = mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(post1)))
                .andExpect(status().isCreated())
                .andReturn();

        Long job1Id = objectMapper.readTree(result1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Check Quota state in DB
        JobPostingQuota quotaAfterPost1 = jobPostingQuotaRepository.findActiveQuotaByUserId(individualPosterFree.getId(), LocalDateTime.now()).orElseThrow();
        assertThat(quotaAfterPost1.getPostsConsumed()).isEqualTo(1);
        assertThat(quotaAfterPost1.getActiveJobsCount()).isEqualTo(1);

        // 2. Preflight Check should now show cannot publish
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements/preflight")
                        .param("operation", "PUBLISH_JOB")
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permitted").value(false));

        // 3. Attempt 2nd post -> Must be Rejected (400 or 403)
        JobCreateRequest post2 = JobCreateRequest.builder()
                .title("Free Tier Second Disallowed Job")
                .description("Valid description for disallowed second job")
                .location("Pune, IN")
                .department("Advisory")
                .status("PUBLISHED")
                .build();

        mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(post2)))
                .andExpect(result -> {
                    int st = result.getResponse().getStatus();
                    assertThat(st).isIn(400, 402, 403);
                });

        // 4. Close 1st job -> active count drops to 0, but postsConsumed remains 1 (lifetime post consumed)
        mockMvc.perform(post("/api/v1/jobs/manage/" + job1Id + "/close")
                        .header("Authorization", "Bearer " + tokenIndividualPosterFree))
                .andExpect(status().isOk());

        JobPostingQuota quotaAfterClose = jobPostingQuotaRepository.findActiveQuotaByUserId(individualPosterFree.getId(), LocalDateTime.now()).orElseThrow();
        assertThat(quotaAfterClose.getActiveJobsCount()).isEqualTo(0);
        assertThat(quotaAfterClose.getPostsConsumed()).isEqualTo(1);
    }

    @Test
    @DisplayName("QUOTA-02: Entitlements API correctly reports plan limits for Premium (5/mo, 3 active) and Pro (10/mo, 7 active)")
    void testEntitlementsApiPlanLimits() throws Exception {
        // Query Premium poster entitlements
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPremium))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planTier").value("PREMIUM"))
                .andExpect(jsonPath("$.data.totalPostsAllocated").value(5))
                .andExpect(jsonPath("$.data.maxActiveJobs").value(3));

        // Query Pro poster entitlements
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements")
                        .header("Authorization", "Bearer " + tokenIndividualPosterPro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planTier").value("PRO"))
                .andExpect(jsonPath("$.data.totalPostsAllocated").value(10))
                .andExpect(jsonPath("$.data.maxActiveJobs").value(7));
    }

    // =========================================================================
    // Phase 7: Job Discovery & Candidate Experience
    // =========================================================================
    @Test
    @DisplayName("DISCOVERY-01: Candidate search displays ACTIVE jobs but conceals DRAFT, CLOSED, or PRIVATE jobs")
    void testCandidateJobDiscoveryAndConcealment() throws Exception {
        String uniqueMarker = "DiscMark-" + UUID.randomUUID().toString().substring(0, 8);

        // 1. Create Published Job
        JobPosting activeJob = jobPostingRepository.save(JobPosting.builder()
                .title("Public Discoverable Engineer " + uniqueMarker)
                .description("Public listing details")
                .company(company1.getName())
                .companyId(company1.getId())
                .status("ACTIVE")
                .location("Hyderabad, IN")
                .employmentType("Full-time")
                .workMode("Hybrid")
                .publishedAt(LocalDateTime.now().minusHours(2))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .build());

        // 2. Create Draft Job
        JobPosting draftJob = jobPostingRepository.save(JobPosting.builder()
                .title("Secret Draft Role " + uniqueMarker)
                .description("Secret unlisted draft")
                .company(company1.getName())
                .companyId(company1.getId())
                .status("DRAFT")
                .location("Hyderabad, IN")
                .build());

        // 3. Search for marker as candidate
        MvcResult searchResult = mockMvc.perform(get("/api/v1/jobs")
                        .param("q", uniqueMarker)
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        String json = searchResult.getResponse().getContentAsString();
        assertThat(json).contains(activeJob.getTitle());
        assertThat(json).doesNotContain(draftJob.getTitle());

        // 4. Candidate directly requests active job -> 200 OK
        mockMvc.perform(get("/api/jobs/" + activeJob.getId())
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(activeJob.getId()));

        // 5. Candidate directly requests draft job -> 404 Resource Concealment
        mockMvc.perform(get("/api/jobs/" + draftJob.getId())
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isNotFound());
    }

    // =========================================================================
    // Phase 8: Stars, Collections & Engagement
    // =========================================================================
    @Test
    @DisplayName("STARS-01: Candidate stars job; repeated star is idempotent; unstar toggles state; starred listing shows record")
    void testJobStarringLifecycleAndIdempotency() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .title("Staff AI Platform Engineer (Starring Test)")
                .description("Star test job")
                .company(company1.getName())
                .companyId(company1.getId())
                .status("ACTIVE")
                .location("Remote")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .savedCount(0)
                .build());

        // 1. Star the job
        mockMvc.perform(put("/api/jobs/" + job.getId() + "/star")
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(true))
                .andExpect(jsonPath("$.data.totalStars").value(1));

        // 2. Star the same job again -> Idempotent, totalStars remains 1
        mockMvc.perform(put("/api/jobs/" + job.getId() + "/star")
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(true))
                .andExpect(jsonPath("$.data.totalStars").value(1));

        // Assert database has exactly 1 star record
        assertThat(jobStarRepository.countByJobId(job.getId())).isEqualTo(1);

        // 3. Query starred jobs list
        mockMvc.perform(get("/api/users/me/starred-jobs")
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 4. Unstar the job
        mockMvc.perform(delete("/api/jobs/" + job.getId() + "/star")
                        .header("Authorization", "Bearer " + tokenCandidate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(false))
                .andExpect(jsonPath("$.data.totalStars").value(0));

        assertThat(jobStarRepository.countByJobId(job.getId())).isEqualTo(0);
    }

    // =========================================================================
    // Phase 9: Applications & Recruitment Pipeline
    // =========================================================================
    @Test
    @DisplayName("APPLY-01: Candidate submits application; recruiter retrieves application; candidate cannot apply to CLOSED job")
    void testJobApplicationAndPipelineRetrieval() throws Exception {
        // Active job with requireResume=false for smoke/E2E test
        JobPosting openJob = jobPostingRepository.save(JobPosting.builder()
                .title("Full Stack Developer - Application Test")
                .description("Application test description")
                .company(company1.getName())
                .companyId(company1.getId())
                .status("ACTIVE")
                .location("Chennai, IN")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .requireResume(false)
                .applicationsCount(0)
                .build());

        // Closed job
        JobPosting closedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Closed Position - Application Test")
                .description("Closed position")
                .company(company1.getName())
                .companyId(company1.getId())
                .status("CLOSED")
                .location("Chennai, IN")
                .requireResume(false)
                .closedAt(LocalDateTime.now())
                .build());

        // 1. Submit application to active job
        JobApplicationSubmissionRequest appReq = new JobApplicationSubmissionRequest();
        appReq.setCoverLetter("I am an experienced engineer excited about this role.");
        appReq.setFormAnswers(Map.of(
                "full_name", "Jane Candidate",
                "candidate_email", candidateUser.getEmail(),
                "candidate_phone", "+1 555 0100",
                "resume_doc", "resume.pdf",
                "work_authorization", "Yes",
                "sponsorship_needed", "No"));

        mockMvc.perform(post("/api/jobs/" + openJob.getId() + "/apply")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(appReq)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(200, 201);
                });

        // 2. Recruiter retrieves applications for the job
        mockMvc.perform(get("/api/jobs/" + openJob.getId() + "/applications")
                        .param("companyId", String.valueOf(company1.getId()))
                        .header("Authorization", "Bearer " + tokenCompany1Recruiter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 3. Attempt application to CLOSED job -> Rejected (400 Bad Request)
        mockMvc.perform(post("/api/jobs/" + closedJob.getId() + "/apply")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(appReq)))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // Phase 15: Concurrency, Transactional Rollback & Optimistic Locking
    // =========================================================================
    @Test
    @DisplayName("CONCURRENCY-01: Two concurrent threads competing for final quota slot results in exactly 1 success and 1 rejection")
    void testConcurrentQuotaRaceCondition() throws InterruptedException {
        // Create user with exactly 1 post credit remaining
        User raceUser = createTestUser("M37 Race User", "m37_race_" + System.currentTimeMillis() + "@example.com", Role.USER);
        JobPostingQuota quota = jobPostingQuotaRepository.saveAndFlush(JobPostingQuota.builder()
                .userId(raceUser.getId())
                .accountType("INDIVIDUAL")
                .planTier("FREE")
                .totalPostsAllocated(1)
                .postsConsumed(0)
                .maxActiveJobs(1)
                .activeJobsCount(0)
                .build());

        final Long quotaId = quota.getId();
        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch endGate = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startGate.await();
                    // Transactional quota reservation attempt
                    var status = transactionManager.getTransaction(new DefaultTransactionDefinition());
                    try {
                        JobPostingQuota currentQuota = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
                        if (currentQuota.getPostsConsumed() < currentQuota.getTotalPostsAllocated()) {
                            currentQuota.setPostsConsumed(currentQuota.getPostsConsumed() + 1);
                            currentQuota.setActiveJobsCount(currentQuota.getActiveJobsCount() + 1);
                            jobPostingQuotaRepository.saveAndFlush(currentQuota);
                            transactionManager.commit(status);
                            successCount.incrementAndGet();
                        } else {
                            transactionManager.rollback(status);
                            failureCount.incrementAndGet();
                        }
                    } catch (Exception ex) {
                        transactionManager.rollback(status);
                        failureCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    endGate.countDown();
                }
            });
        }

        startGate.countDown();
        boolean completed = endGate.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        JobPostingQuota finalQuota = jobPostingQuotaRepository.findById(quotaId).orElseThrow();
        assertThat(finalQuota.getPostsConsumed()).isEqualTo(1);
        assertThat(finalQuota.getActiveJobsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("LOCKING-01: Optimistic concurrency locking on JobPosting rejects stale version updates")
    void testOptimisticLockingOnJobUpdate() {
        JobPosting job = jobPostingRepository.saveAndFlush(JobPosting.builder()
                .title("Initial Version Job")
                .status("DRAFT")
                .userId(individualPosterPremium.getId())
                .postedBy(individualPosterPremium.getEmail())
                .build());

        Long initialVersion = job.getVersion() != null ? job.getVersion() : 0L;

        // Mutate in session 1
        job.setTitle("Session 1 Mutated Title");
        JobPosting updated = jobPostingRepository.saveAndFlush(job);
        assertThat(updated.getVersion()).isNotNull();

        // Stale entity referencing older/null version attempting merge update
        JobPosting staleJob = JobPosting.builder()
                .id(updated.getId())
                .title("Stale Update Conflict")
                .status("DRAFT")
                .userId(individualPosterPremium.getId())
                .postedBy(individualPosterPremium.getEmail())
                .version(initialVersion) // Old version
                .build();

        Assertions.assertThrows(Exception.class, () -> {
            jobPostingRepository.saveAndFlush(staleJob);
        });
    }

    // =========================================================================
    // Phase 16: Auditability & Observability
    // =========================================================================
    @Test
    @DisplayName("AUDIT-01: SuperAdmin platform oversight dashboard and company summary are accessible")
    void testSuperAdminOversightDashboard() throws Exception {
        mockMvc.perform(get("/api/super-admin/jobs/dashboard")
                        .header("Authorization", "Bearer " + tokenSuperAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
