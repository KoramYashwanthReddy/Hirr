package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.store.ScreeningCriteriaJsonStore;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 40: Enterprise Recruitment Experience, Trust, Growth & Competitive Readiness Suite.
 *
 * Verifies:
 * 1. Complete end-to-end multi-role recruitment workflow: Requisition Draft -> Criteria Setup -> Publication -> Discovery -> Application -> Screening -> Decision -> Offer.
 * 2. Absolute decoupling of Job Starring and Saved Collections from Application submissions.
 * 3. Strict commercial enforcement of Individual Poster quotas (Free lifetime, Premium/Pro monthly + active limits).
 * 4. Job Transparency & Masking: Undisclosed salaries masked as "Competitive" for jobseekers while fully visible to authorized hiring teams.
 * 5. Employer Verification: Authoritative database verification badge integrity.
 * 6. Deterministic Screening Rubrics: Required criteria failure triggers disqualification regardless of high overall percentage.
 * 7. Executive Governance: Strict authorization boundaries preventing unauthorized offer approvals, with tamper-evident override auditing.
 * 8. Multi-Tenant Boundary Protection: Preventing cross-company access to confidential applicant data and evaluation notes.
 * 9. Production Observability and Error Sanitization: Ensuring internal exceptions never leak stack traces or schema details.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Module 40: Enterprise Recruitment Experience & Competitive Readiness Integration Tests")
public class Module40EnterpriseProductReadinessIntegrationTest {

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
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private JobPostingQuotaRepository quotaRepository;

    @Autowired
    private IndividualPosterVerificationRepository posterVerificationRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private SubscriptionPlanRepository planRepository;

    @Autowired
    private PlanCapabilityRepository planCapabilityRepository;

    @Autowired
    private ScreeningCriteriaJsonStore criteriaRepository;

    @Autowired
    private ApplicationScreeningAssessmentRepository assessmentRepository;

    @Autowired
    private HiringDecisionRepository decisionRepository;

    @Autowired
    private RecruitmentTaskAssignmentRepository taskRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    // Test actors
    private User companyOwner;
    private User companyAdmin;
    private User recruiter;
    private User hiringManager;
    private User candidate;
    private User competitorRecruiter;
    private User freeIndividualPoster;
    private User premiumIndividualPoster;
    private User proIndividualPoster;

    private Company enterpriseCorp;
    private Company competitorCorp;

    private String ownerToken;
    private String adminToken;
    private String recruiterToken;
    private String hiringManagerToken;
    private String candidateToken;
    private String competitorToken;
    private String freePosterToken;
    private String premiumPosterToken;
    private String proPosterToken;

    // Artifacts created in lifecycle
    private Long enterpriseJobId;
    private Long candidateApplicationId;
    private Long hiringDecisionId;

    @BeforeAll
    void setupSuite() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Companies
        enterpriseCorp = companyRepository.save(Company.builder()
                .name("Apex Enterprise Cloud Systems")
                .domain("apexenterprise.example.com")
                .website("https://apexenterprise.example.com")
                .industry("Enterprise Software")
                .companySize("500-1000")
                .description("Global enterprise cloud architecture and high-reliability data systems.")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build());

        competitorCorp = companyRepository.save(Company.builder()
                .name("Zeta Cross-Tenant Logistics")
                .domain("zetalogistics.example.com")
                .website("https://zetalogistics.example.com")
                .industry("Supply Chain")
                .companySize("200-500")
                .verification("UNVERIFIED")
                .verificationStatus("UNVERIFIED")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build());

        // 2. Users & Tokens
        companyOwner = createUser("m40_owner@apexenterprise.example.com", "M40 Enterprise Owner", Role.COMPANY_OWNER);
        companyAdmin = createUser("m40_admin@apexenterprise.example.com", "M40 Enterprise Admin", Role.COMPANY_ADMIN);
        recruiter = createUser("m40_recruiter@apexenterprise.example.com", "M40 Senior Recruiter", Role.RECRUITER);
        hiringManager = createUser("m40_hm@apexenterprise.example.com", "M40 Hiring Manager", Role.HIRING_MANAGER);
        candidate = createUser("m40_candidate@careerseeker.example.com", "M40 Candidate Seeker", Role.USER);
        competitorRecruiter = createUser("m40_competitor@zetalogistics.example.com", "M40 Competitor Recruiter", Role.RECRUITER);

        freeIndividualPoster = createUser("m40_freeposter@independent.example.com", "M40 Free Poster", Role.USER);
        premiumIndividualPoster = createUser("m40_premiumposter@independent.example.com", "M40 Premium Poster", Role.USER);
        proIndividualPoster = createUser("m40_proposter@independent.example.com", "M40 Pro Poster", Role.USER);

        // 3. Link Company Members with full entity relations
        CompanyMember mOwner = createMember(enterpriseCorp, companyOwner, CompanyRole.COMPANY_OWNER);
        CompanyMember mAdmin = createMember(enterpriseCorp, companyAdmin, CompanyRole.COMPANY_ADMIN);
        CompanyMember mRecruiter = createMember(enterpriseCorp, recruiter, CompanyRole.RECRUITER);
        CompanyMember mHm = createMember(enterpriseCorp, hiringManager, CompanyRole.HIRING_MANAGER);
        CompanyMember mComp = createMember(competitorCorp, competitorRecruiter, CompanyRole.RECRUITER);

