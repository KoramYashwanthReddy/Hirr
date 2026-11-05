package com.hyrrapp.search.ranking.benchmark;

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
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests for Module 31 — Search Relevance Benchmarking and Ranking Regression Testing
 * via privileged administrative endpoints (/api/v1/search/admin/ranking/benchmark/**).
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 31 — Search Relevance Benchmark Admin API Integration Tests")
class SearchRelevanceBenchmarkAdminApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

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
    }

    @Test
    @DisplayName("POST /run should be forbidden for unauthorized recruiter or unauthenticated caller")
    void shouldDenyUnauthorizedAccessToRunBenchmark() throws Exception {
        // Unauthenticated
        mockMvc.perform(post("/api/v1/search/admin/ranking/benchmark/run"))
                .andExpect(status().isForbidden());

        // Recruiter (lacks ADMIN or SUPERADMIN)
        mockMvc.perform(post("/api/v1/search/admin/ranking/benchmark/run")
                        .with(SecurityMockMvcRequestPostProcessors.user(recruiterPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /latest should be forbidden for unauthorized recruiter or unauthenticated caller")
    void shouldDenyUnauthorizedAccessToGetLatestBenchmark() throws Exception {
        // Unauthenticated
        mockMvc.perform(get("/api/v1/search/admin/ranking/benchmark/latest"))
                .andExpect(status().isForbidden());

        // Recruiter (lacks ADMIN or SUPERADMIN)
        mockMvc.perform(get("/api/v1/search/admin/ranking/benchmark/latest")
                        .with(SecurityMockMvcRequestPostProcessors.user(recruiterPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /run succeeds for ADMIN role and returns passing benchmark suite report")
    void shouldAllowAdminToRunBenchmark() throws Exception {
        mockMvc.perform(post("/api/v1/search/admin/ranking/benchmark/run")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.datasetVersion", equalTo("HUSP_EVAL_DATASET_V1")))
                .andExpect(jsonPath("$.data.totalQueriesEvaluated", equalTo(7)))
                .andExpect(jsonPath("$.data.allExpectationsMet", equalTo(true)))
                .andExpect(jsonPath("$.data.meanNdcgAt3", greaterThanOrEqualTo(0.80)))
                .andExpect(jsonPath("$.data.meanReciprocalRank", greaterThanOrEqualTo(0.80)))
                .andExpect(jsonPath("$.data.meanDuplicateRate", equalTo(0.0)))
                .andExpect(jsonPath("$.data.domainSummaries.CANDIDATE", notNullValue()))
                .andExpect(jsonPath("$.data.domainSummaries.JOB", notNullValue()))
                .andExpect(jsonPath("$.data.domainSummaries.CROSS_DOMAIN", notNullValue()));
    }

    @Test
    @DisplayName("GET /latest succeeds for SUPERADMIN role and returns latest cached report")
    void shouldAllowSuperAdminToGetLatestBenchmark() throws Exception {
        mockMvc.perform(get("/api/v1/search/admin/ranking/benchmark/latest")
                        .with(SecurityMockMvcRequestPostProcessors.user(superAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.datasetVersion", equalTo("HUSP_EVAL_DATASET_V1")))
                .andExpect(jsonPath("$.data.allExpectationsMet", equalTo(true)));
    }
}
