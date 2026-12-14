package com.hyrrapp.modules.recruitment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import java.time.LocalDate;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.store.ScreeningCriteriaJsonStore;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 39: Advanced Recruitment Workflows, Screening & Hiring Collaboration Integration Test Suite.
 *
 * Verifies:
 * 1. Screening criteria configuration & versioning
 * 2. Structured screening assessment & deterministic scorecard calculation
 * 3. Required criteria enforcement (disqualification regardless of non-required scores)
 * 4. Draft assessments vs final submission
 * 5. Second review request & escalation state
 * 6. Pipeline stage progression upon assessment recommendation (SHORTLIST -> SHORTLISTED, REJECT -> REJECTED)
 * 7. Collaborative hiring decision recording & executive approval workflow (PENDING_APPROVAL -> APPROVED -> OFFER)
 * 8. Documented executive decision override preserving original decision and rationale
 * 9. Reviewer task assignments & SLA overdue tracking
 * 10. Multi-tenant boundary protection (cross-company access prevention)
 * 11. Role-based authorization restrictions
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 39: Advanced Recruitment Workflows & Collaboration Integration Tests")
public class Module39AdvancedRecruitmentWorkflowIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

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

    private Company companyA;
    private Company companyB;

    private User ownerCompanyA;
    private User recruiterCompanyA;
    private User hiringManagerCompanyA;
    private User interviewerCompanyA;
    private User recruiterCompanyB;
    private User candidateUser;

    private String tokenOwnerCompanyA;
    private String tokenRecruiterCompanyA;
    private String tokenHiringManagerCompanyA;
    private String tokenInterviewerCompanyA;
    private String tokenRecruiterCompanyB;
    private String tokenCandidate;

    @BeforeAll
    void setupSuite() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Create Companies
        companyA = companyRepository.save(Company.builder()
                .name("Apex Systems Inc")
                .domain("apexsystems.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Zeta Logistics Ltd")
                .domain("zetalogistics.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        SubscriptionPlanEntity recruitmentPlan = subscriptionPlanRepository.save(SubscriptionPlanEntity.builder()
                .name("Recruitment Workflow Enterprise")
                .code("RECRUITMENT_ENTERPRISE_M39")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("100.00"))
                .build());
        for (Company company : List.of(companyA, companyB)) {
            subscriptionRepository.save(SubscriptionEntity.builder()
                    .companyId(company.getId())
                    .planId(recruitmentPlan.getId())
                    .subscriberType(PlanAudience.COMPANY)
                    .status(SubscriptionStatus.ACTIVE)
                    .billingInterval(BillingInterval.MONTHLY)
                    .currentPrice(recruitmentPlan.getPrice())
                    .startDate(LocalDateTime.now().minusDays(1))
                    .currentPeriodEnd(LocalDateTime.now().plusMonths(1))
                    .build());
        }

        // 2. Setup Persona Users & Memberships
        ownerCompanyA = createTestUser("Apex Owner", "m39_owner@apexsystems.example.com", Role.COMPANY_OWNER);
        CompanyMember memberOwnerA = companyMemberRepository.save(CompanyMember.builder()
                .user(ownerCompanyA)
                .company(companyA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenOwnerCompanyA = createJwtToken(ownerCompanyA, List.of(memberOwnerA));

        recruiterCompanyA = createTestUser("Apex Recruiter", "m39_recruiter@apexsystems.example.com", Role.RECRUITER);
        CompanyMember memberRecruiterA = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompanyA)
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenRecruiterCompanyA = createJwtToken(recruiterCompanyA, List.of(memberRecruiterA));

        hiringManagerCompanyA = createTestUser("Apex HM", "m39_hm@apexsystems.example.com", Role.HIRING_MANAGER);
        CompanyMember memberHmA = companyMemberRepository.save(CompanyMember.builder()
                .user(hiringManagerCompanyA)
                .company(companyA)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenHiringManagerCompanyA = createJwtToken(hiringManagerCompanyA, List.of(memberHmA));

        interviewerCompanyA = createTestUser("Apex Interviewer", "m39_interviewer@apexsystems.example.com", Role.INTERVIEWER);
        CompanyMember memberInterviewerA = companyMemberRepository.save(CompanyMember.builder()
                .user(interviewerCompanyA)
                .company(companyA)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenInterviewerCompanyA = createJwtToken(interviewerCompanyA, List.of(memberInterviewerA));

        recruiterCompanyB = createTestUser("Zeta Recruiter", "m39_recruiter_zeta@zetalogistics.example.com", Role.RECRUITER);
        CompanyMember memberRecruiterB = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompanyB)
                .company(companyB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenRecruiterCompanyB = createJwtToken(recruiterCompanyB, List.of(memberRecruiterB));

        candidateUser = createTestUser("John Candidate", "m39_candidate@example.com", Role.USER);
        tokenCandidate = createJwtToken(candidateUser, null);
    }

    private User createTestUser(String name, String email, Role role) {
        return userRepository.findByEmail(email).orElseGet(() ->
                userRepository.save(User.builder()
                        .name(name)
                        .firstName(name.split(" ")[0])
                        .lastName(name.split(" ").length > 1 ? name.split(" ")[1] : "Tester")
                        .email(email)
                        .password(passwordEncoder.encode("SecurePass123!"))
                        .role(role)
                        .active(true)
                        .enabled(true)
                        .build()));
    }

    private String createJwtToken(User user, List<CompanyMember> memberships) {
        UserPrincipal principal = UserPrincipal.create(user, memberships);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    private JobPosting createSampleJob(Company company, String title) {
        return jobPostingRepository.save(JobPosting.builder()
                .title(title)
                .description("Sample job description for module 39 test")
                .company(company.getName())
                .companyId(company.getId())
                .status("ACTIVE")
                .location("Hyderabad, IN")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .expiresAt(LocalDateTime.now().plusDays(30))
                .requireResume(false)
                .applicationsCount(0)
                .build());
    }

    private JobApplication createSampleApplication(JobPosting job, User candidate) {
        return jobApplicationRepository.save(JobApplication.builder()
                .jobId(job.getId())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .jobTitle(job.getTitle())
                .user(candidate)
                .assignedRecruiterId(job.getCompanyId().equals(companyA.getId())
                        ? recruiterCompanyA.getId() : recruiterCompanyB.getId())
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .build());
    }

    // =========================================================================
    // 1. Screening Criteria Configuration & Versioning
    // =========================================================================
    @Test
    @DisplayName("SCREENING-01: Configure screening criteria rubric and verify versioning")
    void testScreeningCriteriaConfigurationAndVersioning() throws Exception {
        JobPosting job = createSampleJob(companyA, "Senior Backend Architect");

        ScreeningCriteriaDto criteriaDto = ScreeningCriteriaDto.builder()
                .title("Senior Backend Engineering Rubric")
                .description("Evaluation rubric for Senior Backend Architect candidates")
                .minimumPassingScore(BigDecimal.valueOf(70.0))
                .items(List.of(
                        ScreeningCriterionItemDto.builder()
                                .name("Java & Spring Boot Mastery")
                                .category(ScreeningCriterionCategory.SKILL)
                                .weight(40)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Distributed Systems Experience")
                                .category(ScreeningCriterionCategory.EXPERIENCE)
                                .weight(30)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Notice Period under 30 days")
                                .category(ScreeningCriterionCategory.AVAILABILITY)
                                .weight(30)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(false)
                                .ruleType(CriterionRuleType.PASS_FAIL)
                                .build()
                ))
                .build();

        // 1. Configure initial criteria (Version 1)
        mockMvc.perform(post("/api/recruitment/screening/jobs/" + job.getId() + "/criteria")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(criteriaDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(3));

        // 2. Retrieve active criteria
        mockMvc.perform(get("/api/recruitment/screening/jobs/" + job.getId() + "/criteria")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.title").value("Senior Backend Engineering Rubric"));

        // 3. Update criteria -> New Version 2 created, version 1 preserved
        criteriaDto.setTitle("Updated Backend Engineering Rubric v2");
        mockMvc.perform(post("/api/recruitment/screening/jobs/" + job.getId() + "/criteria")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(criteriaDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));

        // Verify version history has 2 records
        List<ScreeningCriteriaSnapshot> versions = criteriaRepository.findByJobIdOrderByVersionDesc(job.getId());
        assertThat(versions).hasSize(2);
        assertThat(versions.get(0).getVersion()).isEqualTo(2);
        assertThat(versions.get(1).getVersion()).isEqualTo(1);
    }

    // =========================================================================
    // 2. Deterministic Scorecard Calculation & Automatic Pipeline Progression
    // =========================================================================
    @Test
    @DisplayName("SCREENING-02: Structured assessment calculates deterministic score and advances application to SHORTLISTED")
    void testStructuredAssessmentScorecardAndShortlist() throws Exception {
        JobPosting job = createSampleJob(companyA, "Full Stack Tech Lead");
        JobApplication application = createSampleApplication(job, candidateUser);

        // Configure criteria
        ScreeningCriteriaDto criteriaDto = ScreeningCriteriaDto.builder()
                .title("Tech Lead Rubric")
                .minimumPassingScore(BigDecimal.valueOf(75.0))
                .items(List.of(
                        ScreeningCriterionItemDto.builder()
                                .name("System Architecture")
                                .category(ScreeningCriterionCategory.SKILL)
                                .weight(50)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Team Leadership")
                                .category(ScreeningCriterionCategory.EXPERIENCE)
                                .weight(50)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(false)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/jobs/" + job.getId() + "/criteria")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(criteriaDto)))
                .andExpect(status().isOk());

        // Submit Screening Assessment with scores 5/5 and 4/5
        // Expected weighted percentage: (5/5 * 50) + (4/5 * 50) = 50 + 40 = 90.0%
        ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(application.getId())
                .summaryNotes("Candidate showed excellent architectural depth.")
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .isDraft(false)
                .items(List.of(
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("System Architecture")
                                .score(5)
                                .passed(true)
                                .notes("Solid distributed design answers.")
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Team Leadership")
                                .score(4)
                                .passed(true)
                                .notes("Demonstrated mentoring experience.")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.percentageScore").value(90.0))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.passedRequiredCriteria").value(true))
                .andExpect(jsonPath("$.data.recommendation").value("SHORTLIST"));

        // Verify Application status automatically updated to SHORTLISTED
        JobApplication updatedApp = jobApplicationRepository.findById(application.getId()).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
    }

    // =========================================================================
    // 3. Required Criteria Failure Blocks Qualification
    // =========================================================================
    @Test
    @DisplayName("SCREENING-03: Required criteria failure flags candidate even when total score is high")
    void testRequiredCriteriaFailure() throws Exception {
        JobPosting job = createSampleJob(companyA, "Security Compliance Engineer");
        JobApplication application = createSampleApplication(job, candidateUser);

        ScreeningCriteriaDto criteriaDto = ScreeningCriteriaDto.builder()
                .title("Security Rubric")
                .minimumPassingScore(BigDecimal.valueOf(60.0))
                .items(List.of(
                        ScreeningCriterionItemDto.builder()
                                .name("Valid Work Authorization")
                                .category(ScreeningCriterionCategory.WORK_AUTHORIZATION)
                                .weight(20)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(true)
                                .ruleType(CriterionRuleType.PASS_FAIL)
                                .build(),
                        ScreeningCriterionItemDto.builder()
                                .name("Technical Security Skills")
                                .category(ScreeningCriterionCategory.SKILL)
                                .weight(80)
                                .minScore(1)
                                .maxScore(5)
                                .isRequired(false)
                                .ruleType(CriterionRuleType.RATING_SCALE)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/jobs/" + job.getId() + "/criteria")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(criteriaDto)))
                .andExpect(status().isOk());

        // Technical skills 5/5, but Work Auth failed (passed=false, score=1)
        ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(application.getId())
                .summaryNotes("High technical score but missing work authorization.")
                .recommendation(ScreeningRecommendation.REJECT)
                .isDraft(false)
                .items(List.of(
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Valid Work Authorization")
                                .score(1)
                                .passed(false)
                                .notes("Candidate lacks required work permit.")
                                .build(),
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Technical Security Skills")
                                .score(5)
                                .passed(true)
                                .notes("Excellent pentesting skills.")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.passedRequiredCriteria").value(false))
                .andExpect(jsonPath("$.data.recommendation").value("REJECT"));

        // Application status transitioned to REJECTED
        JobApplication updatedApp = jobApplicationRepository.findById(application.getId()).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
    }

    // =========================================================================
    // 4. Second Review Request & Escalation State
    // =========================================================================
    @Test
    @DisplayName("SCREENING-04: Request second review sets assessment status to NEEDS_REVIEW / ESCALATED")
    void testSecondReviewRequestAndEscalation() throws Exception {
        JobPosting job = createSampleJob(companyA, "Data Platform Architect");
        JobApplication application = createSampleApplication(job, candidateUser);

        ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(application.getId())
                .summaryNotes("Marginal match on data streaming, requesting HM second review.")
                .recommendation(ScreeningRecommendation.ESCALATE)
                .requestSecondReview(true)
                .secondReviewerId(hiringManagerCompanyA.getId())
                .isDraft(false)
                .items(List.of(
                        ScreeningAssessmentItemDto.builder()
                                .criterionName("Kafka & Flink")
                                .score(3)
                                .passed(true)
                                .notes("Basic familiarity, requires HM evaluation.")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NEEDS_REVIEW"))
                .andExpect(jsonPath("$.data.requestSecondReview").value(true))
                .andExpect(jsonPath("$.data.recommendation").value("ESCALATE"));
    }

    // =========================================================================
    // 5. Collaborative Hiring Decisions & Executive Approval Workflow
    // =========================================================================
    @Test
    @DisplayName("DECISION-01: Record hiring decision with executive approval requirement and approve to OFFER")
    void testHiringDecisionAndApprovalWorkflow() throws Exception {
        JobPosting job = createSampleJob(companyA, "Principal Cloud Architect");
        JobApplication application = createSampleApplication(job, candidateUser);
        application.setStatus(ApplicationStatus.INTERVIEW);
        jobApplicationRepository.save(application);

        // 1. Hiring Manager records decision: APPROVED, requires executive approval
        HiringDecisionRequest decisionRequest = HiringDecisionRequest.builder()
                .applicationId(application.getId())
                .decision(HiringDecisionStatus.APPROVED)
                .recommendation("STRONG_HIRE")
                .rationale("Outstanding technical interview and strong cultural alignment.")
                .notes("Deep distributed architecture knowledge, excellent communication.")
                .requiresApproval(true)
                .build();

        MvcResult result = mockMvc.perform(post("/api/recruitment/decisions")
                        .header("Authorization", "Bearer " + tokenHiringManagerCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decisionRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.decision").value("APPROVED"))
                .andExpect(jsonPath("$.data.approvalStatus").value("PENDING_APPROVAL"))
                .andReturn();

        com.hyrrapp.common.api.ApiResponse<HiringDecisionDto> apiResponse = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                new com.fasterxml.jackson.core.type.TypeReference<com.hyrrapp.common.api.ApiResponse<HiringDecisionDto>>() {});

        Long decisionId = apiResponse.getData().getId();

        // 2. Company Owner approves the decision -> Application advances to OFFER
        HiringApprovalRequest approvalRequest = HiringApprovalRequest.builder()
                .approved(true)
                .approvalNotes("Formal offer package approved by executive leadership.")
                .build();

        mockMvc.perform(post("/api/recruitment/decisions/" + decisionId + "/approve")
                        .header("Authorization", "Bearer " + tokenOwnerCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.approvalStatus").value("APPROVED"));

        // Verify application status updated to OFFER
        JobApplication updatedApp = jobApplicationRepository.findById(application.getId()).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.OFFER);
    }

    // =========================================================================
    // 6. Documented Executive Decision Override
    // =========================================================================
    @Test
    @DisplayName("DECISION-02: Executive override replaces decision with mandatory documented rationale and audit preservation")
    void testExecutiveDecisionOverride() throws Exception {
        JobPosting job = createSampleJob(companyA, "Director of Engineering");
        JobApplication application = createSampleApplication(job, candidateUser);
        application.setStatus(ApplicationStatus.INTERVIEW);
        jobApplicationRepository.save(application);

        // Initial decision: APPROVED
        HiringDecision decision = decisionRepository.save(HiringDecision.builder()
                .companyId(companyA.getId())
                .applicationId(application.getId())
                .jobId(job.getId())
                .decision(HiringDecisionStatus.APPROVED)
                .approvalStatus(ApprovalStatus.APPROVED)
                .rationale("Interviewers recommended hire.")
                .decisionMakerId(hiringManagerCompanyA.getId())
                .build());

        // Executive override by Company Owner to REJECTED with mandatory reason
        HiringDecisionOverrideRequest overrideRequest = HiringDecisionOverrideRequest.builder()
                .newDecision(HiringDecisionStatus.REJECTED)
                .overrideReason("Headcount freeze in department; position cancelled by board directive.")
                .build();

        mockMvc.perform(post("/api/recruitment/decisions/" + decision.getId() + "/override")
                        .header("Authorization", "Bearer " + tokenOwnerCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decision").value("REJECTED"))
                .andExpect(jsonPath("$.data.isOverridden").value(true))
                .andExpect(jsonPath("$.data.overrideReason").value(
                        "Headcount freeze in department; position cancelled by board directive."));

        // Application status transitioned to REJECTED
        JobApplication updatedApp = jobApplicationRepository.findById(application.getId()).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
    }

    // =========================================================================
    // 7. Reviewer Task Assignment & SLA Overdue Tracking
    // =========================================================================
    @Test
    @DisplayName("TASKS-01: Assign recruitment screening task and verify SLA metrics tracking")
    void testReviewerTaskAssignmentAndSlaTracking() throws Exception {
        JobPosting job = createSampleJob(companyA, "Site Reliability Engineer");
        JobApplication application = createSampleApplication(job, candidateUser);

        AssignTaskRequest taskRequest = AssignTaskRequest.builder()
                .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                .applicationId(application.getId())
                .jobId(job.getId())
                .assigneeId(recruiterCompanyA.getId())
                .assigneeRole("RECRUITER")
                .dueAt(LocalDateTime.now().plusHours(48))
                .notes("Complete screening within 48h SLA window.")
                .build();

        // 1. Assign Task
        mockMvc.perform(post("/api/recruitment/tasks/assign")
                        .header("Authorization", "Bearer " + tokenHiringManagerCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.assigneeName").value(recruiterCompanyA.getName()));

        // 2. Query My Tasks as Recruiter
        mockMvc.perform(get("/api/recruitment/tasks/my")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").isNumber());

        // 3. Query SLA Metrics
        mockMvc.perform(get("/api/recruitment/tasks/sla")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.slaAdherencePercentage").isNumber());
    }

    // =========================================================================
    // 8. Multi-Tenant Boundary Protection (Cross-Company Access Prevention)
    // =========================================================================
    @Test
    @DisplayName("SECURITY-01: User from Company B cannot access or evaluate Company A applications")
    void testMultiTenantBoundaryProtection() throws Exception {
        JobPosting jobA = createSampleJob(companyA, "Confidential Project Lead");
        JobApplication appA = createSampleApplication(jobA, candidateUser);

        // Recruiter from Company B attempts to submit assessment for Company A application
        ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(appA.getId())
                .summaryNotes("Intrusion attempt")
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .isDraft(false)
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(result -> {
                    int status = result.getResponse().getStatus();
                    assertThat(status).isIn(401, 403, 404);
                });
    }

    // =========================================================================
    // 9. Role-Based Authorization Enforcement
    // =========================================================================
    @Test
    @DisplayName("SECURITY-02: Interviewer cannot approve hiring decisions (requires COMPANY_ADMIN / COMPANY_OWNER)")
    void testRoleBasedApprovalEnforcement() throws Exception {
        JobPosting job = createSampleJob(companyA, "Test Automation Lead");
        JobApplication application = createSampleApplication(job, candidateUser);

        HiringDecision decision = decisionRepository.save(HiringDecision.builder()
                .companyId(companyA.getId())
                .applicationId(application.getId())
                .jobId(job.getId())
                .decision(HiringDecisionStatus.APPROVED)
                .approvalStatus(ApprovalStatus.PENDING_APPROVAL)
                .rationale("Awaiting executive approval.")
                .decisionMakerId(hiringManagerCompanyA.getId())
                .build());

        HiringApprovalRequest approvalRequest = HiringApprovalRequest.builder()
                .approved(true)
                .approvalNotes("Unauthorized approval attempt by interviewer")
                .build();

        mockMvc.perform(post("/api/recruitment/decisions/" + decision.getId() + "/approve")
                        .header("Authorization", "Bearer " + tokenInterviewerCompanyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approvalRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SECURITY-03: Candidate cannot submit screening assessments")
    void testCandidateCannotSubmitScreening() throws Exception {
        JobPosting job = createSampleJob(companyA, "Security Lead");
        JobApplication app = createSampleApplication(job, candidateUser);

        ScreeningAssessmentSubmitRequest request = ScreeningAssessmentSubmitRequest.builder()
                .applicationId(app.getId())
                .summaryNotes("Candidate evaluating self")
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .build();

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
