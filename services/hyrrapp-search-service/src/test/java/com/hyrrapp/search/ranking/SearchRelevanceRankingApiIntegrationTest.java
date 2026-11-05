package com.hyrrapp.search.ranking;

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
 * End-to-end MockMvc integration tests for Module 25 — Relevance Scoring and Ranking Framework
 * via {@code POST /api/v1/search}.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 25 — Relevance Scoring and Ranking Framework API Integration Tests")
class SearchRelevanceRankingApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private CompanySearchProjectionRepository companyRepository;

    @Autowired(required = false)
    private com.hyrrapp.search.cache.SearchCacheService cacheService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        if (cacheService != null) {
            cacheService.clearAll();
        }

        jobRepository.deleteAll();
        companyRepository.deleteAll();

        // Job 3001 & Job 3002 have identical relevance signals for "Kubernetes" (title match + skills match + easyApply)
        // so they receive identical baseline scores and must tie-break deterministically by id ASC (3001 before 3002).
        // Job 3003 only matches "Kubernetes" in description (lower relevance score) but has the highest salaryMax (280000).
        jobRepository.save(JobSearchProjection.builder()
                .id(3002L)
                .title("Kubernetes Platform Architect")
                .description("Core platform team")
                .companyId(4001L)
                .companyName("CloudNative Corp")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .status("ACTIVE")
                .salaryMin(170000)
                .salaryMax(200000)
                .currency("USD")
                .skills("Kubernetes,Go")
                .postedAt(LocalDateTime.now().minusDays(2))
                .easyApply(true)
                .applicantCount(5)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(3001L)
                .title("Kubernetes Reliability Architect")
                .description("Core infrastructure team")
                .companyId(4001L)
                .companyName("CloudNative Corp")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .status("ACTIVE")
                .salaryMin(180000)
                .salaryMax(210000)
                .currency("USD")
                .skills("Kubernetes,Java")
                .postedAt(LocalDateTime.now().minusDays(2))
                .easyApply(true)
                .applicantCount(5)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(3003L)
                .title("Principal Distributed Systems Engineer")
                .description("Work with Kubernetes clusters at scale")
                .companyId(4001L)
                .companyName("CloudNative Corp")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .status("ACTIVE")
                .salaryMin(240000)
                .salaryMax(280000)
                .currency("USD")
                .skills("Distributed Systems,Rust")
                .postedAt(LocalDateTime.now().minusDays(5))
                .easyApply(false)
                .applicantCount(2)
                .build());

        companyRepository.save(CompanySearchProjection.builder()
                .id(4001L)
                .name("Kubernetes CloudNative Corp")
                .industry("Cloud Infrastructure")
                .description("Enterprise Kubernetes solutions")
                .location("Remote")
                .sizeRange("501-1000")
                .activeJobsCount(12)
                .verified(true)
                .status("ACTIVE")
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search with default relevance sort orders higher-relevance jobs first and tie-breaks equal scores by entityId ASC")
    void defaultRelevanceSortOrdersHigherScoreFirstAndTieBreaksDeterministically() throws Exception {
        String requestBody = """
                {
                  "query": "Kubernetes",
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
                .andExpect(jsonPath("$.data.sort", equalTo("relevance")))
                .andExpect(jsonPath("$.data.categories.jobs.items", hasSize(3)))
                // 3001 and 3002 have equal higher relevance score -> tie-break by id ASC (3001 then 3002), followed by 3003
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id", equalTo(3001)))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id", equalTo(3002)))
                .andExpect(jsonPath("$.data.categories.jobs.items[2].id", equalTo(3003)))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].score", greaterThan(0.0)));
    }

    @Test
    @DisplayName("POST /api/v1/search with explicit sort 'salary_desc' preserves explicit salary ordering without re-ranking by relevance score")
    void explicitSalaryDescSortIsPreservedWithoutRelevanceOverride() throws Exception {
        String requestBody = """
                {
                  "query": "Kubernetes",
                  "entityTypes": ["job"],
                  "sort": "salary_desc",
                  "page": 0,
                  "size": 10
                }
                """;

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", equalTo(true)))
                .andExpect(jsonPath("$.data.sort", equalTo("salary_desc")))
                .andExpect(jsonPath("$.data.categories.jobs.items", hasSize(3)))
                // Job 3003 has highest salaryMax (280000) despite lowest relevance score -> must be first!
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id", equalTo(3003)))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id", equalTo(3001)))
                .andExpect(jsonPath("$.data.categories.jobs.items[2].id", equalTo(3002)));
    }
}

