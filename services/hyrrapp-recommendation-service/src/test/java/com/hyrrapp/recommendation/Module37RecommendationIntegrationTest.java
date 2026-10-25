package com.hyrrapp.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.recommendation.dto.*;
import com.hyrrapp.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import com.hyrrapp.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.recommendation.repository.UserSavedJobRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = RecommendationServiceApplication.class)
@ActiveProfiles("test")
public class Module37RecommendationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private CandidateJobMatchingService matchingService;

    @Autowired
    private CandidateJobMatchRepository matchRepository;

    @Autowired
    private UserSavedJobRepository savedJobRepository;

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";

    private String user1Token;
    private String recruiterToken;
    private String otherRecruiterToken;

    private String generateToken(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return "Bearer " + builder.signWith(key).compact();
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        user1Token = generateToken(1L, "user1@hyrrapp.com", "USER", null);
        recruiterToken = generateToken(50L, "recruiter50@hyrrapp.com", "RECRUITER", 10L);
        otherRecruiterToken = generateToken(51L, "otherrecruiter@hyrrapp.com", "RECRUITER", 999L);

        // Register test job postings
        JobPostingCandidateView job1 = JobPostingCandidateView.builder()
                .id(101L)
                .title("Senior Java Developer")
                .companyId(10L)
                .company("Acme Enterprise")
                .location("Bangalore, India")
                .department("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .status("ACTIVE")
                .parsedRequiredSkills(List.of("Java", "Spring Boot", "SQL"))
                .parsedPreferredSkills(List.of("Kafka", "Docker"))
                .build();

        JobPostingCandidateView job2 = JobPostingCandidateView.builder()
                .id(102L)
                .title("Frontend React Developer")
                .companyId(20L)
                .company("Beta Tech")
                .location("Hyderabad, India")
                .department("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("MID")
                .status("ACTIVE")
                .parsedRequiredSkills(List.of("React", "TypeScript", "HTML5", "CSS3"))
                .parsedPreferredSkills(List.of("Next.js", "Redux"))
                .build();

        matchingService.registerJobPosting(job1);
        matchingService.registerJobPosting(job2);

        // Register test candidate profiles
        CandidateQualificationView cand1 = CandidateQualificationView.builder()
                .candidateId(1L)
                .fullName("John Doe")
                .headline("Senior Java Specialist")
                .location("Bangalore, India")
                .yearsOfExperience(6.0)
                .allSkills(List.of("Java", "Spring Boot", "SQL", "Kafka", "Docker"))
                .verifiedSkills(List.of("Java", "Spring Boot"))
                .proficientSkills(List.of("Java", "Spring Boot", "SQL"))
                .degrees(List.of("B.Tech in CS"))
                .publicVisibility(true)
                .build();

        CandidateQualificationView candPrivate = CandidateQualificationView.builder()
                .candidateId(99L)
                .fullName("Private Candidate")
                .publicVisibility(false) // Restricted visibility
                .build();

        matchingService.registerCandidateProfile(cand1);
        matchingService.registerCandidateProfile(candPrivate);
    }

    @Test
    @DisplayName("API Test: Candidate evaluates job compatibility successfully")
    void testEvaluateJobCompatibility() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/101")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(101))
                .andExpect(jsonPath("$.data.compatibilityLevel").value("EXCELLENT_MATCH"))
                .andExpect(jsonPath("$.data.compatibilityScore").isNumber());

        // Verify entity persisted in repository
        Optional<CandidateJobMatch> persisted = matchRepository.findByCandidateIdAndJobId(1L, 101L);
        assertTrue(persisted.isPresent());
        assertEquals("EXCELLENT_MATCH", persisted.get().getCompatibilityLevel());
    }

    @Test
    @DisplayName("API Test: Candidate gets compatible jobs feed")
    void testGetCompatibleJobsFeed() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs")
                        .header("Authorization", user1Token)
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].jobId").value(101)); // Highest score ranked first
    }

    @Test
    @DisplayName("API Test: Recruiter gets candidate pool for their company job")
    void testRecruiterCandidateMatchingSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/101/candidates")
                        .header("Authorization", recruiterToken)
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].candidateId").value(1));
    }

    @Test
    @DisplayName("Security & Tenant Isolation: Recruiter cannot access another company's job candidate pool")
    void testRecruiterCrossCompanyRejection() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/101/candidates")
                        .header("Authorization", otherRecruiterToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Privacy: Private candidate profile is excluded from recruiter discovery")
    void testPrivateCandidateExcluded() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/101/candidates/99")
                        .header("Authorization", recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("API Test: Save and unsave job bookmarks")
    void testSaveAndUnsaveJob() throws Exception {
        // Save
        mockMvc.perform(post("/api/v1/recommendations/jobs/101/save")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved").value(true));

        assertTrue(savedJobRepository.existsByUserIdAndJobId(1L, 101L));

        // Get saved jobs
        mockMvc.perform(get("/api/v1/recommendations/jobs/saved")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(101));

        // Unsave
        mockMvc.perform(delete("/api/v1/recommendations/jobs/101/save")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saved").value(false));

        assertFalse(savedJobRepository.existsByUserIdAndJobId(1L, 101L));
    }

    @Test
    @DisplayName("API Test: Feedback dismissal suppresses job from personalized recommendation feed")
    void testDismissalSuppressionFromFeed() throws Exception {
        RecommendationDismissalRequest dismissReq = RecommendationDismissalRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .reason("Not interested in this tech stack")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/feedback/dismiss")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dismissReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Now query personalized feed; job 101 must be suppressed!
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.jobId == 101)]").doesNotExist());
    }

    @Test
    @DisplayName("API Test: Tracking batch impressions and activities")
    void testTrackingImpressionsAndActivities() throws Exception {
        BatchImpressionRequest batchImp = BatchImpressionRequest.builder()
                .impressions(List.of(
                        ImpressionRecordRequest.builder()
                                .category(RecommendationCategory.JOBS)
                                .targetId(101L)
                                .position(0)
                                .dwellTimeMs(1500L)
                                .idempotencyKey("imp-key-101")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/recommendations/tracking/impressions/batch")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batchImp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].targetId").value(101));

        ActivityRecordRequest actReq = ActivityRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .activityType(RecommendationActivityType.CLICK)
                .position(0)
                .idempotencyKey("act-key-101")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/tracking/activities")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(actReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activityType").value("CLICK"));
    }

    @Test
    @DisplayName("API Test: Preferences configuration and category opt-out")
    void testUserPreferencesLifecycle() throws Exception {
        UserRecommendationPreferenceDto updateDto = UserRecommendationPreferenceDto.builder()
                .discoveryPace("STRICT")
                .includeRemoteOutsideCountry(true)
                .notifyOnHighConfidenceMatch(true)
                .minMatchScoreThreshold(80)
                .preferredJobTypes(List.of("FULL_TIME"))
                .excludedCategories(List.of("JOBS")) // Opted out of JOBS
                .build();

        mockMvc.perform(put("/api/v1/recommendations/preferences")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discoveryPace").value("STRICT"));

        // When JOBS category is excluded, job compatibility should return DISABLED
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/101")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.compatibilityLevel").value("DISABLED"));

        // Reset preferences back
        mockMvc.perform(delete("/api/v1/recommendations/preferences")
                        .header("Authorization", user1Token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Inter-Service Security: Internal endpoints reject missing or invalid key")
    void testInternalSecurityRejection() throws Exception {
        mockMvc.perform(post("/internal/v1/recommendations/jobs/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Inter-Service Security: Internal endpoints accept valid X-Internal-Service-Key")
    void testInternalSecurityAcceptance() throws Exception {
        JobPostingCandidateView newJob = JobPostingCandidateView.builder()
                .id(205L)
                .title("DevOps Engineer")
                .companyId(30L)
                .status("ACTIVE")
                .build();

        mockMvc.perform(post("/internal/v1/recommendations/jobs/register")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "hyrrapp-jobs-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newJob)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("REGISTERED"));
    }
}
