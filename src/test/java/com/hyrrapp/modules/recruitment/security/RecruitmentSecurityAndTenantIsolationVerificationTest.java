package com.hyrrapp.modules.recruitment.security;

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
import com.hyrrapp.modules.recruitment.cache.RecruitmentCacheKeyService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 38: Recruitment Security, Authorization & Tenant-Isolation Verification Suite.
 *
 * Provides comprehensive, evidence-based security testing across:
 * 1. Authentication Security (Missing, malformed, expired, tampered, disabled tokens)
 * 2. Role-Based Access Control (Candidate isolation, recruiter boundaries, executive restrictions)
 * 3. Multi-Tenant Isolation (Cross-tenant reads, writes, deletes, exports across companies)
 * 4. Object-Level Authorization & Confidentiality (Candidate offer & evidence privacy, blind interview reviews)
 * 5. Input Validation & Mass Assignment Protection (Protected field tampering rejection)
 * 6. Cache & Service-to-Service Trust Boundaries (Deterministic cache key isolation, internal endpoint protection)
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 38: Recruitment Security, Authorization & Tenant-Isolation Verification")
public class RecruitmentSecurityAndTenantIsolationVerificationTest {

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
    private JobOfferRepository offerRepository;

    @Autowired
    private HiringDecisionRepository decisionRepository;

    @Autowired
    private ApplicationDocumentRepository documentRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewEvaluationRepository evaluationRepository;

    @Autowired
    private PreHireWorkflowRepository preHireWorkflowRepository;

    @Autowired
    private PreHireVerificationCaseRepository preHireCaseRepository;

    @Autowired
    private PreHireRequirementTemplateRepository templateRepository;

    @Autowired
    private RecruitmentCacheKeyService cacheKeyService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    // Test Fixtures
    private Company companyAlpha;
    private Company companyBeta;

    private User candidateAlpha;
    private User candidateBeta;
    private User recruiterAlpha;
    private User recruiterBeta;
    private User hiringManagerAlpha;
    private User disabledUser;

    private String tokenCandidateAlpha;
    private String tokenCandidateBeta;
    private String tokenRecruiterAlpha;
    private String tokenRecruiterBeta;
    private String tokenHiringManagerAlpha;

    private JobPosting jobAlpha;
    private JobPosting jobBeta;
    private JobApplication appAlpha;
    private JobApplication appBeta;
    private JobOffer offerAlpha;
    private JobOffer offerBeta;
    private HiringDecision decisionAlpha;
    private PreHireWorkflow workflowAlpha;
    private PreHireVerificationCase caseAlpha;
    private ApplicationDocument documentAlpha;

