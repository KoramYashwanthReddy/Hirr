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
import org.springframework.transaction.annotation.Transactional;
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
@Transactional
public class JobDiscoverySearchAndFilterIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobSearchService jobSearchService;

    private JobPosting activeJavaJob;
    private JobPosting activeReactJob;
    private JobPosting expiredJob;
    private JobPosting futureScheduledJob;
    private JobPosting closedJob;
    private JobPosting featuredHighSalaryJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Active Java Backend Job
        activeJavaJob = JobPosting.builder()
                .title("Senior Java Spring Boot Engineer")
                .company("Acme Enterprise")
                .location("Bengaluru, Karnataka, India")
                .workMode("Remote")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Mid-Senior level")
                .minExperienceYears(4)
                .maxExperienceYears(8)
                .salaryMin(java.math.BigDecimal.valueOf(1800000))
                .salaryMax(java.math.BigDecimal.valueOf(2800000))
                .currency("INR")
                .payPeriod("ANNUAL")
                .skills("Java, Spring Boot, PostgreSQL, Redis, Kafka")
                .requiredSkills("Java, Spring Boot, SQL")
                .preferredSkills("Kafka, Docker")
                .description("Build scalable distributed microservices in Java 21.")
                .responsibilities("Design REST APIs, optimize database queries.")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .categoryId(101L)
                .isFeatured(false)
                .applicationsCount(4)
                .createdAt(LocalDateTime.now().minusDays(2))
                .publishedAt(LocalDateTime.now().minusDays(2))
                .build();

        // 2. Active React Frontend Job
        activeReactJob = JobPosting.builder()
                .title("Senior Frontend Architect React")
                .company("Designify Technologies")
                .location("Hyderabad, Telangana, India")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Mid-Senior level")
                .minExperienceYears(5)
                .maxExperienceYears(10)
                .salaryMin(java.math.BigDecimal.valueOf(2000000))
                .salaryMax(java.math.BigDecimal.valueOf(3200000))
                .currency("INR")
                .payPeriod("ANNUAL")
                .skills("JavaScript, TypeScript, React, Next.js, CSS")
                .requiredSkills("React, TypeScript")
                .description("Architect responsive web applications with high performance.")
                .responsibilities("Lead web frontends and design systems.")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .categoryId(102L)
                .isFeatured(false)
                .applicationsCount(12)
                .createdAt(LocalDateTime.now().minusDays(5))
                .publishedAt(LocalDateTime.now().minusDays(5))
                .build();

        // 3. Expired Job (expiresAt in the past) -> Must be excluded from public search
        expiredJob = JobPosting.builder()
                .title("Java Junior Developer (Expired)")
                .company("Legacy Systems")
                .location("Bengaluru, Karnataka, India")
                .workMode("On-site")
                .employmentType("Full-time")
                .skills("Java, JDBC")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .createdAt(LocalDateTime.now().minusDays(45))
                .expiresAt(LocalDateTime.now().minusDays(1)) // Expired yesterday
                .build();

        // 4. Future Scheduled Job (scheduledPublishAt in future) -> Must be excluded from public search
        futureScheduledJob = JobPosting.builder()
                .title("Staff Java Distributed Systems (Scheduled)")
                .company("Future Cloud")
                .location("Remote")
                .workMode("Remote")
                .employmentType("Full-time")
                .skills("Java, Kubernetes")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .createdAt(LocalDateTime.now().minusDays(1))
                .scheduledPublishAt(LocalDateTime.now().plusDays(2)) // Scheduled 2 days later
                .build();

        // 5. Closed Job -> Must be excluded from public search
        closedJob = JobPosting.builder()
                .title("Java Tech Lead (Closed)")
                .company("Closed Inc")
                .location("Bengaluru, Karnataka, India")
                .workMode("Remote")
                .employmentType("Full-time")
                .skills("Java, Architecture")
                .status("CLOSED")
                .approvalStatus("APPROVED")
                .createdAt(LocalDateTime.now().minusDays(10))
                .build();

        // 6. Featured High Salary Executive Role
        featuredHighSalaryJob = JobPosting.builder()
                .title("VP of Engineering Java & Cloud")
                .company("Global Scale Corp")
                .location("Remote")
                .workMode("Remote")
                .employmentType("Full-time")
                .department("Leadership")
                .experienceLevel("Director / Executive")
                .minExperienceYears(12)
                .maxExperienceYears(20)
                .salaryMin(java.math.BigDecimal.valueOf(6000000))
                .salaryMax(java.math.BigDecimal.valueOf(9000000))
                .currency("INR")
                .payPeriod("ANNUAL")
                .skills("Java, Distributed Systems, Cloud Architecture, Leadership")
                .description("Lead high scale global engineering organizations.")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .categoryId(101L)
                .isFeatured(true)
                .promotionTier("FEATURED")
                .applicationsCount(2)
                .createdAt(LocalDateTime.now().minusHours(12))
                .publishedAt(LocalDateTime.now().minusHours(12))
                .build();

        jobPostingRepository.saveAll(List.of(
                activeJavaJob, activeReactJob, expiredJob,
                futureScheduledJob, closedJob, featuredHighSalaryJob
        ));
    }

    @Test
    @DisplayName("Module 21: Keyword search across title, description, skills, company, and location")
    void testKeywordSearchMultiField() {
        // Query "Kafka" matches activeJavaJob skills
        JobSearchCriteria criteria1 = JobSearchCriteria.builder()
                .query("Kafka")
                .build();
        PageResponse<JobSearchResultDto> res1 = jobSearchService.searchJobs(criteria1, null);
        assertThat(res1.getContent())
                .extracting(JobSearchResultDto::getTitle)
                .contains("Senior Java Spring Boot Engineer")
                .doesNotContain("Senior Frontend Architect React");

        // Query "Acme" matches company
        JobSearchCriteria criteria2 = JobSearchCriteria.builder()
                .query("Acme")
                .build();
        PageResponse<JobSearchResultDto> res2 = jobSearchService.searchJobs(criteria2, null);
        assertThat(res2.getContent())
                .extracting(JobSearchResultDto::getTitle)
                .contains("Senior Java Spring Boot Engineer");
    }

    @Test
    @DisplayName("Module 21: Server-side discovery boundary excludes expired, future scheduled, and closed jobs")
    void testDiscoverabilityBoundary() {
        // Query "Java" matches activeJavaJob, featuredHighSalaryJob, expiredJob, futureScheduledJob, and closedJob
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Java")
                .build();
        PageResponse<JobSearchResultDto> results = jobSearchService.searchJobs(criteria, null);

        List<String> titles = results.getContent().stream()
                .map(JobSearchResultDto::getTitle)
                .toList();

        // Only active, published, non-expired jobs must appear
        assertThat(titles).contains("Senior Java Spring Boot Engineer", "VP of Engineering Java & Cloud");
        assertThat(titles).doesNotContain("Java Junior Developer (Expired)");
        assertThat(titles).doesNotContain("Staff Java Distributed Systems (Scheduled)");
        assertThat(titles).doesNotContain("Java Tech Lead (Closed)");
    }

    @Test
    @DisplayName("Module 21: Composable structured filters (workplace, category, experience, salary, featured)")
    void testStructuredFiltersCombination() {
        // Filter: Remote workplace, category 101, minSalary >= 1,500,000
        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .workplace(List.of("Remote"))
                .categoryId(101L)
                .minSalary(1500000)
                .maxSalary(3000000)
                .build();

        PageResponse<JobSearchResultDto> res = jobSearchService.searchJobs(criteria, null);
        assertThat(res.getContent())
                .extracting(JobSearchResultDto::getTitle)
                .contains("Senior Java Spring Boot Engineer")
                .doesNotContain("Senior Frontend Architect React", "VP of Engineering Java & Cloud");

        // Filter: Featured only
        JobSearchCriteria featuredCriteria = JobSearchCriteria.builder()
                .isFeatured(true)
                .build();
        PageResponse<JobSearchResultDto> featuredRes = jobSearchService.searchJobs(featuredCriteria, null);
        assertThat(featuredRes.getContent())
                .extracting(JobSearchResultDto::getTitle)
                .contains("VP of Engineering Java & Cloud")
                .doesNotContain("Senior Java Spring Boot Engineer");
    }

    @Test
    @DisplayName("Module 21: Deterministic sorting allowlist (NEWEST, OLDEST, SALARY_HIGH, SALARY_LOW, TITLE_ASC)")
    void testSortingAllowlist() {
        // Sort by SALARY_HIGH
        JobSearchCriteria salaryHighCriteria = JobSearchCriteria.builder()
                .query("Java")
                .sort("SALARY_HIGH")
                .build();
        PageResponse<JobSearchResultDto> salaryHighRes = jobSearchService.searchJobs(salaryHighCriteria, null);
        List<JobSearchResultDto> content = salaryHighRes.getContent();
        assertThat(content).isNotEmpty();
        assertThat(content.get(0).getTitle()).isEqualTo("VP of Engineering Java & Cloud");

        // Sort by TITLE_ASC
        JobSearchCriteria titleAscCriteria = JobSearchCriteria.builder()
                .sort("TITLE_ASC")
                .build();
        PageResponse<JobSearchResultDto> titleAscRes = jobSearchService.searchJobs(titleAscCriteria, null);
        List<String> sortedTitles = titleAscRes.getContent().stream()
                .map(JobSearchResultDto::getTitle)
                .toList();
        assertThat(sortedTitles).isSortedAccordingTo(String.CASE_INSENSITIVE_ORDER);
    }

    @Test
    @DisplayName("Module 21: Bounded pagination clamps page size and computes accurate metadata")
    void testBoundedPagination() {
        JobSearchCriteria pageCriteria = JobSearchCriteria.builder()
                .page(0)
                .size(1)
                .build();

        PageResponse<JobSearchResultDto> pageRes = jobSearchService.searchJobs(pageCriteria, null);
        assertThat(pageRes.getContent()).hasSize(1);
        assertThat(pageRes.getPage()).isEqualTo(0);
        assertThat(pageRes.getSize()).isEqualTo(1);
        assertThat(pageRes.getTotalElements()).isGreaterThanOrEqualTo(3L);
        assertThat(pageRes.isLast()).isFalse();
    }

    @Test
    @DisplayName("Module 21: REST API parity across /api/v1/jobs and legacy /api/jobs/search")
    void testApiEndpointsParity() throws Exception {
        // 1. Canonical /api/v1/jobs
        mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "Java")
                        .param("workplace", "Remote")
                        .param("sort", "SALARY_HIGH")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", not(empty())))
                .andExpect(jsonPath("$.data.content[0].title").value("VP of Engineering Java & Cloud"));

        // 2. Canonical /api/v1/jobs/search
        mockMvc.perform(get("/api/v1/jobs/search")
                        .param("q", "Java")
                        .param("workplace", "Remote"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", not(empty())));

        // 3. Interoperable /api/jobs/search delegation
        mockMvc.perform(get("/api/jobs/search")
                        .param("q", "Java")
                        .param("workplace", "Remote"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", not(empty())));
    }
}
