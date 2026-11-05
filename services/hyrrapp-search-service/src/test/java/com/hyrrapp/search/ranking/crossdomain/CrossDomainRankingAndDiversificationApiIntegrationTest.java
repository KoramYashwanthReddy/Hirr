package com.hyrrapp.search.ranking.crossdomain;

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
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end MockMvc integration tests for Module 29 — Cross-Domain Relevance,
 * Diversification, and Deduplication via {@code POST /api/v1/search}.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 29 — Cross-Domain Relevance, Diversification, and Deduplication API Integration Tests")
class CrossDomainRankingAndDiversificationApiIntegrationTest {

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

        // Jobs
        jobRepository.save(JobSearchProjection.builder()
                .id(901L)
                .title("FinTech Backend Engineer")
                .companyName("Acme Capital")
                .location("London")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(5))
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(902L)
                .title("FinTech Cloud Architect")
                .companyName("Acme Capital")
                .location("London")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(2))
                .build());

        // Companies
        companyRepository.save(CompanySearchProjection.builder()
                .id(903L)
                .name("FinTech Innovations")
                .industry("Financial Technology")
                .location("London")
                .status("ACTIVE")
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search with multi-domain query blends hits and returns crossDomainDiagnostics")
    void multiDomainSearchBlendsAndReturnsCrossDomainDiagnostics() throws Exception {
        String requestBody = """
                {
                  "query": "FinTech",
                  "entityTypes": ["job", "company"],
                  "sort": "relevance",
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.blendedResults", hasSize(3)))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics", notNullValue()))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.policyId", equalTo("CROSS_DOMAIN_RANK_PRIORITY_INTERLEAVING_V1")))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.scoreComparabilityState", equalTo("HETEROGENEOUS_UNNORMALIZED_RAW_SCORES")))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.deduplicatedHitCount", equalTo(3)))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.duplicatesRemovedCount", equalTo(0)));
    }

    @Test
    @DisplayName("POST /api/v1/search for single-domain query records SINGLE_DOMAIN_SEARCH in diagnostics")
    void singleDomainSearchSkipsCrossDomainDiversification() throws Exception {
        String requestBody = """
                {
                  "query": "FinTech",
                  "entityTypes": ["job"],
                  "sort": "relevance",
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.diversificationApplied", equalTo(false)))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.diversificationSkippedReason", equalTo("SINGLE_DOMAIN_SEARCH")));
    }

    @Test
    @DisplayName("POST /api/v1/search with explicit sort 'date_desc' skips diversification and preserves newest-first ordering")
    void explicitSortPreservesOrderAndSkipsDiversification() throws Exception {
        String requestBody = """
                {
                  "query": "FinTech",
                  "entityTypes": ["job", "company"],
                  "sort": "date_desc",
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.sort", equalTo("date_desc")))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.diversificationApplied", equalTo(false)))
                .andExpect(jsonPath("$.data.crossDomainDiagnostics.diversificationSkippedReason", equalTo("EXPLICIT_NON_RELEVANCE_SORT")));
    }
}