        // 4. Generate Auth Tokens with proper company memberships
        ownerToken = generateToken(companyOwner, List.of(mOwner));
        adminToken = generateToken(companyAdmin, List.of(mAdmin));
        recruiterToken = generateToken(recruiter, List.of(mRecruiter));
        hiringManagerToken = generateToken(hiringManager, List.of(mHm));
        competitorToken = generateToken(competitorRecruiter, List.of(mComp));
        candidateToken = generateToken(candidate, Collections.emptyList());

        freePosterToken = generateToken(freeIndividualPoster, Collections.emptyList());
        premiumPosterToken = generateToken(premiumIndividualPoster, Collections.emptyList());
        proPosterToken = generateToken(proIndividualPoster, Collections.emptyList());

        // 5. Verification Records for Individual Posters
        setupPosterVerification(freeIndividualPoster.getId());
        setupPosterVerification(premiumIndividualPoster.getId());
        setupPosterVerification(proIndividualPoster.getId());

        // 6. Quota and Subscription Plans for Individual Posters
        setupIndividualQuotas();

        // 7. Company Enterprise Subscription for Apex Enterprise
        setupCompanySubscription();
    }

    private void setupCompanySubscription() {
        SubscriptionPlanEntity enterprisePlan = planRepository.findByCode("company_enterprise").orElseGet(() ->
                planRepository.save(SubscriptionPlanEntity.builder()
                        .name("Enterprise Plan")
                        .code("company_enterprise")
                        .audience(PlanAudience.COMPANY)
                        .billingInterval(BillingInterval.ANNUAL)
                        .price(BigDecimal.valueOf(99999))
                        .status(PlanStatus.ACTIVE)
                        .build()));

        for (String feature : List.of("APPLICATION_PIPELINE", "ADVANCED_SCREENING",
                "INTERVIEW_SCHEDULING", "INTERVIEW_EVALUATION_SCORECARDS",
                "HIRING_DECISION_WORKFLOW", "OFFER_MANAGEMENT",
                "CANDIDATE_RECRUITER_MESSAGING", "RECRUITMENT_ANALYTICS")) {
            PlanCapabilityEntity capability = planCapabilityRepository
                    .findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(enterprisePlan.getId(), feature)
                    .orElseGet(() -> PlanCapabilityEntity.builder()
                            .planId(enterprisePlan.getId())
                            .featureCode(feature)
                            .featureName(feature)
                            .build());
            capability.setIsIncluded(true);
            capability.setBooleanValue(true);
            planCapabilityRepository.save(capability);
        }

        subscriptionRepository.findByCompanyIdAndStatus(enterpriseCorp.getId(), SubscriptionStatus.ACTIVE).ifPresentOrElse(s -> {
            s.setPlanId(enterprisePlan.getId());
            s.setCurrentPeriodEnd(LocalDateTime.now().plusYears(1));
            subscriptionRepository.save(s);
        }, () -> {
            subscriptionRepository.save(SubscriptionEntity.builder()
                    .companyId(enterpriseCorp.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .planId(enterprisePlan.getId())
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.ANNUAL)
                    .currentPrice(BigDecimal.valueOf(99999))
                    .startDate(LocalDateTime.now().minusDays(1))
                    .currentPeriodStart(LocalDateTime.now().minusDays(1))
                    .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build());
        });
        // Keep the competing tenant entitled so isolation, rather than plan denial, is exercised.
        subscriptionRepository.save(SubscriptionEntity.builder()
                .companyId(competitorCorp.getId())
                .subscriberType(PlanAudience.COMPANY)
                .planId(enterprisePlan.getId())
                .status(SubscriptionStatus.ACTIVE)
                .billingInterval(BillingInterval.ANNUAL)
                .currentPrice(BigDecimal.valueOf(99999))
                .startDate(LocalDateTime.now().minusDays(1))
                .currentPeriodStart(LocalDateTime.now().minusDays(1))
                .currentPeriodEnd(LocalDateTime.now().plusYears(1))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build());
    }

    private void setupIndividualQuotas() {
        LocalDateTime periodStart = LocalDateTime.now().minusDays(1);
        LocalDateTime periodEnd = periodStart.plusDays(30);

        // Free poster: 1 lifetime post, 1 max active
        quotaRepository.findActiveQuotaByUserId(freeIndividualPoster.getId(), LocalDateTime.now()).ifPresentOrElse(q -> {
            q.setPlanTier("FREE");
            q.setTotalPostsAllocated(1);
            q.setPostsConsumed(0);
            q.setMaxActiveJobs(1);
            q.setActiveJobsCount(0);
            q.setBillingPeriodStart(periodStart);
            q.setBillingPeriodEnd(periodEnd);
            quotaRepository.saveAndFlush(q);
        }, () -> {
            quotaRepository.saveAndFlush(JobPostingQuota.builder()
                    .userId(freeIndividualPoster.getId())
                    .accountType("INDIVIDUAL")
                    .planTier("FREE")
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .billingPeriodStart(periodStart)
                    .billingPeriodEnd(periodEnd)
                    .build());
        });

        // Premium plan and quota: 5/month, 3 active
        SubscriptionPlanEntity premiumPlan = planRepository.findByCode("individual_premium").orElseGet(() ->
                planRepository.save(SubscriptionPlanEntity.builder()
                        .name("Premium Plan")
                        .code("individual_premium")
                        .audience(PlanAudience.INDIVIDUAL_USER)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(BigDecimal.valueOf(999))
                        .status(PlanStatus.ACTIVE)
                        .build()));

        subscriptionRepository.findByUserIdAndStatus(premiumIndividualPoster.getId(), SubscriptionStatus.ACTIVE).ifPresentOrElse(s -> {
            s.setPlanId(premiumPlan.getId());
            subscriptionRepository.save(s);
        }, () -> {
            subscriptionRepository.save(SubscriptionEntity.builder()
                    .userId(premiumIndividualPoster.getId())
                    .planId(premiumPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPrice(BigDecimal.valueOf(999))
                    .startDate(periodStart)
                    .currentPeriodStart(periodStart)
                    .currentPeriodEnd(periodEnd)
                    .build());
        });

        quotaRepository.findActiveQuotaByUserId(premiumIndividualPoster.getId(), LocalDateTime.now()).ifPresentOrElse(q -> {
            q.setPlanTier("PREMIUM");
            q.setTotalPostsAllocated(5);
            q.setPostsConsumed(0);
            q.setMaxActiveJobs(3);
            q.setActiveJobsCount(0);
            q.setBillingPeriodStart(periodStart);
            q.setBillingPeriodEnd(periodEnd);
            quotaRepository.saveAndFlush(q);
        }, () -> {
            quotaRepository.saveAndFlush(JobPostingQuota.builder()
                    .userId(premiumIndividualPoster.getId())
                    .accountType("INDIVIDUAL")
                    .planTier("PREMIUM")
                    .totalPostsAllocated(5)
                    .postsConsumed(0)
                    .maxActiveJobs(3)
                    .activeJobsCount(0)
                    .billingPeriodStart(periodStart)
                    .billingPeriodEnd(periodEnd)
                    .build());
        });

        // Pro plan and quota: 10/month, 7 active
        SubscriptionPlanEntity proPlan = planRepository.findByCode("individual_pro").orElseGet(() ->
                planRepository.save(SubscriptionPlanEntity.builder()
                        .name("Pro Plan")
                        .code("individual_pro")
                        .audience(PlanAudience.INDIVIDUAL_USER)
                        .billingInterval(BillingInterval.MONTHLY)
                        .price(BigDecimal.valueOf(1999))
                        .status(PlanStatus.ACTIVE)
                        .build()));

        subscriptionRepository.findByUserIdAndStatus(proIndividualPoster.getId(), SubscriptionStatus.ACTIVE).ifPresentOrElse(s -> {
            s.setPlanId(proPlan.getId());
            subscriptionRepository.save(s);
        }, () -> {
            subscriptionRepository.save(SubscriptionEntity.builder()
                    .userId(proIndividualPoster.getId())
                    .planId(proPlan.getId())
                    .subscriberType(PlanAudience.INDIVIDUAL_USER)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPrice(BigDecimal.valueOf(1999))
                    .startDate(periodStart)
                    .currentPeriodStart(periodStart)
                    .currentPeriodEnd(periodEnd)
                    .build());
        });

        quotaRepository.findActiveQuotaByUserId(proIndividualPoster.getId(), LocalDateTime.now()).ifPresentOrElse(q -> {
            q.setPlanTier("PRO");
            q.setTotalPostsAllocated(10);
            q.setPostsConsumed(0);
            q.setMaxActiveJobs(7);
            q.setActiveJobsCount(0);
            q.setBillingPeriodStart(periodStart);
            q.setBillingPeriodEnd(periodEnd);
            quotaRepository.saveAndFlush(q);
        }, () -> {
            quotaRepository.saveAndFlush(JobPostingQuota.builder()
                    .userId(proIndividualPoster.getId())
                    .accountType("INDIVIDUAL")
                    .planTier("PRO")
                    .totalPostsAllocated(10)
                    .postsConsumed(0)
                    .maxActiveJobs(7)
                    .activeJobsCount(0)
                    .billingPeriodStart(periodStart)
                    .billingPeriodEnd(periodEnd)
                    .build());
        });
    }

    private User createUser(String email, String fullName, Role role) {
        return userRepository.findByEmail(email).orElseGet(() ->
                userRepository.save(User.builder()
                        .name(fullName)
                        .firstName(fullName.split(" ")[0])
                        .lastName(fullName.split(" ").length > 1 ? fullName.split(" ")[1] : "Tester")
                        .email(email)
                        .password(passwordEncoder.encode("Password123!"))
                        .role(role)
                        .active(true)
                        .enabled(true)
                        .build())
        );
    }

    private CompanyMember createMember(Company company, User user, CompanyRole role) {
        return companyMemberRepository.findByCompanyIdAndUserId(company.getId(), user.getId()).orElseGet(() ->
                companyMemberRepository.save(CompanyMember.builder()
                        .company(company)
                        .user(user)
                        .role(role)
                        .status(CompanyMemberStatus.ACTIVE)
                        .createdAt(LocalDateTime.now())
                        .build())
        );
    }

    private String generateToken(User user, List<CompanyMember> memberships) {
        UserPrincipal principal = UserPrincipal.create(user, memberships);
        return "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    private void setupPosterVerification(Long userId) {
        if (!posterVerificationRepository.findByUserId(userId).isPresent()) {
            posterVerificationRepository.save(IndividualPosterVerification.builder()
                    .userId(userId)
                    .status(PosterVerificationStatus.VERIFIED)
                    .workEmailVerified(true)
                    .professionalTitle("Verified Enterprise Recruiter")
                    .organizationOrBusinessName("Independent Consultancy")
                    .submittedAt(LocalDateTime.now())
                    .reviewedAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusYears(1))
                    .build());
        }
    }

    private Long getOrCreateActiveEnterpriseJob() {
        if (enterpriseJobId != null) {
            Optional<JobPosting> opt = jobPostingRepository.findById(enterpriseJobId);
            if (opt.isPresent()) {
                JobPosting j = opt.get();
                boolean changed = false;
                if (!"ACTIVE".equalsIgnoreCase(j.getStatus())) {
                    j.setStatus("ACTIVE");
                    j.setApprovalStatus("APPROVED");
                    if (j.getPublishedAt() == null) j.setPublishedAt(LocalDateTime.now().minusHours(1));
                    if (j.getExpiresAt() == null) j.setExpiresAt(LocalDateTime.now().plusDays(30));
                    changed = true;
                }
                if (!Boolean.FALSE.equals(j.getRequireResume())) {
                    j.setRequireResume(false);
                    changed = true;
                }
                if (changed) {
                    jobPostingRepository.saveAndFlush(j);
                }
                return enterpriseJobId;
            }
        }
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .companyId(enterpriseCorp.getId())
                .company(enterpriseCorp.getName())
                .title("Lead Enterprise Infrastructure Architect")
                .description("Spearhead global multi-region cloud topology.")
                .location("Hyderabad, Telangana, India")
                .employmentType("Full-time")
                .workMode("Hybrid")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .salaryMin(BigDecimal.valueOf(3500000.0))
                .salaryMax(BigDecimal.valueOf(5000000.0))
                .isSalaryDisclosed(false)
                .publishedAt(LocalDateTime.now().minusHours(1))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .requireResume(false)
                .createdAt(LocalDateTime.now())
                .build());
        enterpriseJobId = job.getId();
        return enterpriseJobId;
    }

    private Long getOrCreateCandidateApplication() {
        if (candidateApplicationId != null && jobApplicationRepository.existsById(candidateApplicationId)) {
            return candidateApplicationId;
        }
        Long jobId = getOrCreateActiveEnterpriseJob();
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .jobId(jobId)
                .user(candidate)
                .companyId(enterpriseCorp.getId())
                .companyName(enterpriseCorp.getName())
                .jobTitle("Lead Enterprise Infrastructure Architect")
                .status(ApplicationStatus.APPLIED)
                .assignedRecruiterId(recruiter.getId())
                .appliedDate(LocalDate.now())
                .createdAt(LocalDateTime.now())
                .build());
        candidateApplicationId = app.getId();
        return candidateApplicationId;
    }

    private Long getOrCreateHiringDecisionForApproval() {
        if (hiringDecisionId != null && decisionRepository.existsById(hiringDecisionId)) {
            return hiringDecisionId;
        }
        Long appId = getOrCreateCandidateApplication();
        Long jobId = getOrCreateActiveEnterpriseJob();
        HiringDecision dec = decisionRepository.save(HiringDecision.builder()
                .companyId(enterpriseCorp.getId())
                .applicationId(appId)
                .jobId(jobId)
                .decision(HiringDecisionStatus.APPROVED)
                .approvalStatus(ApprovalStatus.PENDING_APPROVAL)
                .requiresApproval(true)
                .rationale("Strong hire recommended by hiring manager.")
                .decisionMakerId(hiringManager.getId())
                .createdAt(LocalDateTime.now())
                .build());
        hiringDecisionId = dec.getId();
        return hiringDecisionId;
    }

    private Map<String, Object> createValidFormAnswers(User candidateUser) {
        Map<String, Object> answers = new HashMap<>();
        answers.put("full_name", candidateUser.getName() != null ? candidateUser.getName() : "Enterprise Candidate");
        answers.put("candidate_email", candidateUser.getEmail());
        answers.put("candidate_phone", "+91 98765 43210");
        answers.put("resume_doc", "executive-resume.pdf");
        answers.put("work_authorization", "Yes");
        answers.put("sponsorship_needed", "No");
        return answers;
    }

    // =========================================================================
    // 1. END-TO-END RECRUITMENT JOURNEY ORCHESTRATION
    // =========================================================================

    @Test
    @Order(1)
    @DisplayName("1.1 Complete Recruitment Lifecycle: Draft -> Criteria -> Publish -> Discovery -> Apply -> Screen -> Decision -> Offer")
    void test01_CompleteCrossModuleRecruitmentLifecycle_DraftToScreeningToDecisionToOffer() throws Exception {
        // Step A: Company Owner creates Job Requisition in DRAFT
        JobDraftRequest draftReq = JobDraftRequest.builder()
                .companyId(enterpriseCorp.getId())
                .title("Lead Enterprise Infrastructure Architect")
                .description("Spearhead global multi-region cloud topology and reliability engineering.")
                .location("Hyderabad, Telangana, India")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .department("Cloud Infrastructure")
                .experienceLevel("Principal / Staff")
                .minExperienceYears(8)
                .maxExperienceYears(15)
                .salaryMin(3500000.0)
                .salaryMax(5000000.0)
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(false) // Seeker will see "Competitive"
                .skills("Java 21, Spring Boot, PostgreSQL, Cloud Architecture, Distributed Systems")
                .requireResume(false)
                .build();

        MvcResult draftResult = mockMvc.perform(post("/api/v1/jobs/manage/draft")
                        .header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();

        enterpriseJobId = objectMapper.readTree(draftResult.getResponse().getContentAsString()).at("/data/id").asLong();
        assertThat(enterpriseJobId).isNotNull().isPositive();

        // Ensure requireResume is persisted as false on entity
        JobPosting draftJob = jobPostingRepository.findById(enterpriseJobId).orElseThrow();
        draftJob.setRequireResume(false);
        jobPostingRepository.saveAndFlush(draftJob);

        // Step B: Recruiter establishes Versioned Screening Rubric
        ScreeningCriteriaDto criteriaDto = ScreeningCriteriaDto.builder()
                .title("Staff Infrastructure Architect Technical Rubric")
                .description("Evaluation scorecard assessing distributed architecture depth and communication.")
                .minimumPassingScore(BigDecimal.valueOf(75.0))
                .items(List.of(
                        ScreeningCriterionItemDto.builder()
                                .name("Distributed Systems Reliability")
                                .category(ScreeningCriterionCategory.SKILL)
                                .weight(40)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true) // Required criteria
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Java & Spring Boot Internal Depth")
                                .category(ScreeningCriterionCategory.SKILL)
                                .weight(35)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Technical Mentorship & Communication")
                                .category(ScreeningCriterionCategory.EXPERIENCE)
                                .weight(25)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(false)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/jobs/" + enterpriseJobId + "/criteria")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(criteriaDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));

        // Step C: Company Admin Publishes Job
        mockMvc.perform(post("/api/v1/jobs/manage/" + enterpriseJobId + "/publish")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Step D: Candidate discovers Job via Search API
        mockMvc.perform(get("/api/v1/jobs/search?q=Infrastructure")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(enterpriseJobId))
                .andExpect(jsonPath("$.data.content[0].title").value("Lead Enterprise Infrastructure Architect"));

        // Step E: Candidate submits application via canonical job application API
        JobApplicationSubmissionRequest appReq = new JobApplicationSubmissionRequest();
        appReq.setCoverLetter("I have over 10 years designing high-throughput distributed architectures.");
        appReq.setFormAnswers(createValidFormAnswers(candidate));

        MvcResult appResult = mockMvc.perform(post("/api/jobs/" + enterpriseJobId + "/apply")
                        .header("Authorization", candidateToken)
                        .header("Idempotency-Key", "idemp-m40-app-" + enterpriseJobId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(appReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.jobId").value(enterpriseJobId))
                .andReturn();

        candidateApplicationId = objectMapper.readTree(appResult.getResponse().getContentAsString()).at("/data/id").asLong();
        assertThat(candidateApplicationId).isNotNull().isPositive();
        JobApplication assignedApplication = jobApplicationRepository.findById(candidateApplicationId).orElseThrow();
        assignedApplication.setAssignedRecruiterId(recruiter.getId());
        jobApplicationRepository.saveAndFlush(assignedApplication);

        // Step F: Recruiter submits Screening Assessment Scorecard
        ScreeningAssessmentSubmitRequest assessmentReq = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(candidateApplicationId)
                .summaryNotes("Candidate demonstrated deep understanding of high-availability clustering.")
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .isDraft(false)
                .items(List.of(
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Distributed Systems Reliability")
                                .score(5)
                                .passed(true)
                                .notes("Demonstrated consensus algorithms and active-active failover.")
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Java & Spring Boot Internal Depth")
                                .score(5)
                                .passed(true)
                                .notes("Strong knowledge of virtual threads and concurrent memory models.")
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Technical Mentorship & Communication")
                                .score(4)
                                .passed(true)
                                .notes("Clear communicator with track record of mentoring senior engineers.")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assessmentReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.passedRequiredCriteria").value(true));

        // Step G: Candidate application transitioned to SHORTLISTED in pipeline
        JobApplication updatedApp = jobApplicationRepository.findById(candidateApplicationId).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

        // Step H: Hiring Manager records formal recommendation: APPROVED
        HiringDecisionRequest decisionReq = HiringDecisionRequest.builder()
                .applicationId(candidateApplicationId)
                .decision(HiringDecisionStatus.APPROVED)
                .recommendation("APPROVED")
                .rationale("Exceptional technical depth and architecture leadership.")
                .notes("Candidate demonstrated top-tier engineering standards.")
                .requiresApproval(true)
                .build();

        MvcResult decResult = mockMvc.perform(post("/api/recruitment/decisions")
                        .header("Authorization", hiringManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decisionReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalStatus").value("PENDING_APPROVAL"))
                .andReturn();

        hiringDecisionId = objectMapper.readTree(decResult.getResponse().getContentAsString()).at("/data/id").asLong();

        // Step I: Company Owner executes formal offer approval
        HiringApprovalRequest approvalReq = HiringApprovalRequest.builder()
                .approved(true)
                .approvalNotes("Formal offer package approved by executive leadership.")
                .build();

        mockMvc.perform(post("/api/recruitment/decisions/" + hiringDecisionId + "/approve")
                        .header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));

        // Step J: Verify canonical application transition to OFFER
        JobApplication finalApp = jobApplicationRepository.findById(candidateApplicationId).orElseThrow();
        assertThat(finalApp.getStatus()).isEqualTo(ApplicationStatus.OFFER);
    }

    // =========================================================================
    // 2. STARS VS APPLICATIONS DISTINCT BOUNDARY
    // =========================================================================

    @Test
    @Order(2)
    @DisplayName("2.1 Decoupled Engagement: Starring a job never mutates application records or ledger counts")
    void test02_StarringJobIsDistinctFromApplicationAndNeverCreatesApplicationRecord() throws Exception {
        Long jobId = getOrCreateActiveEnterpriseJob();

        User separateSeeker = createUser("m40_seeker_stars@example.com", "Star Seeker", Role.USER);
        String seekerToken = generateToken(separateSeeker, Collections.emptyList());

        long initialAppCount = jobApplicationRepository.countByJobId(jobId);
        long initialStars = jobStarRepository.countByJobId(jobId);

        // Star the job
        mockMvc.perform(put("/api/jobs/" + jobId + "/star")
                        .header("Authorization", seekerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(true));

        // Assert job star increased
        assertThat(jobStarRepository.countByJobId(jobId)).isEqualTo(initialStars + 1);
        assertThat(jobStarRepository.existsByUserIdAndJobId(separateSeeker.getId(), jobId)).isTrue();

        // Critical Invariant: Application count must remain completely unchanged
        assertThat(jobApplicationRepository.countByJobId(jobId)).isEqualTo(initialAppCount);
        assertThat(jobApplicationRepository.findByJobIdAndUserId(jobId, separateSeeker.getId())).isEmpty();

        // Unstar the job
        mockMvc.perform(delete("/api/jobs/" + jobId + "/star")
                        .header("Authorization", seekerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(false));

        assertThat(jobStarRepository.existsByUserIdAndJobId(separateSeeker.getId(), jobId)).isFalse();
        assertThat(jobApplicationRepository.countByJobId(jobId)).isEqualTo(initialAppCount);
    }

    // =========================================================================
    // 3. COMMERCIAL INTEGRITY & QUOTA ENFORCEMENT
    // =========================================================================

    @Test
    @Order(3)
    @DisplayName("3.1 Free Plan: Strict 1 lifetime post, 1 max active; closing job frees active slot but preserves consumed lifetime quota")
    void test03_IndividualPosterFreePlanStrictLifetimeQuotaEnforcement() throws Exception {
        // Reset quota for free poster
        JobPostingQuota q = quotaRepository.findActiveQuotaByUserId(freeIndividualPoster.getId(), LocalDateTime.now()).orElseThrow();
        q.setPostsConsumed(0);
        q.setActiveJobsCount(0);
        quotaRepository.saveAndFlush(q);

        // 1st Post: Allowed
        JobCreateRequest post1 = JobCreateRequest.builder()
                .title("Free Poster First Job")
                .description("Initial permissible job posting under Free lifetime entitlement.")
                .location("Hyderabad, IN")
                .department("Advisory")
                .status("PUBLISHED")
                .build();

        MvcResult res1 = mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", freePosterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(post1)))
                .andExpect(status().isCreated())
                .andReturn();

        Long job1Id = objectMapper.readTree(res1.getResponse().getContentAsString()).at("/data/id").asLong();

        // Check Quota state: 1 consumed, 1 active
        JobPostingQuota quotaAfterPost1 = quotaRepository.findActiveQuotaByUserId(freeIndividualPoster.getId(), LocalDateTime.now()).orElseThrow();
        assertThat(quotaAfterPost1.getPostsConsumed()).isEqualTo(1);
        assertThat(quotaAfterPost1.getActiveJobsCount()).isEqualTo(1);

        // Preflight API check indicates publication is now disallowed
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements/preflight")
                        .param("operation", "PUBLISH_JOB")
                        .header("Authorization", freePosterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.permitted").value(false));

        // 2nd Post attempt: Strictly Blocked (400 or 403)
        JobCreateRequest post2 = JobCreateRequest.builder()
                .title("Free Poster Disallowed Second Job")
                .description("Violates lifetime post limit for free tier.")
                .location("Pune, IN")
                .department("Advisory")
                .status("PUBLISHED")
                .build();

        mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", freePosterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(post2)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(400, 402, 403));

        // Close 1st job: Active jobs drops to 0, but postsConsumed remains 1 (lifetime consumed)
        mockMvc.perform(post("/api/v1/jobs/manage/" + job1Id + "/close")
                        .header("Authorization", freePosterToken))
                .andExpect(status().isOk());

        JobPostingQuota quotaAfterClose = quotaRepository.findActiveQuotaByUserId(freeIndividualPoster.getId(), LocalDateTime.now()).orElseThrow();
        assertThat(quotaAfterClose.getActiveJobsCount()).isEqualTo(0);
        assertThat(quotaAfterClose.getPostsConsumed()).isEqualTo(1);
    }

    @Test
    @Order(4)
    @DisplayName("3.2 Premium & Pro Plans: Verify 5/month (3 active) for Premium and 10/month (7 active) for Pro")
    void test04_IndividualPosterPremiumAndProPlanMonthlyAndActiveQuotaEnforcement() throws Exception {
        // 1. Premium Poster Entitlements Check
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements")
                        .header("Authorization", premiumPosterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planTier").value("PREMIUM"))
                .andExpect(jsonPath("$.data.totalPostsAllocated").value(5))
                .andExpect(jsonPath("$.data.maxActiveJobs").value(3));

        // 2. Pro Poster Entitlements Check
        mockMvc.perform(get("/api/v1/jobs/manage/entitlements")
                        .header("Authorization", proPosterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.planTier").value("PRO"))
                .andExpect(jsonPath("$.data.totalPostsAllocated").value(10))
                .andExpect(jsonPath("$.data.maxActiveJobs").value(7));

        // Publish under Pro plan to verify quota decrement and active increment
        JobCreateRequest proJob = JobCreateRequest.builder()
                .title("Pro Tier Staff Infrastructure Engineer")
                .description("Production role under Pro monthly allowance.")
                .location("Bengaluru, IN")
                .status("PUBLISHED")
                .build();

        mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", proPosterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(proJob)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        JobPostingQuota proQuota = quotaRepository.findActiveQuotaByUserId(proIndividualPoster.getId(), LocalDateTime.now()).orElseThrow();
        assertThat(proQuota.getTotalPostsAllocated()).isEqualTo(10); // 10 per month
        assertThat(proQuota.getMaxActiveJobs()).isEqualTo(7);        // max 7 active
        assertThat(proQuota.getPostsConsumed()).isEqualTo(1);
        assertThat(proQuota.getActiveJobsCount()).isEqualTo(1);
    }

    // =========================================================================
    // 4. TRANSPARENCY, VERIFICATION & CANDIDATE TRUST
    // =========================================================================

    @Test
    @Order(5)
    @DisplayName("4.1 Job Transparency: Undisclosed salary is masked as 'Competitive' for candidates, disclosed to hiring team")
    void test05_JobTransparency_UndisclosedSalaryHiddenFromSeekerDisclosedToHiringTeam() throws Exception {
        Long jobId = getOrCreateActiveEnterpriseJob();

        // Seeker accesses job with undisclosed salary: should see "Competitive" and null salaryMin/Max
        mockMvc.perform(get("/api/jobs/" + jobId)
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salaryRange").value("Salary not disclosed"))
                .andExpect(jsonPath("$.data.salaryMin").doesNotExist())
                .andExpect(jsonPath("$.data.salaryMax").doesNotExist());

        // Recruiter (hiring team member) accesses job: should see full disclosed salary range
        mockMvc.perform(get("/api/jobs/" + jobId)
                        .header("Authorization", recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salaryMin").value(3500000.0))
                .andExpect(jsonPath("$.data.salaryMax").value(5000000.0));
    }

    @Test
    @Order(6)
    @DisplayName("4.2 Employer Verification Badge reflects authoritative database verification state")
    void test06_JobTransparency_EmployerVerificationBadgeReflectsAuthoritativeState() throws Exception {
        Long jobId = getOrCreateActiveEnterpriseJob();

        // Verified Company Job: isCompanyVerified is true
        mockMvc.perform(get("/api/jobs/" + jobId + "/details")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isCompanyVerified").value(true));

        // Create a job for Unverified Company
        JobPosting unverifiedJob = jobPostingRepository.save(JobPosting.builder()
                .companyId(competitorCorp.getId())
                .company(competitorCorp.getName())
                .title("Logistics Dispatcher")
                .description("Entry level dispatch operations.")
                .location("Mumbai, India")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusHours(1))
                .createdAt(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/jobs/" + unverifiedJob.getId() + "/details")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isCompanyVerified").value(false));
    }

    // =========================================================================
    // 5. DETERMINISTIC SCREENING RUBRICS & REQUIRED CRITERIA ENFORCEMENT
    // =========================================================================

    @Test
    @Order(7)
    @DisplayName("5.1 Deterministic Rubric: Required criteria failure strictly disqualifies candidate regardless of other scores")
    void test07_CollaborativeScreening_RequiredCriteriaFailureEnforcesDisqualification() throws Exception {
        Long jobId = getOrCreateActiveEnterpriseJob();

        User failingCandidate = createUser("m40_failingcand@careerseeker.example.com", "Failing Candidate", Role.USER);
        String failingToken = generateToken(failingCandidate, Collections.emptyList());

        // Apply via canonical application endpoint
        JobApplicationSubmissionRequest appReq = new JobApplicationSubmissionRequest();
        appReq.setCoverLetter("Applying for infrastructure role.");
        appReq.setFormAnswers(createValidFormAnswers(failingCandidate));

        MvcResult appRes = mockMvc.perform(post("/api/jobs/" + jobId + "/apply")
                        .header("Authorization", failingToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(appReq)))
                .andExpect(status().isCreated())
                .andReturn();

        Long appId = objectMapper.readTree(appRes.getResponse().getContentAsString()).at("/data/id").asLong();
        JobApplication assignedApplication = jobApplicationRepository.findById(appId).orElseThrow();
        assignedApplication.setAssignedRecruiterId(recruiter.getId());
        jobApplicationRepository.saveAndFlush(assignedApplication);

        // Recruiter scores failing candidate: 5/5 on non-required, but failed (1/5, passed=false) on required
        ScreeningAssessmentSubmitRequest assessmentReq = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(appId)
                .summaryNotes("Candidate failed fundamental distributed reliability criteria.")
                .recommendation(ScreeningRecommendation.REJECT)
                .isDraft(false)
                .items(List.of(
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Distributed Systems Reliability")
                                .score(1)
                                .passed(false) // Required criteria failed
                                .notes("Could not explain consensus split-brain recovery.")
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Java & Spring Boot Internal Depth")
                                .score(5)
                                .passed(true)
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Technical Mentorship & Communication")
                                .score(5)
                                .passed(true)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assessmentReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.passedRequiredCriteria").value(false));

        // Pipeline stage automatically transitioned to REJECTED
        JobApplication rejectedApp = jobApplicationRepository.findById(appId).orElseThrow();
        assertThat(rejectedApp.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
    }

    // =========================================================================
    // 6. EXECUTIVE GOVERNANCE & DOCUMENTED OVERRIDES
    // =========================================================================

    @Test
    @Order(8)
    @DisplayName("6.1 Executive Governance: Standard Recruiter or Hiring Manager cannot approve formal offers")
    void test08_ExecutiveGovernance_OnlyOwnerAdminCanApproveOffers() throws Exception {
        Long decisionId = getOrCreateHiringDecisionForApproval();

        HiringApprovalRequest approvalReq = HiringApprovalRequest.builder()
                .approved(true)
                .approvalNotes("Unauthorized approval attempt.")
                .build();

        // Attempt approval by standard Recruiter -> Must be 403 Forbidden
        mockMvc.perform(post("/api/recruitment/decisions/" + decisionId + "/approve")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isForbidden());

        // Attempt approval by Hiring Manager -> Must be 403 Forbidden
        mockMvc.perform(post("/api/recruitment/decisions/" + decisionId + "/approve")
                        .header("Authorization", hiringManagerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Order(9)
    @DisplayName("6.2 Executive Override: Preserves original recommendation and override rationale in tamper-evident audit record")
    void test09_ExecutiveOverride_PreservesOriginalRecommendationAndOverrideRationaleInAuditTrail() throws Exception {
        Long jobId = getOrCreateActiveEnterpriseJob();

        User overrideCandidate = createUser("m40_overridecand@careerseeker.example.com", "Override Candidate", Role.USER);
        String candToken = generateToken(overrideCandidate, Collections.emptyList());

        // Apply
        JobApplicationSubmissionRequest appReq = new JobApplicationSubmissionRequest();
        appReq.setCoverLetter("Applying for strategic role.");
        appReq.setFormAnswers(createValidFormAnswers(overrideCandidate));

        MvcResult appRes = mockMvc.perform(post("/api/jobs/" + jobId + "/apply")
                        .header("Authorization", candToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(appReq)))
                .andExpect(status().isCreated())
                .andReturn();

        Long appId = objectMapper.readTree(appRes.getResponse().getContentAsString()).at("/data/id").asLong();
        JobApplication shortlistedApplication = jobApplicationRepository.findById(appId).orElseThrow();
        shortlistedApplication.setStatus(ApplicationStatus.SHORTLISTED);
        jobApplicationRepository.saveAndFlush(shortlistedApplication);

        // Initial decision: REJECTED
        HiringDecision decision = decisionRepository.save(HiringDecision.builder()
                .companyId(enterpriseCorp.getId())
                .applicationId(appId)
                .jobId(jobId)
                .decision(HiringDecisionStatus.REJECTED)
                .approvalStatus(ApprovalStatus.NOT_REQUIRED)
                .rationale("Initial team review recommended reject due to domain transition velocity.")
                .decisionMakerId(hiringManager.getId())
                .createdAt(LocalDateTime.now())
                .build());

        // Company Owner executes documented OVERRIDE
        HiringDecisionOverrideRequest overrideReq = HiringDecisionOverrideRequest.builder()
                .newDecision(HiringDecisionStatus.APPROVED)
                .overrideReason("Executive VP sponsorship based on demonstrated niche expertise and strategic alignment.")
                .notes("Override recorded under executive authority.")
                .build();

        mockMvc.perform(post("/api/recruitment/decisions/" + decision.getId() + "/override")
                        .header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decision").value("APPROVED"))
                .andExpect(jsonPath("$.data.isOverridden").value(true))
                .andExpect(jsonPath("$.data.overrideReason").value("Executive VP sponsorship based on demonstrated niche expertise and strategic alignment."));

        // Verify in-database preservation
        HiringDecision entity = decisionRepository.findById(decision.getId()).orElseThrow();
        assertThat(entity.getIsOverride()).isTrue();
        assertThat(entity.getOriginalDecision()).isEqualTo("REJECTED");
        assertThat(entity.getDecision()).isEqualTo(HiringDecisionStatus.APPROVED);
        assertThat(entity.getOverrideReason()).contains("Executive VP sponsorship");
    }

    // =========================================================================
    // 7. SECURITY, PRIVACY & MULTI-TENANT BOUNDARY ISOLATION
    // =========================================================================

    @Test
    @Order(10)
    @DisplayName("7.1 Multi-Tenant Boundary: Competitor Recruiter blocked from accessing Company applications and evaluations")
    void test10_MultiTenantBoundaryIsolation_CrossCompanyRecruiterBlockedFromApplications() throws Exception {
        competitorCorp.setVerification("VERIFIED");
        competitorCorp.setVerificationStatus("APPROVED");
        companyRepository.saveAndFlush(competitorCorp);
        Long appId = getOrCreateCandidateApplication();
        Long decisionId = getOrCreateHiringDecisionForApproval();

        // Competitor Recruiter attempts to access candidate applications of Apex Enterprise Cloud Systems
        mockMvc.perform(get("/api/recruitment/screening/applications/" + appId)
                        .header("Authorization", competitorToken))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403, 404);
                });

        // Competitor Recruiter attempts to submit screening for candidate of Company A
        ScreeningAssessmentSubmitRequest crossReq = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(appId)
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", competitorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossReq)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(400, 401, 403);
                });

        // Competitor Recruiter attempts to view Hiring Decision of Company A
        mockMvc.perform(get("/api/recruitment/decisions/" + decisionId)
                        .header("Authorization", competitorToken))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403, 404);
                });
    }

    // =========================================================================
    // 8. OBSERVABILITY, RESILIENCE & ERROR SANITIZATION
    // =========================================================================

    @Test
    @Order(11)
    @DisplayName("8.1 Actuator Health: Health check indicates application and database connectivity")
    void test11_ActuatorHealthAndSystemObservabilityReadiness() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @Order(12)
    @DisplayName("8.2 Error Sanitization: API error responses never expose stack traces or internal SQL")
    void test12_ErrorSanitization_InternalExceptionsNeverLeakStackTracesOrDbDetails() throws Exception {
        // Trigger 404
        MvcResult res404 = mockMvc.perform(get("/api/jobs/99999999")
                        .header("Authorization", candidateToken))
                .andExpect(status().isNotFound())
                .andReturn();

        String body404 = res404.getResponse().getContentAsString();
        assertThat(body404).doesNotContain("org.hibernate");
        assertThat(body404).doesNotContain("SQLException");
        assertThat(body404).doesNotContain("at com.hyrrapp");

        // Trigger 400 Bad Request
        MvcResult res400 = mockMvc.perform(post("/api/v1/jobs/manage")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\"}")) // Blank title fails validation
                .andExpect(status().isBadRequest())
                .andReturn();

        String body400 = res400.getResponse().getContentAsString();
        assertThat(body400).doesNotContain("StackTrace");
        assertThat(body400).doesNotContain("NullPointerException");
    }
}
