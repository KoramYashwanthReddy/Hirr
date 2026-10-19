package com.hyrrapp.modules.recommendation.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationFeedbackRequest;
import com.hyrrapp.modules.recommendation.dto.request.RecommendationPreferencesDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.UserRecommendationPreferenceRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 36: Recommendation Engine End-to-End Lifecycle Integration Tests")
class RecommendationLifecycleE2EIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private RecommendationFeedbackRepository feedbackRepository;

    @Autowired
    private RecommendationActivityRepository activityRepository;

    @Autowired
    private UserRecommendationPreferenceRepository preferenceRepository;

    @Autowired
    private UserSavedJobRepository savedJobRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User testUser;
    private Company testCompany;
    private JobPosting activeJob;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        savedJobRepository.deleteAll();
        feedbackRepository.deleteAll();
        activityRepository.deleteAll();
        preferenceRepository.deleteAll();
        jobPostingRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        testCompany = companyRepository.save(Company.builder()
                .name("Stripe Financial")
                .domain("stripe.com")
                .industry("Fintech")
                .build());

        testUser = userRepository.save(User.builder()
                .firstName("Alex").lastName("Candidate")
                .email("alex.candidate@example.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        activeJob = jobPostingRepository.save(JobPosting.builder()
                .company(testCompany.getName())
                .companyId(testCompany.getId())
                .companyDomain(testCompany.getDomain())
                .title("Staff Backend Systems Engineer")
                .description("Build high-throughput distributed transaction engines using Java 21, Spring Boot, and PostgreSQL.")
                .employmentType("FULL_TIME")
                .location("Remote")
                .salaryRange("$150,000 - $220,000")
                .status("ACTIVE")
                .skills("Java, Spring Boot, PostgreSQL, Redis")
                .build());
    }

    private String token() {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(testUser));
    }

    @Test
    @DisplayName("Lifecycle Step 1: User personalizes recommendation preferences")
    void testStep1_UpdateUserPreferences() throws Exception {
        RecommendationPreferencesDto req = RecommendationPreferencesDto.builder()
                .discoveryPace("STRICT")
                .minMatchScoreThreshold(85)
                .includeRemoteOutsideCountry(true)
                .notifyOnHighConfidenceMatch(true)
                .preferredJobTypes(List.of("FULL_TIME"))
                .preferredLocations(List.of("Remote", "San Francisco"))
                .build();

        mockMvc.perform(put("/api/v1/recommendations/preferences")
                        .header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.discoveryPace").value("STRICT"))
                .andExpect(jsonPath("$.data.minMatchScoreThreshold").value(85));

        Optional<UserRecommendationPreference> saved = preferenceRepository.findByUserId(testUser.getId());
        assertThat(saved).isPresent();
        assertThat(saved.get().getDiscoveryPace()).isEqualTo("STRICT");
    }

    @Test
    @DisplayName("Lifecycle Step 2: Track user interaction and impression telemetry")
    void testStep2_RecordInteractionTelemetry() throws Exception {
        ActivityRecordRequest req = ActivityRecordRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(activeJob.getId())
                .activityType(RecommendationActivityType.RECOMMENDATION_CLICKED)
                .trackingId("trk-e2e-click-001")
                .sourcePlacement("PERSONALIZED_FEED")
                .metadata("{\"dwellMs\": 4200}")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/tracking/activities")
                        .header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        long count = activityRepository.countByUserIdAndActivityType(
                testUser.getId(), RecommendationActivityType.RECOMMENDATION_CLICKED);
        assertThat(count).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Lifecycle Step 3: Bookmark and un-bookmark recommended job")
    void testStep3_SaveAndUnsaveJob() throws Exception {
        // Save job
        mockMvc.perform(post("/api/v1/recommendations/jobs/" + activeJob.getId() + "/save")
                        .header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved").value(true));

        assertThat(savedJobRepository.existsByUserIdAndJobId(testUser.getId(), activeJob.getId())).isTrue();

        // Unsave job
        mockMvc.perform(delete("/api/v1/recommendations/jobs/" + activeJob.getId() + "/save")
                        .header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved").value(false));

        assertThat(savedJobRepository.existsByUserIdAndJobId(testUser.getId(), activeJob.getId())).isFalse();
    }

    @Test
    @DisplayName("Lifecycle Step 4: Submit recommendation dismissal and verify feedback suppression")
    void testStep4_DismissRecommendation() throws Exception {
        RecommendationFeedbackRequest req = RecommendationFeedbackRequest.builder()
                .category(RecommendationCategory.JOBS)
                .targetId(activeJob.getId())
                .feedbackType(FeedbackType.DISMISS)
                .reason("Not currently looking for staff level roles")
                .build();

        mockMvc.perform(post("/api/v1/recommendations/feedback")
                        .header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.feedbackType").value("DISMISS"));

        Optional<RecommendationFeedback> feedback = feedbackRepository.findByUserIdAndCategoryAndTargetId(
                testUser.getId(), RecommendationCategory.JOBS, activeJob.getId());
        assertThat(feedback).isPresent();
        assertThat(feedback.get().getFeedbackType()).isEqualTo(FeedbackType.DISMISS);
        assertThat(feedback.get().isActive()).isTrue();
    }

    @Test
    @DisplayName("Lifecycle Step 5: Query personalized job recommendation feed with search filters")
    void testStep5_QueryPersonalizedJobFeed() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .header("Authorization", "Bearer " + token())
                        .param("query", "Backend")
                        .param("workArrangement", "REMOTE")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10));
    }
}
