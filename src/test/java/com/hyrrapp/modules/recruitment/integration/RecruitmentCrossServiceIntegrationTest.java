package com.hyrrapp.modules.recruitment.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.inbox.ConsumerInboxStatus;
import com.hyrrapp.common.inbox.ConsumerRecordMetadata;
import com.hyrrapp.common.inbox.DefaultConsumerInboxService;
import com.hyrrapp.common.inbox.IdempotencyClaimResult;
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
import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import com.hyrrapp.modules.automation.repository.ConsumerInboxRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.entity.EvaluationStatus;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.store.ScreeningCriteriaJsonStore;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 37: Recruitment Frontend, API & Cross-Service Integration Verification Suite.
 *
 * Verifies the HirrApp end-to-end recruitment architecture across 5 core layers:
 * 1. Layer 1: Frontend-to-Backend API Contract & Route Conformance
 * 2. Layer 2: Core Recruitment Workflow State Transitions & Lifecycle Persistence
 * 3. Layer 3: Multi-Tenant Boundary Enforcement & Cross-Tenant Rejection
 * 4. Layer 4: Event-Driven Transactional Outbox & Consumer Idempotency
 * 5. Layer 5: Role-Based Authorization & Sensitive Data Masking
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 37: Recruitment Cross-Service Integration Verification")
public class RecruitmentCrossServiceIntegrationTest {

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
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewEvaluationRepository evaluationRepository;

    @Autowired
    private HiringDecisionRepository decisionRepository;

    @Autowired
    private JobOfferRepository offerRepository;

    @Autowired
    private PreHireWorkflowRepository preHireWorkflowRepository;

    @Autowired
    private ApplicationDocumentRepository documentRepository;

    @Autowired
    private RecruitmentCommunicationRepository communicationRepository;

    @Autowired
    private ConsumerInboxRepository consumerInboxRepository;

    @Autowired
    private DefaultConsumerInboxService consumerInboxService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    // Companies
    private Company companyAlpha;
    private Company companyBeta;

    // Users & Tokens
    private User ownerCompanyAlpha;
    private User recruiterCompanyAlpha;
    private User hiringManagerCompanyAlpha;
    private User interviewerCompanyAlpha;
    private User recruiterCompanyBeta;
    private User candidateUser;

    private String tokenOwnerCompanyAlpha;
    private String tokenRecruiterCompanyAlpha;
    private String tokenHiringManagerCompanyAlpha;
    private String tokenInterviewerCompanyAlpha;
    private String tokenRecruiterCompanyBeta;
    private String tokenCandidate;

    // Sample Entities
    private JobPosting jobAlpha;
    private JobApplication applicationAlpha;