    @BeforeAll
    void setupFixtures() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());

        // 1. Setup Isolated Companies
        companyAlpha = companyRepository.save(Company.builder()
                .name("Alpha Security Corp")
                .domain("alphasec.example.com")
                .description("Primary tenant for Module 38 verification")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        companyBeta = companyRepository.save(Company.builder()
                .name("Beta Competitor Ltd")
                .domain("betasec.example.com")
                .description("Adversarial/isolated tenant for cross-tenant testing")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        SubscriptionPlanEntity recruitmentPlan = subscriptionPlanRepository.save(SubscriptionPlanEntity.builder()
                .name("Recruitment Security Enterprise")
                .code("RECRUITMENT_ENTERPRISE_M38")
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

        // 2. Setup Users across Roles and Tenants
        candidateAlpha = createTestUser("Alice Candidate", "alice.sec@candidate.example.com", Role.USER, true);
        candidateBeta = createTestUser("Bob Candidate", "bob.sec@candidate.example.com", Role.USER, true);
        recruiterAlpha = createTestUser("Rachel Recruiter Alpha", "rachel.sec@alphacorp.example.com", Role.RECRUITER, true);
        recruiterBeta = createTestUser("Randy Recruiter Beta", "randy.sec@betacorp.example.com", Role.RECRUITER, true);
        hiringManagerAlpha = createTestUser("Harry Manager Alpha", "harry.sec@alphacorp.example.com", Role.HIRING_MANAGER, true);
        disabledUser = createTestUser("Disabled Dave", "dave.sec@disabled.example.com", Role.RECRUITER, false);

        // 3. Setup Memberships
        CompanyMember memberRecruiterAlpha = companyMemberRepository.save(CompanyMember.builder()
                .company(companyAlpha)
                .user(recruiterAlpha)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        CompanyMember memberHMAlpha = companyMemberRepository.save(CompanyMember.builder()
                .company(companyAlpha)
                .user(hiringManagerAlpha)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        CompanyMember memberRecruiterBeta = companyMemberRepository.save(CompanyMember.builder()
                .company(companyBeta)
                .user(recruiterBeta)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Generate JWT Tokens
        tokenCandidateAlpha = createJwtToken(candidateAlpha, List.of());
        tokenCandidateBeta = createJwtToken(candidateBeta, List.of());
        tokenRecruiterAlpha = createJwtToken(recruiterAlpha, List.of(memberRecruiterAlpha));
        tokenRecruiterBeta = createJwtToken(recruiterBeta, List.of(memberRecruiterBeta));
        tokenHiringManagerAlpha = createJwtToken(hiringManagerAlpha, List.of(memberHMAlpha));

        // 5. Setup Jobs and Applications
        jobAlpha = jobPostingRepository.save(JobPosting.builder()
                .company(companyAlpha.getName())
                .companyId(companyAlpha.getId())
                .title("Senior Security Engineer")
                .description("Cloud and application security verification")
                .status("ACTIVE")
                .location("Bengaluru, IN")
                .publishedAt(LocalDateTime.now().minusDays(3))
                .expiresAt(LocalDateTime.now().plusDays(60))
                .requireResume(false)
                .applicationsCount(0)
                .build());

        jobBeta = jobPostingRepository.save(JobPosting.builder()
                .company(companyBeta.getName())
                .companyId(companyBeta.getId())
                .title("Lead Penetration Tester")
                .description("Red team operations")
                .status("ACTIVE")
                .location("Remote")
                .publishedAt(LocalDateTime.now().minusDays(3))
                .expiresAt(LocalDateTime.now().plusDays(60))
                .requireResume(false)
                .applicationsCount(0)
                .build());

        appAlpha = jobApplicationRepository.save(JobApplication.builder()
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .user(candidateAlpha)
                .assignedRecruiterId(recruiterAlpha.getId())
                .candidateNameSnapshot(candidateAlpha.getName())
                .candidateEmailSnapshot(candidateAlpha.getEmail())
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .build());

        appBeta = jobApplicationRepository.save(JobApplication.builder()
                .jobId(jobBeta.getId())
                .companyId(companyBeta.getId())
                .companyName(companyBeta.getName())
                .jobTitle(jobBeta.getTitle())
                .user(candidateBeta)
                .assignedRecruiterId(recruiterBeta.getId())
                .candidateNameSnapshot(candidateBeta.getName())
                .candidateEmailSnapshot(candidateBeta.getEmail())
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now())
                .build());

        // 6. Setup Documents
        documentAlpha = documentRepository.save(ApplicationDocument.builder()
                .applicationId(appAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateAlpha.getId())
                .documentCategory(RecruitmentDocumentCategory.RESUME)
                .verificationStatus(DocumentVerificationStatus.VERIFIED)
                .originalFilename("Alice_Security_Resume.pdf")
                .storageReference("/storage/alpha/docs/resume_alice.pdf")
                .mimeType("application/pdf")
                .fileSize(4096L)
                .fileChecksum(UUID.randomUUID().toString())
                .build());

        // 7. Setup Hiring Decisions & Offers
        decisionAlpha = decisionRepository.save(HiringDecision.builder()
                .applicationId(appAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .decisionMakerId(recruiterAlpha.getId())
                .decisionMakerName(recruiterAlpha.getName())
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                .approvalStatus(ApprovalStatus.APPROVED)
                .build());

        offerAlpha = offerRepository.save(JobOffer.builder()
                .applicationId(appAlpha.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateAlpha.getId())
                .decisionId(decisionAlpha.getId())
                .createdByUserId(recruiterAlpha.getId())
                .status(OfferStatus.EXTENDED)
                .baseSalary(BigDecimal.valueOf(185000.00))
                .currency("USD")
                .payPeriod("ANNUAL")
                .build());

        offerBeta = offerRepository.save(JobOffer.builder()
                .applicationId(appBeta.getId())
                .jobId(jobBeta.getId())
                .companyId(companyBeta.getId())
                .candidateId(candidateBeta.getId())
                .createdByUserId(recruiterBeta.getId())
                .status(OfferStatus.EXTENDED)
                .baseSalary(BigDecimal.valueOf(160000.00))
                .currency("USD")
                .payPeriod("ANNUAL")
                .build());

        // 8. Setup Pre-Hire Workflow & Cases
        workflowAlpha = preHireWorkflowRepository.save(PreHireWorkflow.builder()
                .applicationId(appAlpha.getId())
                .companyId(companyAlpha.getId())
                .candidateId(candidateAlpha.getId())
                .offerId(offerAlpha.getId())
                .offerVersion(1)
                .status(PreHireWorkflowStatus.IN_PROGRESS)
                .build());

        caseAlpha = preHireCaseRepository.save(PreHireVerificationCase.builder()
                .workflow(workflowAlpha)
                .companyId(companyAlpha.getId())
                .category(PreHireRequirementCategory.IDENTITY)
                .requirementKey("id_verification")
                .requirementName("National Identity Verification")
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .isMandatory(true)
                .build());
    }

    private User createTestUser(String name, String email, Role role, boolean enabled) {
        return userRepository.findByEmail(email).orElseGet(() ->
                userRepository.save(User.builder()
                        .name(name)
                        .firstName(name.split(" ")[0])
                        .lastName(name.split(" ").length > 1 ? name.split(" ")[1] : "Tester")
                        .email(email)
                        .password(passwordEncoder.encode("SecurityPass999!"))
                        .role(role)
                        .active(enabled)
                        .enabled(enabled)
                        .build()));
    }

    private String createJwtToken(User user, List<CompanyMember> memberships) {
        UserPrincipal principal = UserPrincipal.create(user, memberships);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    // =========================================================================
    // SECTION 1: Authentication Security & Token Integrity Verification
    // =========================================================================

    @Test
    @DisplayName("Sec-Auth-1: Missing token must be rejected with 401 Unauthorized")
    void testAuthenticationMissingTokenRejection() throws Exception {
        mockMvc.perform(get("/api/v1/recruitment/decisions/eligibility")
                        .param("applicationId", appAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sec-Auth-2: Malformed JWT token must be rejected with 401 Unauthorized")
    void testAuthenticationMalformedTokenRejection() throws Exception {
        mockMvc.perform(get("/api/v1/recruitment/decisions/eligibility")
                        .param("applicationId", appAlpha.getId().toString())
                        .header("Authorization", "Bearer invalid.malformed.header.payload.signature")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sec-Auth-3: Expired JWT token must be rejected with 401 Unauthorized")
    void testAuthenticationExpiredTokenRejection() throws Exception {
        // Construct expired token using valid HMAC signing key
        Date past = new Date(System.currentTimeMillis() - 86400000L); // 24 hours ago
        Date pastExpiry = new Date(System.currentTimeMillis() - 3600000L); // 1 hour ago

        String expiredToken = Jwts.builder()
                .subject(candidateAlpha.getEmail())
                .claim("userId", candidateAlpha.getId())
                .claim("role", candidateAlpha.getRole().name())
                .issuedAt(past)
                .expiration(pastExpiry)
                .signWith(Keys.hmacShaKeyFor("a-very-long-test-secret-key-that-exceeds-256-bits-for-security-testing!".getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/v1/candidate/offers")
                        .header("Authorization", "Bearer " + expiredToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sec-Auth-4: Tampered signature must be rejected with 401 Unauthorized")
    void testAuthenticationTamperedSignatureRejection() throws Exception {
        // Tamper signature of a valid token
        String tamperedToken = tokenCandidateAlpha.substring(0, tokenCandidateAlpha.length() - 8) + "badSig==";

        mockMvc.perform(get("/api/v1/candidate/offers")
                        .header("Authorization", "Bearer " + tamperedToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sec-Auth-5: Disabled/inactive user account must be rejected with 401/403")
    void testAuthenticationDisabledAccountRejection() throws Exception {
        String tokenDisabled = createJwtToken(disabledUser, List.of());

        mockMvc.perform(get("/api/recruiter/analytics")
                        .header("Authorization", "Bearer " + tokenDisabled)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().is4xxClientError());
    }

    // =========================================================================
    // SECTION 2: Role-Based Access Control (RBAC) & Principle of Least Privilege
    // =========================================================================

    @Test
    @DisplayName("Sec-RBAC-1: Candidate role must be blocked from recruiter screening queue (403 Forbidden)")
    void testCandidateBlockedFromRecruiterScreeningQueue() throws Exception {
        mockMvc.perform(get("/api/recruitment/screening/queue")
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sec-RBAC-2: Candidate role must be blocked from recruiter analytics (403 Forbidden)")
    void testCandidateBlockedFromRecruiterAnalytics() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sec-RBAC-3: Candidate role must be blocked from approving hiring decisions (403 Forbidden)")
    void testCandidateBlockedFromHiringDecisions() throws Exception {
        mockMvc.perform(post("/api/v1/recruitment/decisions/" + decisionAlpha.getId() + "/approve")
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Unauthorized approval attempt\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sec-RBAC-4: Recruiter without executive privilege cannot override decision (403 Forbidden)")
    void testRecruiterBlockedFromExecutiveDecisionOverride() throws Exception {
        mockMvc.perform(post("/api/v1/recruitment/decisions/" + decisionAlpha.getId() + "/override")
                        .header("Authorization", "Bearer " + tokenRecruiterAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newDecision\":\"APPROVED\",\"overrideReason\":\"Recruiter attempting unauthorized override\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sec-RBAC-5: Recruiter cannot approve offer without executive role (403 Forbidden)")
    void testRecruiterBlockedFromApprovingOfferWithoutExecutiveRole() throws Exception {
        mockMvc.perform(post("/api/v1/recruitment/offers/" + offerAlpha.getId() + "/approve")
                        .header("Authorization", "Bearer " + tokenRecruiterAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approved\":true,\"approvalNotes\":\"Self approval attempt\"}"))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // SECTION 3: Multi-Tenant Boundary Security & Cross-Tenant Rejection
    // =========================================================================

    @Test
    @DisplayName("Sec-Tenant-1: Company Beta cannot query Company Alpha analytics (403 Forbidden)")
    void testCrossTenantAnalyticsAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/recruiter/analytics")
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterBeta)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Sec-Tenant-2: Company Beta cannot read Company Alpha candidate documents (401/403)")
    void testCrossTenantDocumentAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/recruitment/documents/applications/" + appAlpha.getId())
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterBeta)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-Tenant-3: Company Beta cannot submit screening evaluation on Company Alpha application (401/403)")
    void testCrossTenantScreeningSubmissionForbidden() throws Exception {
        mockMvc.perform(post("/api/recruitment/screening/submit")
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterBeta)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + appAlpha.getId() + ",\"decision\":\"SHORTLIST\"}"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-Tenant-4: Company Beta cannot download Company Alpha offer document (401/403)")
    void testCrossTenantOfferDownloadForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/recruitment/offers/" + offerAlpha.getId() + "/document")
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterBeta)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-Tenant-5: Company Beta cannot read Company Alpha decision eligibility (401/403)")
    void testCrossTenantDecisionEligibilityForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/recruitment/decisions/eligibility")
                        .param("applicationId", appAlpha.getId().toString())
                        .param("companyId", companyAlpha.getId().toString())
                        .header("Authorization", "Bearer " + tokenRecruiterBeta)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    // =========================================================================
    // SECTION 4: Object-Level Authorization & Confidentiality (IDOR Protection)
    // =========================================================================

    @Test
    @DisplayName("Sec-IDOR-1: Candidate Alpha cannot access Candidate Beta offer details (401/403)")
    void testCandidateCannotAccessOtherCandidateOffer() throws Exception {
        mockMvc.perform(get("/api/v1/candidate/offers/" + offerBeta.getId())
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-IDOR-2: Candidate Alpha cannot accept Candidate Beta offer (401/403)")
    void testCandidateCannotAcceptOtherCandidateOffer() throws Exception {
        mockMvc.perform(post("/api/v1/candidate/offers/" + offerBeta.getId() + "/accept")
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true,\"termsAcknowledged\":true}"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-IDOR-3: Candidate Beta cannot view Candidate Alpha pre-hire verification evidence (401/403)")
    void testCandidateCannotViewOtherCandidatePreHireEvidence() throws Exception {
        mockMvc.perform(get("/api/candidate/pre-hire/cases/" + caseAlpha.getId() + "/evidence")
                        .header("Authorization", "Bearer " + tokenCandidateBeta)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }

    @Test
    @DisplayName("Sec-Conf-1: Candidate cannot view internal interviewer scorecards/evaluations (403 Forbidden)")
    void testCandidateCannotViewInterviewerScorecard() throws Exception {
        Interview interview = interviewRepository.save(Interview.builder()
                .application(appAlpha)
                .companyId(companyAlpha.getId())
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.SCHEDULED)
                .interviewType(InterviewType.VIDEO)
                .durationMinutes(60)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .build());

        mockMvc.perform(get("/api/v1/interviews/" + interview.getId() + "/evaluations/scorecard")
                        .header("Authorization", "Bearer " + tokenCandidateAlpha)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // SECTION 5: Request Validation & Mass Assignment Protection
    // =========================================================================

    @Test
    @DisplayName("Sec-MassAssign-1: Injected 'status=APPROVED' in offer submission must NOT bypass approval")
    void testMassAssignmentOfferStatusTamperingPrevented() throws Exception {
        JobApplication appMass = jobApplicationRepository.save(JobApplication.builder()
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .companyName(companyAlpha.getName())
                .jobTitle(jobAlpha.getTitle())
                .user(candidateAlpha)
                .candidateNameSnapshot(candidateAlpha.getName())
                .candidateEmailSnapshot(candidateAlpha.getEmail())
                .status(ApplicationStatus.OFFER)
                .appliedDate(LocalDate.now())
                .build());

        decisionRepository.save(HiringDecision.builder()
                .applicationId(appMass.getId())
                .jobId(jobAlpha.getId())
                .companyId(companyAlpha.getId())
                .decisionMakerId(recruiterAlpha.getId())
                .decisionMakerName(recruiterAlpha.getName())
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                .approvalStatus(ApprovalStatus.APPROVED)
                .build());

        // Attempting mass-assignment by injecting status = APPROVED into offer draft/submit
        mockMvc.perform(post("/api/v1/recruitment/offers/draft")
                        .header("Authorization", "Bearer " + tokenRecruiterAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicationId\":" + appMass.getId() + ",\"baseSalary\":120000.00,\"status\":\"APPROVED\",\"requiresApproval\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("Sec-Validation-1: Malformed JSON or missing required fields must return 400 Bad Request")
    void testInputValidationMissingRequiredFieldsRejected() throws Exception {
        // Missing baseSalary and applicationId
        mockMvc.perform(post("/api/v1/recruitment/offers")
                        .header("Authorization", "Bearer " + tokenRecruiterAlpha)
                        .header("X-Company-Id", companyAlpha.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"USD\"}"))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // SECTION 6: Cache Isolation & Internal Service Security Boundaries
    // =========================================================================

    @Test
    @DisplayName("Sec-Cache-1: Recruitment cache key service guarantees strict tenant isolation")
    void testCacheKeyTenantIsolationEnforced() {
        String keyAlpha = cacheKeyService.getSummaryKey(companyAlpha.getId(), "30d");
        String keyBeta = cacheKeyService.getSummaryKey(companyBeta.getId(), "30d");

        assertThat(keyAlpha).contains(":tenant:" + companyAlpha.getId() + ":");
        assertThat(keyBeta).contains(":tenant:" + companyBeta.getId() + ":");
        assertThat(keyAlpha).isNotEqualTo(keyBeta);

        String patternAlpha = cacheKeyService.getTenantPattern(companyAlpha.getId());
        assertThat(patternAlpha).isEqualTo("hirr:recruitment:v1:tenant:" + companyAlpha.getId() + ":*");
    }

    @Test
    @DisplayName("Sec-Service-1: Direct call to /internal/** without authenticated internal service credentials must be rejected")
    void testDirectInternalServiceCallWithoutSecretRejected() throws Exception {
        mockMvc.perform(get("/internal/status")
                        .header("Authorization", "Bearer " + tokenRecruiterAlpha)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));
    }
}

