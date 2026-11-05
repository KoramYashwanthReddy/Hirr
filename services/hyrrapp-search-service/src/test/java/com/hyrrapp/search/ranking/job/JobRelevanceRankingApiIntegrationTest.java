package com.hyrrapp.search.ranking.job;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.model.JobSearchProjection;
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
 * End-to-end MockMvc integration tests for Module 27 — Job and Recruitment Relevance Ranking
 * via {@code POST /api/v1/search}.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 27 — Job and Recruitment Relevance Ranking API Integration Tests")
class JobRelevanceRankingApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobRepository.deleteAll();

        // Job 7001 & 7002 have identical strong query-to-job match for "Java Microservices"
        // (exact title phrase + skills "Java, Microservices" + department "Platform") -> tie-break by id ASC (7001 then 7002)
        jobRepository.save(JobSearchProjection.builder()
                .id(7002L)
                .title("Java Microservices Engineer")
                .description("Build scalable backend services")
                .companyId(9001L)
                .companyName("FinTech Core")
                .location("Bengaluru")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Platform")
                .status("ACTIVE")
                .salaryMin(160000)
                .salaryMax(200000)
                .currency("USD")
                .skills("Java, Microservices")
                .postedAt(LocalDateTime.now().minusDays(3))
                .easyApply(true)
                .applicantCount(10)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(7001L)
                .title("Java Microservices Engineer")
                .description("Build scalable backend services")
                .companyId(9001L)
                .companyName("FinTech Core")
                .location("Bengaluru")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Platform")
                .status("ACTIVE")
                .salaryMin(170000)
                .salaryMax(210000)
                .currency("USD")
                .skills("Java, Microservices")
                .postedAt(LocalDateTime.now().minusDays(2))
                .easyApply(false)
                .applicantCount(4)
                .build());

        // Job 7003 has partial match (only matches "Java" in description, highest salaryMax = 290000)
        jobRepository.save(JobSearchProjection.builder()
                .id(7003L)
                .title("Principal Systems Architect")
                .description("Integrate with legacy Java services")
                .companyId(9002L)
                .companyName("ScaleOps")
                .location("Hyderabad")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .department("Architecture")
                .status("ACTIVE")
                .salaryMin(250000)
                .salaryMax(290000)
                .currency("USD")
                .skills("Go, Rust")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(1)
                .build());

        // Job 7004 is CLOSED and must NEVER appear in search results despite exact title/skills match
        jobRepository.save(JobSearchProjection.builder()
                .id(7004L)
                .title("Java Microservices Engineer")
                .description("Java Microservices role")
                .companyId(9001L)
                .companyName("FinTech Core")
                .location("Bengaluru")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Platform")
                .status("CLOSED")
                .salaryMin(300000)
                .salaryMax(350000)
                .currency("USD")
                .skills("Java, Microservices, Spring")
                .postedAt(LocalDateTime.now())
                .easyApply(true)
                .applicantCount(50)
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search for job domain orders strong title+skill matches first, tie-breaks equal scores by id ASC, and excludes CLOSED jobs")
    void ordersStrongJobMatchesFirstTieBreaksDeterministicallyAndExcludesClosedJobs() throws Exception {
        String requestBody = """
                {
                  "query": "Java Microservices",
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
                .andExpect(jsonPath("$.data.categories.jobs.items", hasSize(3)))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id", equalTo(7001)))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id", equalTo(7002)))
                .andExpect(jsonPath("$.data.categories.jobs.items[2].id", equalTo(7003)))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].score", greaterThan(15.0)));
    }

    @Test
    @DisplayName("POST /api/v1/search for job domain with explicit sort 'date_desc' preserves newest-first ordering without relevance override")
    void preservesExplicitNewestFirstSortOrderWithoutRelevanceOverride() throws Exception {
        String requestBody = """
                {
                  "query": "Java",
                  "entityTypes": ["job"],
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
                .andExpect(jsonPath("$.data.categories.jobs.items", hasSize(3)))
                // Job 7003 was posted 1 day ago (newest), followed by 7001 (2 days ago) and 7002 (3 days ago)
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id", equalTo(7003)))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id", equalTo(7001)))
                .andExpect(jsonPath("$.data.categories.jobs.items[2].id", equalTo(7002)));
    }
}

