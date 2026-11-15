package com.hyrrapp.modules.search;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.JobSearchService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class SearchReliabilityAndErrorHandlingTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobSearchService jobSearchService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobPostingRepository.deleteAll();
    }

    @Test
    @DisplayName("Module 30: Empty search results return HTTP 200 with structured empty PageResponse")
    void testEmptySearchResults_ReturnStructured200() throws Exception {
        // Given no jobs exist matching the query
        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "NonExistentTechnologyXYZ")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content", hasSize(0)))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.page").value(0));
    }

    @Test
    @DisplayName("Module 30: Unfiltered baseline query when database is empty returns HTTP 200 empty list")
    void testUnfilteredEmptyDatabase_ReturnsStructured200() throws Exception {
        mockMvc.perform(get("/api/v1/jobs")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(0)))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @DisplayName("Module 30: Resilient partial-data handling for jobs with missing optional attributes")
    void testPartialDataHandling_NullAndMissingAttributesHandledGracefully() {
        // Job with minimal fields (missing salary, location, skills, description)
        JobPosting partialJob = JobPosting.builder()
                .title("Software Engineer")
                .company("Acme Corp")
                .status("ACTIVE")
                .isSalaryDisclosed(false)
                .department("Engineering")
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build();
        partialJob = jobPostingRepository.save(partialJob);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Software")
                .page(0)
                .size(10)
                .build();

        PageResponse<JobSearchResultDto> result = jobSearchService.searchJobs(criteria, null);

        assertThat(result.getContent()).hasSize(1);
        JobSearchResultDto dto = result.getContent().get(0);

        assertThat(dto.getId()).isEqualTo(partialJob.getId());
        assertThat(dto.getTitle()).isEqualTo("Software Engineer");
        assertThat(dto.getCompany()).isEqualTo("Acme Corp");
        // Resilient fallbacks for optional fields
        assertThat(dto.getIsSalaryDisclosed()).isFalse();
        assertThat(dto.getIsCompanyVerified()).isFalse();
        assertThat(dto.getEmployerVerificationStatus()).isEqualTo("UNVERIFIED");
        assertThat(dto.getIsMatchScoreAvailable()).isFalse();
        assertThat(dto.getMatchScore()).isNull();
    }

    @Test
    @DisplayName("Module 30: Inactive, closed, or draft jobs are never leaked in search results")
    void testInactiveJobsExcludedFromSearchResults() {
        JobPosting activeJob = JobPosting.builder()
                .title("React Developer")
                .company("Company A")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build();

        JobPosting draftJob = JobPosting.builder()
                .title("React Developer (Draft)")
                .company("Company B")
                .status("DRAFT")
                .createdAt(LocalDateTime.now())
                .build();

        JobPosting closedJob = JobPosting.builder()
                .title("React Developer (Closed)")
                .company("Company C")
                .status("CLOSED")
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now().minusDays(10))
                .build();

        jobPostingRepository.saveAll(List.of(activeJob, draftJob, closedJob));

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("React")
                .page(0)
                .size(10)
                .build();

        PageResponse<JobSearchResultDto> result = jobSearchService.searchJobs(criteria, null);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("React Developer");
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Module 30: Out of range page numbers return empty page gracefully without error")
    void testOutOfRangePagination_ReturnsEmptyContentGracefully() throws Exception {
        JobPosting job = JobPosting.builder()
                .title("Backend Engineer")
                .company("Tech Corp")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build();
        jobPostingRepository.save(job);

        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "Backend")
                        .param("page", "999")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(0)))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }
}
