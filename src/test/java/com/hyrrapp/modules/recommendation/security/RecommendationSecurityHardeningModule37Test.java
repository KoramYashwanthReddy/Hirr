package com.hyrrapp.modules.recommendation.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.diversity.DiversityConfigDto;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingConfigDto;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import com.hyrrapp.modules.user.repository.UserProfileJsonStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 37: Recommendation Security, Privacy & Tenant Isolation Hardening Tests")
class RecommendationSecurityHardeningModule37Test {

    private MockMvc mockMvc;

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
    private InterviewRepository interviewRepository;

    @Autowired
    private UserProfileJsonStore userProfileRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    // Tenant A
    private Company companyA;
    private User ownerA;
    private User recruiterA;
    private User hiringManagerA;
    private JobPosting jobA;

    // Tenant B
    private Company companyB;
    private User ownerB;
    private JobPosting jobB;

    // Independent users
    private User candidateUser;
    private User interviewerUser;
    private User unaffiliatedRecruiter;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Setup Tenant A
        companyA = companyRepository.save(Company.builder()
                .name("Alpha Technologies")
                .domain("alphatech.com")
                .industry("Cloud Software")
                .build());

        ownerA = userRepository.save(User.builder()
                .firstName("Alice").lastName("OwnerA")
                .email("alice.owner@alphatech.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(ownerA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        recruiterA = userRepository.save(User.builder()
                .firstName("Ron").lastName("RecruiterA")
                .email("ron.recruiter@alphatech.com")
                .password("encoded_pass")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        hiringManagerA = userRepository.save(User.builder()
                .firstName("Harry").lastName("HiringManagerA")
                .email("harry.hm@alphatech.com")
                .password("encoded_pass")
                .role(Role.HIRING_MANAGER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(hiringManagerA)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        jobA = jobPostingRepository.save(JobPosting.builder()
                .company(companyA.getName())
                .companyId(companyA.getId())
                .companyDomain(companyA.getDomain())
                .title("Staff Cloud Architect")
                .description("Distributed systems architecture role")
                .employmentType("FULL_TIME")
                .location("Remote")
                .salaryRange("$180,000 - $240,000")
                .status("ACTIVE")
                .skills("Java, AWS, Kubernetes")
                .build());

        // 2. Setup Tenant B
        companyB = companyRepository.save(Company.builder()
                .name("Beta Global Financial")
                .domain("betaglobal.com")
                .industry("Fintech")
                .build());

        ownerB = userRepository.save(User.builder()
                .firstName("Bob").lastName("OwnerB")
                .email("bob.owner@betaglobal.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(ownerB)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        jobB = jobPostingRepository.save(JobPosting.builder()
                .company(companyB.getName())
                .companyId(companyB.getId())
                .companyDomain(companyB.getDomain())
                .title("Quant Risk Analyst")
                .description("Algorithmic risk evaluation")
                .employmentType("FULL_TIME")
                .location("New York, NY")
                .salaryRange("$200,000 - $280,000")
                .status("ACTIVE")
                .skills("Python, C++, Risk Modeling")
                .build());

        // 3. Setup Candidates and Interviewers
        candidateUser = userRepository.save(User.builder()
                .firstName("Charlie").lastName("Candidate")
                .email("charlie.candidate@example.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        interviewerUser = userRepository.save(User.builder()
                .firstName("Ian").lastName("Interviewer")
                .email("ian.interviewer@alphatech.com")
                .password("encoded_pass")
                .role(Role.INTERVIEWER)
                .active(true)
                .build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerUser)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        unaffiliatedRecruiter = userRepository.save(User.builder()
                .firstName("Rogue").lastName("Recruiter")
                .email("rogue.recruiter@freelance.org")
                .password("encoded_pass")
                .role(Role.RECRUITER)
                .active(true)
                .build());
    }

    private String tokenFor(User user) {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }

    // =========================================================================
    // 1. AUTHENTICATION ENFORCEMENT ON CONFIG
    // =========================================================================

    @Test
    @DisplayName("Phase 2: Anonymous user accessing tenant config returns 401 Unauthorized")
    void testAnonymous_AccessingTenantConfig_Returns401() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/config/tenant/" + companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // 2. MULTI-TENANT ISOLATION: RECOMMENDATION CONFIG
    // =========================================================================

    @Test
    @DisplayName("Phase 5: Company Owner A attempting to read Company B tenant config returns 403 Forbidden")
    void testCompanyOwnerA_ReadingCompanyBConfig_Returns403() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/config/tenant/" + companyB.getId())
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Phase 5: Authorized Company Owner A reading own tenant config returns 200 OK")
    void testCompanyOwnerA_ReadingOwnCompanyConfig_Returns200() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/config/tenant/" + companyA.getId())
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // 3. MULTI-TENANT ISOLATION: DIVERSITY & CACHE CONTROLS
    // =========================================================================

    @Test
    @DisplayName("Phase 5: Company Owner A updating Company B diversity config returns 403 Forbidden")
    void testCompanyOwnerA_UpdatingCompanyBDiversityConfig_Returns403() throws Exception {
        DiversityConfigDto req = DiversityConfigDto.builder()
                .diversityEnabled(true)
                .maxPerCompany(3)
                .freshnessDecayDays(14)
                .build();

        mockMvc.perform(put("/api/v1/recommendations/diversity/config")
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .param("companyId", String.valueOf(companyB.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Phase 5: Company Owner A evicting Company B diversity cache returns 403 Forbidden")
    void testCompanyOwnerA_ClearingCompanyBDiversityCache_Returns403() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/diversity/cache/clear")
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .param("companyId", String.valueOf(companyB.getId()))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 4. MULTI-TENANT ISOLATION: RANKING & CACHE CONTROLS
    // =========================================================================

    @Test
    @DisplayName("Phase 5: Company Owner A updating Company B ranking config returns 403 Forbidden")
    void testCompanyOwnerA_UpdatingCompanyBRankingConfig_Returns403() throws Exception {
        RankingConfigDto req = RankingConfigDto.builder()
                .rankingEnabled(true)
                .defaultStrategy("HYBRID_SCORE")
                .candidatePoolLimit(100)
                .freshnessWeight(0.25)
                .preferenceWeight(0.35)
                .minScoreThreshold(75.0)
                .build();

        mockMvc.perform(put("/api/v1/recommendations/ranking/config")
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .param("companyId", String.valueOf(companyB.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Phase 5: Company Owner A evicting Company B ranking cache returns 403 Forbidden")
    void testCompanyOwnerA_ClearingCompanyBRankingCache_Returns403() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/ranking/cache/clear")
                        .header("Authorization", "Bearer " + tokenFor(ownerA))
                        .param("companyId", String.valueOf(companyB.getId()))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 5. CROSS-TENANT INTERVIEW PREPARATION DOSSIER IDOR PROTECTION
    // =========================================================================

    @Test
    @DisplayName("Phase 4: Recruiter A attempting to access Company B interview preparation dossier returns 403 Forbidden")
    void testRecruiterA_AccessingCompanyBInterviewDossier_Returns403() throws Exception {
        // Create an interview for Company B
        JobApplication appB = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyB.getId())
                .companyName(companyB.getName())
                .jobTitle(jobB.getTitle())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        Interview interviewB = interviewRepository.save(Interview.builder()
                .application(appB)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .interviewer(interviewerUser)
                .build());

        // Recruiter from Company A attempts to view dossier
        mockMvc.perform(get("/api/v1/recommendations/interview-prep/interviews/" + interviewB.getId())
                        .header("Authorization", "Bearer " + tokenFor(recruiterA))
                        .header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Phase 4: Assigned Interviewer accessing own assigned interview dossier returns 200 OK")
    void testAssignedInterviewer_AccessingOwnInterviewDossier_Returns200() throws Exception {
        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle(jobA.getTitle())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        Interview interviewA = interviewRepository.save(Interview.builder()
                .application(appA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .interviewer(interviewerUser)
                .build());

        mockMvc.perform(get("/api/v1/recommendations/interview-prep/interviews/" + interviewA.getId())
                        .header("Authorization", "Bearer " + tokenFor(interviewerUser))
                        .header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // 6. PRIVACY & DATA MINIMIZATION: RESTRICTED VISIBILITY
    // =========================================================================

    @Test
    @DisplayName("Phase 9: Recruiter accessing candidate with private visibility returns 404 Not Found")
    void testRecruiter_AccessingCandidateWithRestrictedVisibility_Returns404() throws Exception {
        // Set candidate's profile visibility to false
        userProfileRepository.save(UserProfile.builder()
                .user(candidateUser)
                .firstName(candidateUser.getFirstName())
                .lastName(candidateUser.getLastName())
                .country("United States")
                .state("California")
                .city("San Francisco")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .publicVisibility(false)
                .build());

        mockMvc.perform(get("/api/v1/recommendations/candidates/" + candidateUser.getId())
                        .header("Authorization", "Bearer " + tokenFor(recruiterA))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    // =========================================================================
    // 7. UNAFFILIATED RECRUITER ACTION REJECTION
    // =========================================================================

    @Test
    @DisplayName("Phase 3: Recruiter without active company membership attempting candidate actions returns 403 Forbidden")
    void testUnaffiliatedRecruiter_PerformingCandidateActions_Returns403() throws Exception {
        mockMvc.perform(post("/api/v1/recommendations/candidates/" + candidateUser.getId() + "/save")
                        .header("Authorization", "Bearer " + tokenFor(unaffiliatedRecruiter))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 8. HIRING MANAGER ROLE ALIGNMENT & TENANT ENFORCEMENT
    // =========================================================================

    @Test
    @DisplayName("Phase 3: Hiring Manager of Company A accessing own job candidate matches returns 200 OK")
    void testHiringManager_AccessingOwnJobCandidateMatches_Returns200() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + jobA.getId() + "/candidates")
                        .header("Authorization", "Bearer " + tokenFor(hiringManagerA))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Phase 5: Hiring Manager of Company A accessing Company B job candidate matches returns 403 Forbidden")
    void testHiringManager_AccessingCompanyBJobCandidateMatches_Returns403() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + jobB.getId() + "/candidates")
                        .header("Authorization", "Bearer " + tokenFor(hiringManagerA))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }
}
