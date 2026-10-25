package com.hyrrapp.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.recommendation.dto.*;
import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import com.hyrrapp.recommendation.service.CandidateJobMatchingService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = RecommendationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 38 — Career Intelligence & Recommendation Analytics Integration Tests")
public class Module38CareerIntelligenceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CandidateJobMatchingService matchingService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";

    private String candidateToken;
    private String companyRecruiterToken;
    private String unauthorizedRecruiterToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        Date expiry = new Date(now.getTime() + 3600000);

        // Candidate User 1001
        this.candidateToken = Jwts.builder()
                .subject("candidate.user@hyrrapp.io")
                .claim("userId", 1001L)
                .claim("role", "ROLE_USER")
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();

        // Recruiter for Company 99
        this.companyRecruiterToken = Jwts.builder()
                .subject("recruiter.corp@hyrrapp.io")
                .claim("userId", 2001L)
                .claim("role", "ROLE_RECRUITER")
                .claim("companyId", 99L)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();

        // Unauthorized Recruiter for Company 88
        this.unauthorizedRecruiterToken = Jwts.builder()
                .subject("other.recruiter@hyrrapp.io")
                .claim("userId", 3001L)
                .claim("role", "ROLE_RECRUITER")
                .claim("companyId", 88L)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();

        // Register job 501 for testing
        JobPostingCandidateView testJob = JobPostingCandidateView.builder()
                .id(501L)
                .title("Principal Cloud Architect")
                .company("Acme Enterprise Systems")
                .companyId(99L)
                .status("ACTIVE")
                .parsedRequiredSkills(List.of("Kubernetes", "Apache Kafka"))
                .parsedPreferredSkills(List.of("AWS", "Terraform"))
                .build();
        matchingService.registerJobPosting(testJob);
    }

    @Test
    @DisplayName("Test 1: Candidate skill inventory lifecycle (create, list, update, delete)")
    void testCandidateSkillInventoryLifecycle() throws Exception {
        // 1. Create skill
        CandidateSkillCreateRequest createReq = CandidateSkillCreateRequest.builder()
                .skillName("Kubernetes")
                .category(SkillCategory.CLOUD_DEVOPS)
                .proficiencyLevel(SkillProficiencyLevel.ADVANCED)
                .yearsOfExperience(3.5)
                .primary(true)
                .evidenceSource("Lead DevOps Engineer at FinCorp")
                .lastUsedYear(2026)
                .build();

        String createRes = mockMvc.perform(post("/api/v1/career-intelligence/skills")
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.skillName", is("Kubernetes")))
                .andExpect(jsonPath("$.data.normalizedName", is("kubernetes")))
                .andExpect(jsonPath("$.data.proficiencyLevel", is("ADVANCED")))
                .andExpect(jsonPath("$.data.verificationStatus", is("EVIDENCE_SUPPORTED")))
                .andReturn().getResponse().getContentAsString();

        Long skillId = objectMapper.readTree(createRes).get("data").get("id").asLong();

        // 2. List skills
        mockMvc.perform(get("/api/v1/career-intelligence/skills")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].skillName", is("Kubernetes")));

        // 3. Update skill
        CandidateSkillUpdateRequest updateReq = CandidateSkillUpdateRequest.builder()
                .proficiencyLevel(SkillProficiencyLevel.EXPERT)
                .yearsOfExperience(4.5)
                .build();

        mockMvc.perform(put("/api/v1/career-intelligence/skills/" + skillId)
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.proficiencyLevel", is("EXPERT")))
                .andExpect(jsonPath("$.data.yearsOfExperience", is(4.5)));

        // 4. Delete skill
        mockMvc.perform(delete("/api/v1/career-intelligence/skills/" + skillId)
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("Test 2: Job-specific skill gap analysis comparing candidate vs job requirements")
    void testJobSpecificSkillGapAnalysis() throws Exception {
        // Pre-populate candidate with Kubernetes
        CandidateSkillCreateRequest k8sReq = CandidateSkillCreateRequest.builder()
                .skillName("Kubernetes")
                .proficiencyLevel(SkillProficiencyLevel.ADVANCED)
                .yearsOfExperience(3.0)
                .build();
        mockMvc.perform(post("/api/v1/career-intelligence/skills")
                .header("Authorization", "Bearer " + candidateToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(k8sReq)));

        // Analyze against job 501 (required: Kubernetes, Apache Kafka; preferred: AWS, Terraform)
        mockMvc.perform(get("/api/v1/career-intelligence/jobs/501/skill-gap")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.jobId", is(501)))
                .andExpect(jsonPath("$.data.jobTitle", is("Principal Cloud Architect")))
                .andExpect(jsonPath("$.data.matchedRequiredSkills", hasSize(1)))
                .andExpect(jsonPath("$.data.matchedRequiredSkills[0].skillName", is("Kubernetes")))
                .andExpect(jsonPath("$.data.missingRequiredSkills", hasItem("Apache Kafka")))
                .andExpect(jsonPath("$.data.missingPreferredSkills", hasItem("AWS")))
                .andExpect(jsonPath("$.data.missingPreferredSkills", hasItem("Terraform")))
                .andExpect(jsonPath("$.data.algorithmVersion", is("v2.1-deterministic")));
    }

    @Test
    @DisplayName("Test 3: Career readiness indicator calculation with transparent formula and boundary handling")
    void testCareerReadinessIndicators() throws Exception {
        mockMvc.perform(get("/api/v1/career-intelligence/readiness")
                        .param("jobId", "501")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.overallReadinessScore", greaterThan(0.0)))
                .andExpect(jsonPath("$.data.transparentFormula", containsString("Readiness = ")))
                .andExpect(jsonPath("$.data.actionableAdvice", notNullValue()))
                .andExpect(jsonPath("$.data.algorithmVersion", is("v2.1-deterministic")));

        // Fetch user snapshot summary (/me)
        mockMvc.perform(get("/api/v1/career-intelligence/me")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.candidateId", is(1001)));
    }

    @Test
    @DisplayName("Test 4: Personalized learning and development recommendations")
    void testPersonalizedLearningRecommendations() throws Exception {
        mockMvc.perform(get("/api/v1/career-intelligence/recommendations/learning")
                        .param("targetRole", "Senior Platform Engineer")
                        .param("limit", "5")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].skillName", notNullValue()))
                .andExpect(jsonPath("$.data[0].marketDemandScore", greaterThan(50)))
                .andExpect(jsonPath("$.data[0].practicalProjectIdeas", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Test 5: Skill market demand trends (top demanded & emerging skills)")
    void testMarketSkillDemandTrends() throws Exception {
        // Publicly accessible top demanded skills
        mockMvc.perform(get("/api/v1/career-intelligence/trends/skills")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].demandScore", greaterThanOrEqualTo(80)));

        // Emerging skills
        mockMvc.perform(get("/api/v1/career-intelligence/trends/skills/emerging")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("Test 6: Recommendation effectiveness and conversion analytics")
    void testRecommendationEffectivenessAnalytics() throws Exception {
        mockMvc.perform(get("/api/v1/career-intelligence/analytics/recommendations/performance")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.primaryAlgorithmVersion", is("v2.0-engine-7dim")))
                .andExpect(jsonPath("$.data.last7Days.deliveryRate", greaterThanOrEqualTo(0.0)))
                .andExpect(jsonPath("$.data.last30Days.viewRate", greaterThanOrEqualTo(0.0)))
                .andExpect(jsonPath("$.data.conversionByAlgorithmVersion", notNullValue()))
                .andExpect(jsonPath("$.data.operationalInsights", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Test 7: Learning objectives lifecycle and progress summary")
    void testLearningProgressSummary() throws Exception {
        // Verify progress endpoint called by career-growth frontend
        mockMvc.perform(get("/api/v1/recommendations/skills/progress")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.completionRate", greaterThanOrEqualTo(0.0)));
    }

    @Test
    @DisplayName("Test 8: Recruiter & company analytics tenant security")
    void testCompanySkillAnalyticsAndTenantSecurity() throws Exception {
        // 1. Authorized Recruiter for Company 99
        mockMvc.perform(get("/api/v1/career-intelligence/company/99/analytics")
                        .header("Authorization", "Bearer " + companyRecruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.companyId", is(99)))
                .andExpect(jsonPath("$.data.activeJobCount", greaterThanOrEqualTo(1)));

        // 2. Unauthorized Recruiter for Company 88 attempting to access Company 99 -> 403 Forbidden
        mockMvc.perform(get("/api/v1/career-intelligence/company/99/analytics")
                        .header("Authorization", "Bearer " + unauthorizedRecruiterToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Test 9: Backward compatibility aliases for legacy recommendations API paths")
    void testBackwardCompatibilityAliases() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/skills")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        mockMvc.perform(get("/api/v1/recommendations/career-intelligence/jobs/501/match")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));
    }
}