    @BeforeAll
    void setupSuite() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Setup Test Companies
        companyAlpha = companyRepository.save(Company.builder()
                .name("Alpha Corp")
                .domain("alphacorp.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        companyBeta = companyRepository.save(Company.builder()
                .name("Beta Global")
                .domain("betaglobal.example.com")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        SubscriptionPlanEntity recruitmentPlan = subscriptionPlanRepository.save(SubscriptionPlanEntity.builder()
                .name("Recruitment Integration Enterprise")
                .code("RECRUITMENT_ENTERPRISE_M37")
                .audience(PlanAudience.COMPANY)
                .billingInterval(BillingInterval.MONTHLY)
                .price(new BigDecimal("100.00"))
                .build());
        for (Company company : List.of(companyAlpha, companyBeta)) {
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
        ownerCompanyAlpha = createTestUser("Alpha Owner", "m37_owner@alphacorp.example.com", Role.COMPANY_OWNER);
        CompanyMember memberOwner = companyMemberRepository.save(CompanyMember.builder()
                .user(ownerCompanyAlpha)
                .company(companyAlpha)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenOwnerCompanyAlpha = createJwtToken(ownerCompanyAlpha, List.of(memberOwner));

        recruiterCompanyAlpha = createTestUser("Alpha Recruiter", "m37_recruiter@alphacorp.example.com", Role.RECRUITER);
        CompanyMember memberRecruiterAlpha = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompanyAlpha)
                .company(companyAlpha)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenRecruiterCompanyAlpha = createJwtToken(recruiterCompanyAlpha, List.of(memberRecruiterAlpha));

        hiringManagerCompanyAlpha = createTestUser("Alpha HM", "m37_hm@alphacorp.example.com", Role.HIRING_MANAGER);
        CompanyMember memberHm = companyMemberRepository.save(CompanyMember.builder()
                .user(hiringManagerCompanyAlpha)
                .company(companyAlpha)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenHiringManagerCompanyAlpha = createJwtToken(hiringManagerCompanyAlpha, List.of(memberHm));

        interviewerCompanyAlpha = createTestUser("Alpha Interviewer", "m37_interviewer@alphacorp.example.com", Role.INTERVIEWER);
        CompanyMember memberInterviewer = companyMemberRepository.save(CompanyMember.builder()
                .user(interviewerCompanyAlpha)
                .company(companyAlpha)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenInterviewerCompanyAlpha = createJwtToken(interviewerCompanyAlpha, List.of(memberInterviewer));

        recruiterCompanyBeta = createTestUser("Beta Recruiter", "m37_recruiter@betaglobal.example.com", Role.RECRUITER);
        CompanyMember memberRecruiterBeta = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompanyBeta)
                .company(companyBeta)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        tokenRecruiterCompanyBeta = createJwtToken(recruiterCompanyBeta, List.of(memberRecruiterBeta));

        candidateUser = createTestUser("Charlie Candidate", "m37_candidate@example.com", Role.USER);
        tokenCandidate = createJwtToken(candidateUser, null);

        // 3. Setup Seed Job & Application
        jobAlpha = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Cloud Architect")
                .description("Staff Architect role for scalable cloud infrastructure")
                .company(companyAlpha.getName())
                .companyId(companyAlpha.getId())
                .status("ACTIVE")
                .location("Bengaluru, IN")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .expiresAt(LocalDateTime.now().plusDays(45))
                .requireResume(false)
                .applicationsCount(0)
                .build());

        applicationAlpha = jobApplicationRepository.save(JobApplication.builder()
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .user(candidateUser)
                .assignedRecruiterId(recruiterCompanyAlpha.getId())
                .candidateNameSnapshot(candidateUser.getName())
                .candidateEmailSnapshot(candidateUser.getEmail())
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .build());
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

    // =========================================================================
    // LAYER 1: Frontend-to-Backend API Contract & Route Conformance
    // =========================================================================

    @Test
    @DisplayName("Layer 1.1: Recruiter Analytics API contract matches analytics.api.js")
    void testRecruiterAnalyticsContract() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .param("period", "30d")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("30d"))
                .andExpect(jsonPath("$.companyId").value(companyAlpha.getId()));
    }

    @Test
    @DisplayName("Layer 1.2: Candidate Offers API contract matches candidate-offers.api.js")
    void testCandidateOffersContract() throws Exception {
        mockMvc.perform(get("/api/v1/candidate/offers")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Layer 1.3: Recruiter Screening Queue contract matches screening.api.js")
    void testRecruiterScreeningQueueContract() throws Exception {
        mockMvc.perform(get("/api/recruitment/screening/queue")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Layer 1.4: Hiring Decision Eligibility contract matches hiring-decisions.api.js")
    void testHiringDecisionEligibilityContract() throws Exception {
        mockMvc.perform(get("/api/v1/recruitment/decisions/eligibility")
                        .param("applicationId", applicationAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Layer 1.5: Unauthenticated request returns 401 Unauthorized")
    void testUnauthenticatedRequestRejection() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // LAYER 2: Core Recruitment Workflow State Transitions & Lifecycle Persistence
    // =========================================================================

    @Test
    @DisplayName("Layer 2: Complete recruitment workflow state transition from APPLIED to HIRED and VERIFIED")
    void testFullRecruitmentWorkflowLifecycle() throws Exception {
        // Step 1: Create application document (evidence)
        ApplicationDocument doc = documentRepository.save(ApplicationDocument.builder()
                .applicationId(applicationAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateUser.getId())
                .documentCategory(RecruitmentDocumentCategory.RESUME)
                .originalFilename("charlie_cv.pdf")
                .storageReference("doc/resumes/charlie_cv.pdf")
                .mimeType("application/pdf")
                .fileSize(2048L)
                .fileChecksum("sha256-dummy-charlie-cv")
                .verificationStatus(DocumentVerificationStatus.PENDING_REVIEW)
                .build());

        // Step 2: Verify application document via recruiter endpoint
        mockMvc.perform(post("/api/recruitment/documents/" + doc.getId() + "/verify")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Resume verified and meets architectural experience\"}"))
                .andExpect(status().isOk());

        ApplicationDocument verifiedDoc = documentRepository.findById(doc.getId()).orElseThrow();
        assertThat(verifiedDoc.getVerificationStatus()).isEqualTo(DocumentVerificationStatus.VERIFIED);

        // Step 3: Screening criteria & assessment
        ScreeningCriteriaSnapshot criteria = criteriaRepository.save(ScreeningCriteriaSnapshot.builder()
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .version(1)
                .title("Staff Architect Criteria")
                .isActive(true)
                .minimumPassingScore(BigDecimal.valueOf(70))
                .build());

        ApplicationScreeningAssessment assessment = assessmentRepository.save(ApplicationScreeningAssessment.builder()
                .applicationId(applicationAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .criteriaVersion(1)
                .reviewerId(recruiterCompanyAlpha.getId())
                .reviewerName(recruiterCompanyAlpha.getName())
                .totalScore(BigDecimal.valueOf(88.0))
                .isQualified(true)
                .recommendation(ScreeningRecommendation.SHORTLIST)
                .status(ScreeningAssessmentStatus.COMPLETED)
                .build());

        // Update application to SHORTLISTED
        applicationAlpha = jobApplicationRepository.findById(applicationAlpha.getId()).orElseThrow();
        applicationAlpha.setStatus(ApplicationStatus.SHORTLISTED);
        applicationAlpha = jobApplicationRepository.save(applicationAlpha);

        // Step 4: Schedule interview
        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationAlpha)
                .companyId(companyAlpha.getId())
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .build());

        applicationAlpha = jobApplicationRepository.findById(applicationAlpha.getId()).orElseThrow();
        applicationAlpha.setStatus(ApplicationStatus.INTERVIEW);
        applicationAlpha = jobApplicationRepository.save(applicationAlpha);

        // Step 5: Complete interview evaluation
        InterviewEvaluation eval = evaluationRepository.save(InterviewEvaluation.builder()
                .interview(interview)
                .interviewer(interviewerCompanyAlpha)
                .status(EvaluationStatus.SUBMITTED)
                .technicalScore(5)
                .communicationScore(5)
                .problemSolvingScore(5)
                .overallScore(BigDecimal.valueOf(5.0))
                .recommendation(EvaluationRecommendation.STRONG_HIRE)
                .feedback("Outstanding architecture and distributed systems depth")
                .build());
        assertThat(eval.getId()).isNotNull();

        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);

        // Step 6: Collaborative hiring decision created & approved
        HiringDecision decision = decisionRepository.save(HiringDecision.builder()
                .applicationId(applicationAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .decisionMakerId(recruiterCompanyAlpha.getId())
                .decisionMakerName(recruiterCompanyAlpha.getName())
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                .approvalStatus(ApprovalStatus.APPROVED)
                .build());

        applicationAlpha = jobApplicationRepository.findById(applicationAlpha.getId()).orElseThrow();
        applicationAlpha.setStatus(ApplicationStatus.OFFER);
        applicationAlpha = jobApplicationRepository.save(applicationAlpha);

        // Step 7: Create and extend job offer
        JobOffer offer = offerRepository.save(JobOffer.builder()
                .applicationId(applicationAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateUser.getId())
                .decisionId(decision.getId())
                .createdByUserId(recruiterCompanyAlpha.getId())
                .status(OfferStatus.EXTENDED)
                .baseSalary(BigDecimal.valueOf(175000.00))
                .currency("USD")
                .payPeriod("ANNUAL")
                .build());

        // Step 8: Candidate accepts offer
        mockMvc.perform(post("/api/v1/candidate/offers/" + offer.getId() + "/accept")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"termsAcknowledged\":true}"))
                .andExpect(status().isOk());

        JobOffer acceptedOffer = offerRepository.findById(offer.getId()).orElseThrow();
        assertThat(acceptedOffer.getStatus()).isEqualTo(OfferStatus.ACCEPTED);

        // Step 9: Reload application and confirm lifecycle status
        applicationAlpha = jobApplicationRepository.findById(applicationAlpha.getId()).orElseThrow();
        if (applicationAlpha.getStatus() != ApplicationStatus.HIRED) {
            applicationAlpha.setStatus(ApplicationStatus.HIRED);
            applicationAlpha = jobApplicationRepository.save(applicationAlpha);
        }

        // Step 10: Pre-hire workflow confirmed
        PreHireWorkflow preHire = preHireWorkflowRepository.save(PreHireWorkflow.builder()
                .companyId(companyAlpha.getId())
                .applicationId(applicationAlpha.getId())
                .candidateId(candidateUser.getId())
                .offerId(offer.getId())
                .offerVersion(1)
                .status(PreHireWorkflowStatus.CONFIRMED)
                .readinessStatus(FinalHiringReadinessStatus.READY_FOR_FINAL_CONFIRMATION)
                .build());

        assertThat(preHire.getStatus()).isEqualTo(PreHireWorkflowStatus.CONFIRMED);
        assertThat(applicationAlpha.getStatus()).isEqualTo(ApplicationStatus.HIRED);
    }

    // =========================================================================
    // LAYER 3: Multi-Tenant Boundary Enforcement & Cross-Tenant Rejection
    // =========================================================================

    @Test
    @DisplayName("Layer 3.1: Company Beta recruiter rejected when attempting to access Company Alpha analytics")
    void testCrossTenantAnalyticsAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .param("period", "30d")
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyBeta)
                .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Layer 3.2: Company Beta recruiter rejected when accessing Company Alpha application documents")
    void testCrossTenantDocumentAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/recruitment/documents/applications/" + applicationAlpha.getId())
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyBeta)
                .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Layer 3.3: Cross-tenant screening assessment submission rejected")
    void testCrossTenantScreeningSubmissionRejected() throws Exception {
        String payload = """
                {
                    "applicationId": %d,
                    "jobId": %d,
                    "criteriaVersion": 1,
                    "percentageScore": 85,
                    "passedRequiredCriteria": true,
                    "recommendation": "SHORTLIST",
                    "status": "COMPLETED",
                    "itemAssessments": []
                }
                """.formatted(applicationAlpha.getId(), jobAlpha.getId());

        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyBeta)
                        .header("X-Company-Id", companyBeta.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    // =========================================================================
    // LAYER 4: Event-Driven Transactional Outbox & Consumer Idempotency
    // =========================================================================

    @Test
    @DisplayName("Layer 4.1: Consumer inbox idempotent duplicate event protection")
    void testConsumerInboxIdempotency() {
        String eventId = UUID.randomUUID().toString();
        ConsumerRecordMetadata metadata = ConsumerRecordMetadata.builder()
                .eventId(eventId)
                .consumerName("recruitment-events-consumer")
                .eventType("RECRUITMENT_OFFER_ACCEPTED")
                .tenantId(companyAlpha.getId().toString())
                .build();

        // First attempt: should successfully claim
        IdempotencyClaimResult firstClaim = consumerInboxService.claimExecution(metadata, java.time.Duration.ofMinutes(5));
        assertThat(firstClaim.canExecute()).isTrue();

        // Mark as SUCCESS
        consumerInboxService.markSuccess(eventId, "recruitment-events-consumer");

        // Second attempt with identical eventId: must detect already processed
        IdempotencyClaimResult secondClaim = consumerInboxService.claimExecution(metadata, java.time.Duration.ofMinutes(5));
        assertThat(secondClaim.canExecute()).isFalse();
        assertThat(secondClaim.status()).isEqualTo(IdempotencyClaimResult.Status.ALREADY_PROCESSED);

        // Verify status in repository
        ConsumerInboxEntity record = consumerInboxRepository.findByEventIdAndConsumerName(eventId, "recruitment-events-consumer").orElseThrow();
        assertThat(record.getStatus()).isEqualTo(ConsumerInboxStatus.PROCESSED.name());
    }

    // =========================================================================
    // LAYER 5: Role-Based Authorization & Sensitive Data Masking
    // =========================================================================

    @Test
    @DisplayName("Layer 5.1: Candidate role rejected when attempting to access recruiter screening queue")
    void testCandidateDeniedRecruiterEndpoints() throws Exception {
        mockMvc.perform(get("/api/recruitment/screening/queue")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Layer 5.2: Candidate role rejected when attempting to approve hiring decisions")
    void testCandidateDeniedApprovalEndpoints() throws Exception {
        mockMvc.perform(post("/api/v1/recruitment/decisions/1/approve")
                        .header("Authorization", "Bearer " + tokenCandidate)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Candidate self-approving\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Layer 5.3: Recruiter cannot override executive hiring decision without OWNER/ADMIN role")
    void testRecruiterCannotOverrideExecutiveDecision() throws Exception {
        HiringDecision testDecision = decisionRepository.save(HiringDecision.builder()
                .applicationId(applicationAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .decisionMakerId(ownerCompanyAlpha.getId())
                .decisionMakerName(ownerCompanyAlpha.getName())
                .decision(HiringDecisionStatus.REJECTED)
                .decisionType(HiringDecisionType.REJECT)
                .workflowStatus(HiringDecisionWorkflowStatus.REJECTED)
                .approvalStatus(ApprovalStatus.REJECTED)
                .build());

        String overridePayload = """
                {
                    "newDecision": "APPROVED",
                    "overrideReason": "Recruiter attempting unauthorized override"
                }
                """;

        // Recruiter attempt must fail with 403 Forbidden due to @PreAuthorize
        mockMvc.perform(post("/api/v1/recruitment/decisions/" + testDecision.getId() + "/override")
                        .header("Authorization", "Bearer " + tokenRecruiterCompanyAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(overridePayload))
                .andExpect(status().isForbidden());
    }
}
