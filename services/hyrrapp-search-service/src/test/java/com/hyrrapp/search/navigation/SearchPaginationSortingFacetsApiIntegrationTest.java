package com.hyrrapp.search.navigation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.SearchFilterCriterion;
import com.hyrrapp.search.api.UnifiedSearchRequest;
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
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 22 — Pagination, Sorting, Structured Filtering, and Facets API Integration Tests")
class SearchPaginationSortingFacetsApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobRepository.deleteAll();

        jobRepository.save(JobSearchProjection.builder()
                .id(901L)
                .title("Platform Software Engineer")
                .companyName("Alpha Systems")
                .companyId(40L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Core Platform")
                .skills("Java, Kubernetes, OpenSearch")
                .salaryMin(2000000)
                .salaryMax(3000000)
                .currency("INR")
                .description("Build scalable search services.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(3))
                .easyApply(true)
                .applicantCount(12)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(902L)
                .title("Backend Software Engineer")
                .companyName("Beta Cloud")
                .companyId(41L)
                .location("Hyderabad, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("MID")
                .department("Data Engineering")
                .skills("Java, PostgreSQL, Kafka")
                .salaryMin(1500000)
                .salaryMax(2400000)
                .currency("INR")
                .description("Build backend data pipelines.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(5)
                .build());

        jobRepository.save(JobSearchProjection.builder()
                .id(903L)
                .title("Principal Software Engineer")
                .companyName("Gamma Corp")
                .companyId(42L)
                .location("Bengaluru, India")
                .workMode("REMOTE")
                .employmentType("CONTRACT")
                .experienceLevel("LEAD")
                .department("Architecture")
                .skills("Java, Kubernetes, Kafka")
                .salaryMin(3500000)
                .salaryMax(5000000)
                .currency("INR")
                .description("Lead distributed systems architecture.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(2))
                .easyApply(false)
                .applicantCount(3)
                .build());

        // Inactive/closed job that must NEVER appear in results or facet counts
        jobRepository.save(JobSearchProjection.builder()
                .id(904L)
                .title("Closed Software Engineer")
                .companyName("Hidden Corp")
                .companyId(43L)
                .location("Pune, India")
                .workMode("ON_SITE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Legacy")
                .skills("Java")
                .salaryMin(4000000)
                .salaryMax(6000000)
                .currency("INR")
                .description("Closed requisition.")
                .status("CLOSED")
                .postedAt(LocalDateTime.now().minusDays(5))
                .easyApply(true)
                .applicantCount(1)
                .build());
    }

    @Test
    @DisplayName("1. POST /api/v1/search paginates deterministically with salary_desc sort and accurate hasMore/totalPages metadata")
    void testPaginationAndSalarySortingAcrossPages() throws Exception {
        // Page 0, size 2, sorted by salary_desc -> should return 903 (5.0M) and 901 (3.0M), hasMore=true, totalPages=2
        UnifiedSearchRequest page0Req = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .entityTypes(List.of("job"))
                .page(0)
                .size(2)
                .sort("salary_desc")
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(page0Req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCount").value(3))
                .andExpect(jsonPath("$.data.countExact").value(true))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andExpect(jsonPath("$.data.sort").value("salary_desc"))
                .andExpect(jsonPath("$.data.sortDirection").value("DESC"))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(3))
                .andExpect(jsonPath("$.data.categories.jobs.totalPages").value(2))
                .andExpect(jsonPath("$.data.categories.jobs.hasMore").value(true))
                .andExpect(jsonPath("$.data.categories.jobs.items.length()").value(2))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id").value(903))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id").value(901));

        // Page 1, size 2, sorted by salary_desc -> should return 902 (2.4M), hasMore=false
        UnifiedSearchRequest page1Req = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .entityTypes(List.of("job"))
                .page(1)
                .size(2)
                .sort("salary_desc")
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(page1Req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasMore").value(false))
                .andExpect(jsonPath("$.data.categories.jobs.hasMore").value(false))
                .andExpect(jsonPath("$.data.categories.jobs.items.length()").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id").value(902));
    }

    @Test
    @DisplayName("2. POST /api/v1/search executes IN filter and computes accurate facet aggregations excluding CLOSED jobs")
    void testStructuredInFilterAndFacetAggregations() throws Exception {
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .entityTypes(List.of("job"))
                .filters(List.of(
                        SearchFilterCriterion.builder()
                                .field("workMode")
                                .operator("IN")
                                .value(List.of("REMOTE", "HYBRID"))
                                .build(),
                        SearchFilterCriterion.builder()
                                .field("salaryMin")
                                .operator("GTE")
                                .value(2000000)
                                .build()
                ))
                .facets(List.of("workMode", "employmentType", "location"))
                .sort("salary_asc")
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(3))
                .andExpect(jsonPath("$.data.sort").value("salary_asc"))
                .andExpect(jsonPath("$.data.sortDirection").value("ASC"))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].id").value(902))
                .andExpect(jsonPath("$.data.categories.jobs.items[1].id").value(901))
                .andExpect(jsonPath("$.data.categories.jobs.items[2].id").value(903))
                .andExpect(jsonPath("$.data.facets.workMode.buckets.length()").value(2))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[0].key").value("REMOTE"))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[0].count").value(2))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[1].key").value("HYBRID"))
                .andExpect(jsonPath("$.data.facets.workMode.buckets[1].count").value(1));
    }

    @Test
    @DisplayName("3. POST /api/v1/search rejects deep pagination, unsupported facets, and entity-incompatible sort keys with HTTP 400")
    void testRejectsDeepPaginationAndInvalidFacetsOrSorts() throws Exception {
        UnifiedSearchRequest invalidReq = UnifiedSearchRequest.builder()
                .query("Software Engineer")
                .entityTypes(List.of("company"))
                .page(250)
                .size(50)
                .sort("salary_desc")
                .facets(List.of("workMode"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.page").exists())
                .andExpect(jsonPath("$.data.sort").exists())
                .andExpect(jsonPath("$.data.['facets.workMode']").exists());
    }
}

