package com.hyrrapp.search.ranking.company;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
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
 * End-to-end MockMvc integration tests for Module 28 — Company and Recruitment Content Ranking
 * via {@code POST /api/v1/search}.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 28 — Company and Recruitment Content Ranking API Integration Tests")
class CompanyAndDocumentRankingApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyRepository.deleteAll();

        // Company 8001 & 8002: identical strong query match for "Acme Cloud" -> tie-break by id ASC
        companyRepository.save(CompanySearchProjection.builder()
                .id(8002L)
                .name("Acme Cloud Technologies")
                .industry("Cloud Computing")
                .location("San Francisco")
                .description("Enterprise cloud platform")
                .sizeRange("100-500")
                .activeJobsCount(10)
                .verified(true)
                .status("ACTIVE")
                .updatedAt(LocalDateTime.now().minusDays(3))
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(8001L)
                .name("Acme Cloud Technologies")
                .industry("Cloud Computing")
                .location("San Francisco")
                .description("Enterprise cloud platform")
                .sizeRange("1-10")
                .activeJobsCount(0)
                .verified(false)
                .status("ACTIVE")
                .updatedAt(LocalDateTime.now().minusDays(5))
                .build());

        // Company 8003: weak match (only matches "Acme" in description)
        companyRepository.save(CompanySearchProjection.builder()
                .id(8003L)
                .name("Zeta Analytics")
                .industry("Big Data")
                .location("Austin")
                .description("Leading Acme integration partner")
                .sizeRange("1000+")
                .activeJobsCount(50)
                .verified(true)
                .status("ACTIVE")
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build());

        // Company 8004: INACTIVE lifecycle status (must NOT appear in results)
        companyRepository.save(CompanySearchProjection.builder()
                .id(8004L)
                .name("Acme Cloud Solutions")
                .industry("Cloud Computing")
                .location("San Francisco")
                .description("Legacy cloud company")
                .sizeRange("50-100")
                .activeJobsCount(5)
                .verified(false)
                .status("INACTIVE")
                .updatedAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search for company domain ranks strong name+industry matches first, tie-breaks by id ASC, and excludes INACTIVE companies")
    void ordersStrongCompanyMatchesFirstTieBreaksDeterministicallyAndExcludesInactiveCompanies() throws Exception {
        String requestBody = """
                {
                  "query": "Acme Cloud",
                  "entityTypes": ["company"],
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
                .andExpect(jsonPath("$.data.categories.companies.items", hasSize(3)))
                .andExpect(jsonPath("$.data.categories.companies.items[0].id", equalTo(8001)))
                .andExpect(jsonPath("$.data.categories.companies.items[1].id", equalTo(8002)))
                .andExpect(jsonPath("$.data.categories.companies.items[2].id", equalTo(8003)))
                .andExpect(jsonPath("$.data.categories.companies.items[0].score", greaterThan(2.0)));
    }

    @Test
    @DisplayName("POST /api/v1/search for company domain with explicit sort 'active_jobs_desc' preserves highest jobs first without relevance override")
    void preservesExplicitActiveJobsDescSortOrderWithoutRelevanceOverride() throws Exception {
        String requestBody = """
                {
                  "query": "Acme",
                  "entityTypes": ["company"],
                  "sort": "active_jobs_desc",
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.sort", equalTo("active_jobs_desc")))
                .andExpect(jsonPath("$.data.categories.companies.items", hasSize(3)))
                // Company 8003 has 50 active jobs, followed by 8002 (10), followed by 8001 (0)
                .andExpect(jsonPath("$.data.categories.companies.items[0].id", equalTo(8003)))
                .andExpect(jsonPath("$.data.categories.companies.items[1].id", equalTo(8002)))
                .andExpect(jsonPath("$.data.categories.companies.items[2].id", equalTo(8001)));
    }
}

