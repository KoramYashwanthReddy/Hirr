package com.hyrrapp.search.ranking.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for Module 30 — Search Ranking Configuration and Feature Management
 * via privileged administrative endpoints (/api/v1/search/admin/ranking/**).
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 30 — Search Ranking Admin API Integration Tests")
class SearchRankingAdminApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SearchRankingConfigurationService configurationService;

    private SearchPrincipal adminPrincipal;
    private SearchPrincipal superAdminPrincipal;
    private SearchPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        adminPrincipal = SearchPrincipal.of(101L, "admin@hyrrapp.com", "ADMIN", null);
        superAdminPrincipal = SearchPrincipal.of(102L, "superadmin@hyrrapp.com", "SUPERADMIN", null);
        recruiterPrincipal = SearchPrincipal.of(201L, "recruiter@hyrrapp.com", "RECRUITER", 10L);

        // Ensure clean default state before each test
        configurationService.resetToDefaults("test-setup@hyrrapp.com");
    }

    @Test
    @DisplayName("GET /config should be forbidden for unauthorized recruiter or unauthenticated caller")
    void shouldDenyUnauthorizedAccessToConfig() throws Exception {
        // Unauthenticated
        mockMvc.perform(get("/api/v1/search/admin/ranking/config"))
                .andExpect(status().isForbidden());

        // Recruiter
        mockMvc.perform(get("/api/v1/search/admin/ranking/config")
                        .with(SecurityMockMvcRequestPostProcessors.user(recruiterPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /config should return 200 OK with full effective snapshot for ROLE_ADMIN")
    void shouldReturnConfigSnapshotForAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/ranking/config")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.enabled", equalTo(true)))
                .andExpect(jsonPath("$.data.defaultPolicyId", equalTo("BASELINE_RETRIEVAL_SCORE_V1")))
                .andExpect(jsonPath("$.data.maxBoundedScore", equalTo(10000.0)))
                .andExpect(jsonPath("$.data.preserveExplicitSortOrder", equalTo(true)))
                .andExpect(jsonPath("$.data.featureFlags['candidate-ranking-enabled']", equalTo(true)))
                .andExpect(jsonPath("$.data.crossDomain.maxConsecutivePerDomain", equalTo(2)));
    }

    @Test
    @DisplayName("PUT /config should update configurable parameters atomically for ROLE_ADMIN and emit audit log")
    void shouldUpdateConfigForAdmin() throws Exception {
        RankingConfigurationUpdateCommand command = RankingConfigurationUpdateCommand.builder()
                .maxBoundedScore(8000.0d)
                .crossDomain(CrossDomainConfigDto.builder()
                        .maxConsecutivePerDomain(3)
                        .maxConsecutivePerOrganization(2)
                        .maxLookaheadWindow(10)
                        .build())
                .candidateWeights(CandidateWeightsConfigDto.builder()
                        .primarySkillMatchWeight(2.0d)
                        .build())
                .build();

        mockMvc.perform(put("/api/v1/search/admin/ranking/config")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.maxBoundedScore", equalTo(8000.0)))
                .andExpect(jsonPath("$.data.crossDomain.maxConsecutivePerDomain", equalTo(3)))
                .andExpect(jsonPath("$.data.candidateWeights.primarySkillMatchWeight", equalTo(2.0)))
                .andExpect(jsonPath("$.data.lastUpdatedBy", equalTo("admin@hyrrapp.com")));

        // Verify audit log endpoint
        mockMvc.perform(get("/api/v1/search/admin/ranking/audit-log")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].action", equalTo("UPDATE_CONFIG")))
                .andExpect(jsonPath("$.data[0].actor", equalTo("admin@hyrrapp.com")))
                .andExpect(jsonPath("$.data[0].status", equalTo("SUCCESS")));
    }

    @Test
    @DisplayName("PUT /config should return 400 Bad Request when attempting to set preserveExplicitSortOrder=false")
    void shouldRejectDisablingPreserveExplicitSortOrder() throws Exception {
        RankingConfigurationUpdateCommand command = RankingConfigurationUpdateCommand.builder()
                .preserveExplicitSortOrder(false)
                .build();

        mockMvc.perform(put("/api/v1/search/admin/ranking/config")
                        .with(SecurityMockMvcRequestPostProcessors.user(superAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", equalTo(false)))
                .andExpect(jsonPath("$.code", equalTo("INVALID_CONFIGURATION")));
    }

    @Test
    @DisplayName("GET and PUT /feature-flags should inspect and toggle feature flags atomically")
    void shouldInspectAndToggleFeatureFlags() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/ranking/feature-flags")
                        .with(SecurityMockMvcRequestPostProcessors.user(superAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data['job-ranking-enabled']", equalTo(true)));

        FeatureFlagToggleCommand toggleCommand = FeatureFlagToggleCommand.builder()
                .enabled(false)
                .build();

        mockMvc.perform(put("/api/v1/search/admin/ranking/feature-flags/job-ranking-enabled")
                        .with(SecurityMockMvcRequestPostProcessors.user(superAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toggleCommand)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.featureFlags['job-ranking-enabled']", equalTo(false)))
                .andExpect(jsonPath("$.data.lastUpdatedBy", equalTo("superadmin@hyrrapp.com")));
    }

    @Test
    @DisplayName("POST /reset should revert all configuration and feature flags to environment defaults")
    void shouldResetConfigurationToDefaults() throws Exception {
        // First mutate
        configurationService.toggleFeatureFlag("candidate-ranking-enabled", false, "admin@hyrrapp.com");

        mockMvc.perform(post("/api/v1/search/admin/ranking/reset")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.featureFlags['candidate-ranking-enabled']", equalTo(true)))
                .andExpect(jsonPath("$.data.lastUpdatedBy", equalTo("admin@hyrrapp.com")));
    }
}

