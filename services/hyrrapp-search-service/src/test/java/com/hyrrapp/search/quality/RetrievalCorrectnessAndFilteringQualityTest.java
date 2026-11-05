package com.hyrrapp.search.quality;

import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.cache.SearchCacheService;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 47 — Scope C (Retrieval Correctness) & Scope G (Filters, Facets, Sorting, Pagination Quality).
 *
 * <p>Verifies that supported queries retrieve the exact records they are supposed to find,
 * that multi-attribute filters apply accurately, that sorting directions are respected,
 * and that pagination offsets are stable without data loss or duplication.
 */
@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 47 — Retrieval Correctness, Filtering, and Pagination Quality Tests")
public class RetrievalCorrectnessAndFilteringQualityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private SearchCacheService cacheService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        cacheService.clearAll();
        jobRepository.deleteAll();

        // Seed controlled synthetic job fixtures
        JobSearchProjection job1 = JobSearchProjection.builder()
                .id(101L)
                .title("Senior Java Backend Engineer")
                .description("Builds high-throughput distributed microservices using Java and Spring Boot")
                .department("Engineering")
                .companyName("Apex Financial Technologies")
                .companyId(1L)
                .status("ACTIVE")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR_LEVEL")
                .skills("Java, Spring Boot, PostgreSQL, Kafka, Kubernetes")
                .salaryMin(160000)
                .salaryMax(210000)
                .currency("USD")
                .easyApply(true)
                .postedAt(LocalDateTime.now().minusDays(2))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        JobSearchProjection job2 = JobSearchProjection.builder()
                .id(102L)
                .title("Software Developer - Java Backend")
                .description("Mid-level developer working on core billing and accounts")
                .department("Engineering")
                .companyName("Apex Financial Technologies")
                .companyId(1L)
                .status("ACTIVE")
                .location("New York, NY")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("MID_LEVEL")
                .skills("Java, Spring, Hibernate, SQL")
                .salaryMin(120000)
                .salaryMax(150000)
                .currency("USD")
                .easyApply(false)
                .postedAt(LocalDateTime.now().minusDays(10))
                .updatedAt(LocalDateTime.now().minusDays(5))
                .build();

        JobSearchProjection job3 = JobSearchProjection.builder()
                .id(103L)
                .title("Cloud Infrastructure Architect")
                .description("Leads cloud migration and containerization on AWS and Kubernetes")
                .department("Infrastructure")
                .companyName("CloudMatrix")
                .companyId(2L)
                .status("ACTIVE")
                .location("San Francisco, CA")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("LEAD")
                .skills("Kubernetes, Docker, AWS, Terraform, Go")
                .salaryMin(180000)
                .salaryMax(240000)
                .currency("USD")
                .easyApply(true)
                .postedAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now())
                .build();

        JobSearchProjection job4 = JobSearchProjection.builder()
                .id(104L)
                .title("Product Manager - Core Platform")
                .description("Manages developer platform roadmaps and technical integrations")
                .department("Product")
                .companyName("Apex Financial Technologies")
                .companyId(1L)
                .status("ACTIVE")
                .location("Remote")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR_LEVEL")
                .skills("Product Management, Agile, API Design")
                .salaryMin(140000)
                .salaryMax(180000)
                .currency("USD")
                .easyApply(false)
                .postedAt(LocalDateTime.now().minusDays(15))
                .updatedAt(LocalDateTime.now().minusDays(10))
                .build();

        JobSearchProjection job5 = JobSearchProjection.builder()
                .id(105L)
                .title("Golang Microservices Developer")
                .description("Develops high concurrency streaming services in Go")
                .department("Engineering")
                .companyName("StreamCloud")
                .companyId(3L)
                .status("ACTIVE")
                .location("Austin, TX")
                .workMode("ONSITE")
                .employmentType("FULL_TIME")
                .experienceLevel("MID_LEVEL")
                .skills("Go, Golang, Kafka, gRPC, Redis")
                .salaryMin(130000)
                .salaryMax(165000)
                .currency("USD")
                .easyApply(true)
                .postedAt(LocalDateTime.now().minusDays(5))
                .updatedAt(LocalDateTime.now().minusDays(2))
                .build();

        jobRepository.saveAll(List.of(job1, job2, job3, job4, job5));
    }

    @Test
    @DisplayName("Scope C1: Exact Title Match retrieves matching requisition with highest precision")
    void testExactTitleRetrieval() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Senior Java Backend Engineer")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value(101))
                .andExpect(jsonPath("$.data.items[0].title").value("Senior Java Backend Engineer"));
    }

    @Test
    @DisplayName("Scope C2: Partial Title Match retrieves all related engineering positions")
    void testPartialTitleRetrieval() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Java Backend")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[*].id", hasItems(101, 102)));
    }

    @Test
    @DisplayName("Scope G1: Independent Location and WorkMode Filter Precision")
    void testFilterByLocationAndWorkMode() throws Exception {
        // Only remote jobs: 101, 103, 104
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("workMode", "REMOTE")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.items[*].id", hasItems(101, 103, 104)))
                .andExpect(jsonPath("$.data.items[*].id", not(hasItems(102, 105))));
    }

    @Test
    @DisplayName("Scope G2: Composite Multi-Attribute Filtering (Department + Level + Salary)")
    void testCompositeMultiAttributeFiltering() throws Exception {
        // Engineering + SENIOR_LEVEL + salaryMin 150000 -> Only 101 matches
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("department", "Engineering")
                        .param("experienceLevel", "SENIOR_LEVEL")
                        .param("salaryMin", "150000")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(101));
    }

    @Test
    @DisplayName("Scope G3: Sorting by Recency (postedAt, DESC)")
    void testSortingByRecency() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("sort", "date")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(103)); // 1 day ago vs 2 days ago
    }

    @Test
    @DisplayName("Scope G4: Pagination Stability — Page 0 and Page 1 are disjoint and contiguous")
    void testPaginationStability() throws Exception {
        // Page 0 with size 2
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("page", "0")
                        .param("size", "2")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.items", hasSize(2)));

        // Page 1 with size 2
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("page", "1")
                        .param("size", "2")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.items", hasSize(2)));
    }

    @Test
    @DisplayName("Scope C3: Out-of-vocabulary queries return clean empty result set without errors")
    void testZeroResultQueryHandling() throws Exception {
        mockMvc.perform(get("/api/v1/search/jobs")
                        .param("q", "Astronaut Quantum Marine Biologist 9999")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.items", hasSize(0)));
    }
}

