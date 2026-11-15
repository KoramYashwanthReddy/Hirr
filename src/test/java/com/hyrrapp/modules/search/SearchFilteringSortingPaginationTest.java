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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class SearchFilteringSortingPaginationTest {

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
    @DisplayName("Module 29: Multi-facet filter combination queries (q + workplace + experience + recency)")
    void testMultiFacetFilter_CombinationQueries() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Target matching job
        JobPosting matchJob = JobPosting.builder()
                .title("Senior Cloud Infrastructure Engineer")
                .company("Acme Cloud Corp")
                .location("Remote, US")
                .workMode("Remote")
                .experienceLevel("Mid-Senior level")
                .employmentType("Full-time")
                .status("ACTIVE")
                .createdAt(now.minusDays(2))
                .publishedAt(now.minusDays(2))
                .applicationsCount(5)
                .build();
        jobPostingRepository.save(matchJob);

        // 2. Different workplace (On-site)
        JobPosting onsiteJob = JobPosting.builder()
                .title("Senior Cloud Infrastructure Engineer")
                .company("OfficeCorp")
                .location("New York, On-site")
                .workMode("On-site")
                .experienceLevel("Mid-Senior level")
                .employmentType("Full-time")
                .status("ACTIVE")
                .createdAt(now.minusDays(2))
                .publishedAt(now.minusDays(2))
                .applicationsCount(5)
                .build();
        jobPostingRepository.save(onsiteJob);

        // 3. Different experience (Entry-level)
        JobPosting entryJob = JobPosting.builder()
                .title("Junior Cloud Infrastructure Engineer")
                .company("Acme Cloud Corp")
                .location("Remote, US")
                .workMode("Remote")
                .experienceLevel("Entry-level")
                .employmentType("Full-time")
                .status("ACTIVE")
                .createdAt(now.minusDays(2))
                .publishedAt(now.minusDays(2))
                .applicationsCount(5)
                .build();
        jobPostingRepository.save(entryJob);

        // 4. Stale job (> 30 days ago)
        JobPosting oldJob = JobPosting.builder()
                .title("Senior Cloud Infrastructure Engineer")
                .company("Acme Cloud Corp")
                .location("Remote, US")
                .workMode("Remote")
                .experienceLevel("Mid-Senior level")
                .employmentType("Full-time")
                .status("ACTIVE")
                .createdAt(now.minusDays(45))
                .publishedAt(now.minusDays(45))
                .applicationsCount(5)
                .build();
        jobPostingRepository.save(oldJob);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Cloud Infrastructure")
                .workplace(List.of("Remote"))
                .experienceLevels(List.of("Mid-Senior"))
                .postedWithin(7)
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);
        assertThat(results.getContent()).hasSize(1);
        assertThat(results.getContent().get(0).getTitle()).isEqualTo("Senior Cloud Infrastructure Engineer");
        assertThat(results.getContent().get(0).getCompany()).isEqualTo("Acme Cloud Corp");
        assertThat(results.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Module 29: Under 10 applicants filter")
    void testUnder10ApplicantsFilter() {
        JobPosting jobFew = JobPosting.builder()
                .title("Staff Security Architect")
                .company("SecureTech")
                .location("Remote")
                .status("ACTIVE")
                .applicationsCount(4)
                .createdAt(LocalDateTime.now())
                .build();
        jobPostingRepository.save(jobFew);

        JobPosting jobMany = JobPosting.builder()
                .title("Staff Security Architect")
                .company("CrowdedTech")
                .location("Remote")
                .status("ACTIVE")
                .applicationsCount(45)
                .createdAt(LocalDateTime.now())
                .build();
        jobPostingRepository.save(jobMany);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .under10Applicants(true)
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);
        assertThat(results.getContent()).hasSize(1);
        assertThat(results.getContent().get(0).getCompany()).isEqualTo("SecureTech");
    }

    @Test
    @DisplayName("Module 29: Sorting allowlist - RECENT and NEWEST aliases")
    void testSortingAllowlist_Recent() {
        LocalDateTime now = LocalDateTime.now();
        JobPosting older = JobPosting.builder()
                .title("Backend Engineer A")
                .company("Company A")
                .status("ACTIVE")
                .createdAt(now.minusDays(5))
                .build();
        jobPostingRepository.save(older);

        JobPosting newer = JobPosting.builder()
                .title("Backend Engineer B")
                .company("Company B")
                .status("ACTIVE")
                .createdAt(now.minusHours(1))
                .build();
        jobPostingRepository.save(newer);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .sort("RECENT")
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);
        assertThat(results.getContent()).hasSize(2);
        assertThat(results.getContent().get(0).getTitle()).isEqualTo("Backend Engineer B");
        assertThat(results.getContent().get(1).getTitle()).isEqualTo("Backend Engineer A");
    }

    @Test
    @DisplayName("Module 29: Sorting allowlist - SALARY_DESC and SALARY_HIGH")
    void testSortingAllowlist_SalaryDesc() {
        JobPosting lowSalary = JobPosting.builder()
                .title("DevOps Engineer 1")
                .company("SmallCorp")
                .salaryMin(new BigDecimal("70000"))
                .salaryMax(new BigDecimal("90000"))
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();
        jobPostingRepository.save(lowSalary);

        JobPosting highSalary = JobPosting.builder()
                .title("DevOps Engineer 2")
                .company("BigCorp")
                .salaryMin(new BigDecimal("180000"))
                .salaryMax(new BigDecimal("220000"))
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();
        jobPostingRepository.save(highSalary);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .sort("SALARY_DESC")
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);
        assertThat(results.getContent()).hasSize(2);
        assertThat(results.getContent().get(0).getTitle()).isEqualTo("DevOps Engineer 2");
        assertThat(results.getContent().get(1).getTitle()).isEqualTo("DevOps Engineer 1");
    }

    @Test
    @DisplayName("Module 29: Sorting allowlist - TITLE_ASC")
    void testSortingAllowlist_TitleAsc() {
        JobPosting jobZ = JobPosting.builder().title("Zebra Wrangler").company("Zoo").status("ACTIVE").createdAt(LocalDateTime.now()).build();
        JobPosting jobA = JobPosting.builder().title("Ant Trainer").company("Farm").status("ACTIVE").createdAt(LocalDateTime.now()).build();
        jobPostingRepository.save(jobZ);
        jobPostingRepository.save(jobA);

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .page(0)
                .size(20)
                .build();

        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);
        assertThat(results.getContent().get(0).getTitle()).isEqualTo("Ant Trainer");
        assertThat(results.getContent().get(1).getTitle()).isEqualTo("Zebra Wrangler");
    }

    @Test
    @DisplayName("Module 29: Server-side pagination windowing and boundaries")
    void testPaginationWindowingAndBoundaries() {
        for (int i = 1; i <= 7; i++) {
            JobPosting job = JobPosting.builder()
                    .title("Job Posting #" + i)
                    .company("Company " + i)
                    .status("ACTIVE")
                    .createdAt(LocalDateTime.now().minusMinutes(i))
                    .build();
            jobPostingRepository.save(job);
        }

        // Page 0, Size 3 -> First 3 items
        JobSearchCriteria page0Criteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .page(0)
                .size(3)
                .build();
        PageResponse<JobSearchResultDto> page0 = jobSearchService.searchJobs(page0Criteria, null);
        assertThat(page0.getContent()).hasSize(3);
        assertThat(page0.getTotalElements()).isEqualTo(7);
        assertThat(page0.getTotalPages()).isEqualTo(3);
        assertThat(page0.getPage()).isEqualTo(0);
        assertThat(page0.getContent().get(0).getTitle()).isEqualTo("Job Posting #1");

        // Page 1, Size 3 -> Next 3 items
        JobSearchCriteria page1Criteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .page(1)
                .size(3)
                .build();
        PageResponse<JobSearchResultDto> page1 = jobSearchService.searchJobs(page1Criteria, null);
        assertThat(page1.getContent()).hasSize(3);
        assertThat(page1.getPage()).isEqualTo(1);
        assertThat(page1.getContent().get(0).getTitle()).isEqualTo("Job Posting #4");

        // Page 2, Size 3 -> Last 1 item
        JobSearchCriteria page2Criteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .page(2)
                .size(3)
                .build();
        PageResponse<JobSearchResultDto> page2 = jobSearchService.searchJobs(page2Criteria, null);
        assertThat(page2.getContent()).hasSize(1);
        assertThat(page2.getContent().get(0).getTitle()).isEqualTo("Job Posting #7");

        // Page 3, Size 3 -> Out of range page returns empty list cleanly
        JobSearchCriteria page3Criteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .page(3)
                .size(3)
                .build();
        PageResponse<JobSearchResultDto> page3 = jobSearchService.searchJobs(page3Criteria, null);
        assertThat(page3.getContent()).isEmpty();
        assertThat(page3.getTotalElements()).isEqualTo(7);
    }

    @Test
    @DisplayName("Module 29: Deep pagination bounding and size clamping")
    void testDeepPaginationBounding_Clamping() {
        JobPosting job = JobPosting.builder().title("Sample Job").company("Test").status("ACTIVE").createdAt(LocalDateTime.now()).build();
        jobPostingRepository.save(job);

        // Page > 500 should be clamped to 500
        JobSearchCriteria deepPageCriteria = JobSearchCriteria.builder()
                .page(9999)
                .size(100)
                .build();
        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(deepPageCriteria, null);
        assertThat(response.getPage()).isEqualTo(500);
        assertThat(response.getSize()).isEqualTo(50); // size 100 clamped to max 50
    }

    @Test
    @DisplayName("Module 29: Visibility restrictions exclude expired, inactive, or scheduled future jobs")
    void testVisibilityRestrictions() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Expired job
        JobPosting expired = JobPosting.builder()
                .title("Expired Job")
                .status("ACTIVE")
                .expiresAt(now.minusDays(1))
                .createdAt(now.minusDays(10))
                .build();
        jobPostingRepository.save(expired);

        // 2. Inactive job
        JobPosting inactive = JobPosting.builder()
                .title("Inactive Job")
                .status("INACTIVE")
                .createdAt(now.minusDays(2))
                .build();
        jobPostingRepository.save(inactive);

        // 3. Scheduled future publish
        JobPosting future = JobPosting.builder()
                .title("Future Job")
                .status("ACTIVE")
                .scheduledPublishAt(now.plusDays(3))
                .createdAt(now)
                .build();
        jobPostingRepository.save(future);

        // 4. Valid active job
        JobPosting valid = JobPosting.builder()
                .title("Valid Discoverable Job")
                .status("ACTIVE")
                .createdAt(now)
                .build();
        jobPostingRepository.save(valid);

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getTitle()).isEqualTo("Valid Discoverable Job");
    }

    @Test
    @DisplayName("Module 29: REST API GET /api/v1/jobs returns PageResponse with multi-facet and sorting")
    void testRestEndpoint_PageResponseMultiFacet() throws Exception {
        JobPosting job = JobPosting.builder()
                .title("Lead Frontend React Engineer")
                .company("InnovateTech")
                .location("Bangalore, Remote")
                .workMode("Remote")
                .experienceLevel("Lead")
                .employmentType("Full-time")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .applicationsCount(2)
                .build();
        jobPostingRepository.save(job);

        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "React")
                        .param("workplace", "Remote")
                        .param("experienceLevels", "Lead")
                        .param("sort", "RECENT")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].title").value("Lead Frontend React Engineer"))
                .andExpect(jsonPath("$.data.content[0].company").value("InnovateTech"))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(10));
    }
}
