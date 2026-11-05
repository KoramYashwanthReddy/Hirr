package com.hyrrapp.search.planning;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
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

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc integration tests for Module 24:
 * Search Query Planning, Strategy Diagnostics, and Domain-Scoped Filter/Facet Optimization via POST /api/v1/search.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 24 — Search Query Planning and Execution Optimization API Integration Tests")
class SearchQueryPlanningApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobRepository.deleteAll();
        companyRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(1001L)
                .title("Senior Kubernetes Platform Engineer")
                .description("Design resilient Kubernetes clusters")
                .companyId(2001L)
                .companyName("KubeScale Systems")
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .status("ACTIVE")
                .salaryMin(180000)
                .salaryMax(220000)
                .currency("USD")
                .skills("Kubernetes,Java,Cloud")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(6)
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(2001L)
                .name("KubeScale Systems")
                .industry("Cloud Infrastructure")
                .description("Kubernetes and cloud native platform company")
                .location("Bengaluru, India")
                .sizeRange("201-500")
                .activeJobsCount(5)
                .verified(true)
                .status("ACTIVE")
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search with single domain and no expansion selects SINGLE_DOMAIN_FOCUSED and exposes planDiagnostics")
    void testSingleDomainFocusedPlanDiagnostics() throws Exception {
        String requestBody = """
                {
                  "query": "Kubernetes",
                  "entityTypes": ["job"],
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.executionStatus", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.planDiagnostics.strategy", equalTo("SINGLE_DOMAIN_FOCUSED")))
                .andExpect(jsonPath("$.data.planDiagnostics.plannedDomainOrder", hasSize(1)))
                .andExpect(jsonPath("$.data.planDiagnostics.plannedDomainOrder[0]", equalTo("job")))
                .andExpect(jsonPath("$.data.planDiagnostics.executableDomains", equalTo(1)))
                .andExpect(jsonPath("$.data.planDiagnostics.plannedFacetAggregations", equalTo(0)))
                .andExpect(jsonPath("$.data.planDiagnostics.complexityScore", greaterThan(0)));
    }

    @Test
    @DisplayName("POST /api/v1/search across [company, job] with synonym query 'k8s' and domain-scoped facet 'workMode' plans canonical order [job, company] and 1 facet aggregation")
    void testMultiDomainBoundedExpansionAndDomainScopedFacetPlanning() throws Exception {
        String requestBody = """
                {
                  "query": "k8s",
                  "entityTypes": ["company", "job"],
                  "facets": ["workMode"],
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.executionStatus", equalTo("SUCCESS")))
                .andExpect(jsonPath("$.data.planDiagnostics.strategy", equalTo("MULTI_DOMAIN_BOUNDED_EXPANSION")))
                .andExpect(jsonPath("$.data.planDiagnostics.plannedDomainOrder[0]", equalTo("job")))
                .andExpect(jsonPath("$.data.planDiagnostics.plannedDomainOrder[1]", equalTo("company")))
                // workMode facet is supported only on JOB, so plannedFacetAggregations == 1 (skipped on COMPANY)
                .andExpect(jsonPath("$.data.planDiagnostics.plannedFacetAggregations", equalTo(1)))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[0].key", equalTo("REMOTE")))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[0].count", equalTo(1)));
    }
}

