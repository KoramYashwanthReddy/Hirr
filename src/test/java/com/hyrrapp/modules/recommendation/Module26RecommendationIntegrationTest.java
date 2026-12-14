package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.entity.UserStatus;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserProfileJsonStore;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class Module26RecommendationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileJsonStore userProfileRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User candidateUser;
    private String candidateToken;

    private User recruiterUser;
    private String recruiterToken;

    private Company company;
    private JobPosting activeJob;
    private JobPosting inactiveJob;

    @AfterEach
    void cleanupCandidateSkills() {
        if (candidateUser != null && candidateUser.getId() != null) {
            userSkillRepository.deleteAll(userSkillRepository.findByUserId(candidateUser.getId()));
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Create Company
        company = companyRepository.save(Company.builder()
                .name("TechCorp " + suffix)
                .domain(suffix + ".techcorp.com")
                .email("contact@" + suffix + ".techcorp.com")
                .industry("Technology")
                .build());

        // 2. Create Candidate
        candidateUser = userRepository.save(User.builder()
                .firstName("Alex")
                .lastName("Dev")
                .email("candidate_" + suffix + "@test.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        userProfileRepository.save(UserProfile.builder()
                .user(candidateUser)
                .firstName("Alex")
                .lastName("Dev")
                .country("India")
                .state("Karnataka")
                .city("Bengaluru")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .headline("Senior Java Engineer")
                .publicVisibility(true)
                .build());

        Skill javaSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.save(Skill.builder().name("Java").category("Backend").build()));
        userSkillRepository.save(UserSkill.builder()
                .user(candidateUser)
                .skill(javaSkill)
                .proficiencyLevel("EXPERT")
                .yearsOfExperience(5.0)
                .primary(true)
                .build());

        UserPrincipal candidatePrincipal = UserPrincipal.create(candidateUser);
        UsernamePasswordAuthenticationToken candidateAuth =
                new UsernamePasswordAuthenticationToken(candidatePrincipal, null, candidatePrincipal.getAuthorities());
        candidateToken = jwtTokenProvider.generateToken(candidateAuth);

        // 3. Create Recruiter
        recruiterUser = userRepository.save(User.builder()
                .firstName("Sarah")
                .lastName("Recruiter")
                .email("recruiter_" + suffix + "@test.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());

        CompanyMember recruiterMember = companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterUser)
                .company(company)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        UserPrincipal recruiterPrincipal = UserPrincipal.create(recruiterUser, List.of(recruiterMember));
        UsernamePasswordAuthenticationToken recruiterAuth =
                new UsernamePasswordAuthenticationToken(recruiterPrincipal, null, recruiterPrincipal.getAuthorities());
        recruiterToken = jwtTokenProvider.generateToken(recruiterAuth);

        // 4. Create Active Job
        activeJob = jobPostingRepository.save(JobPosting.builder()
                .companyId(company.getId())
                .title("Senior Java Distributed Systems Engineer")
                .company(company.getName())
                .location("Bengaluru, Remote")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Mid-Senior level")
                .skills("Java, Spring Boot, PostgreSQL, Redis")
                .status("ACTIVE")
                .applicationsCount(2)
                .createdAt(LocalDateTime.now())
                .build());

        // 5. Create Inactive Job (Should be excluded)
        inactiveJob = jobPostingRepository.save(JobPosting.builder()
                .companyId(company.getId())
                .title("Archived Python Intern")
                .company(company.getName())
                .location("Hyderabad")
                .skills("Python")
                .status("CLOSED")
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("Candidate: Should retrieve personalized job recommendations with match scores")
    void testGetRecommendedJobs_Success() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("minScore", "50")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", not(empty())))
                .andExpect(jsonPath("$.data.content[0].matchScore", greaterThan(0)));
    }

    @Test
    @DisplayName("Candidate: Should retrieve single job recommendation detail and explanation")
    void testGetRecommendedJobDetail_Success() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs/" + activeJob.getId())
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value(activeJob.getTitle()))
                .andExpect(jsonPath("$.data.explanation", notNullValue()));
    }

    @Test
    @DisplayName("Candidate: Should submit recommendation feedback successfully")
    void testSubmitJobRecommendationFeedback_Success() throws Exception {
        String payload = "{\"feedbackType\":\"RELEVANT\",\"reason\":\"Strong alignment with backend experience\"}";

        mockMvc.perform(post("/api/v1/recommendations/jobs/" + activeJob.getId() + "/feedback")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("RECORDED"));
    }

    @Test
    @DisplayName("Recruiter: Should retrieve ranked compatible candidates for authorized job requisition")
    void testGetRecommendedCandidatesForJob_Success() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + activeJob.getId() + "/recommended-candidates")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .header("X-Company-ID", company.getId())
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("Security: Regular candidate cannot access recruiter candidate recommendations")
    void testRecruiterCandidateRecommendations_ForbiddenForCandidate() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + activeJob.getId() + "/recommended-candidates")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Eligibility: Closed or inactive jobs must be excluded from candidate recommendations")
    void testInactiveJobExcludedFromRecommendations() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("minScore", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[*].title", not(hasItem("Archived Python Intern"))));
    }

    @Test
    @DisplayName("Explainability: Match reason factors endpoint returns supported criteria categories")
    void testGetExplainabilityFactors_Success() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/explain/factors")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", not(empty())));
    }
}
