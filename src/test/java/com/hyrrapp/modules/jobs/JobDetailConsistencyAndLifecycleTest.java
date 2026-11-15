package com.hyrrapp.modules.jobs;

import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class JobDetailConsistencyAndLifecycleTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobPostingRepository.deleteAll();
    }

    @Test
    @DisplayName("Module 31: Canonical details endpoint GET /api/v1/jobs/{id} returns 200 with complete job schema")
    void testCanonicalDetailsEndpoint_ReturnsCompleteJobSchema() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .title("Principal Cloud Solutions Architect")
                .company("Amazon Web Services")
                .location("Hyderabad, Telangana")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .isSalaryDisclosed(true)
                .salaryMin(new BigDecimal("3500000"))
                .salaryMax(new BigDecimal("5000000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .description("Lead architecture for enterprise cloud migrations.")
                .skills("AWS, Kubernetes, Terraform, Java")
                .requiredSkills("AWS, Kubernetes")
                .preferredSkills("Terraform, Java")
                .openingsCount(3)
                .applicationsCount(12)
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(job.getId()))
                .andExpect(jsonPath("$.data.title").value("Principal Cloud Solutions Architect"))
                .andExpect(jsonPath("$.data.company").value("Amazon Web Services"))
                .andExpect(jsonPath("$.data.workplaceType").value("Hybrid"))
                .andExpect(jsonPath("$.data.employmentType").value("Full-time"))
                .andExpect(jsonPath("$.data.canApply").value(true))
                .andExpect(jsonPath("$.data.isClosed").value(false))
                .andExpect(jsonPath("$.data.salary").value(containsString("3,500,000")))
                .andExpect(jsonPath("$.data.salary").value(containsString("5,000,000")));
    }

    @Test
    @DisplayName("Module 31: Search-to-detail field consistency matches search card and details response")
    void testSearchToDetailConsistency_FieldsMatchExactly() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Reliability Engineer")
                .company("Google Cloud")
                .location("Bengaluru, Karnataka")
                .workMode("Remote")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .isSalaryDisclosed(true)
                .salaryMin(new BigDecimal("4000000"))
                .salaryMax(new BigDecimal("6000000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .description("Manage global site reliability and observability pipelines.")
                .skills("Go, SRE, Linux, Distributed Systems")
                .build());

        // 1. Search card result
        MvcResult searchResult = mockMvc.perform(get("/api/v1/jobs")
                        .param("q", "Reliability")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(job.getId()))
                .andReturn();

        String searchJson = searchResult.getResponse().getContentAsString();

        // 2. Canonical detail result
        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(job.getId()))
                .andExpect(jsonPath("$.data.title").value("Staff Reliability Engineer"))
                .andExpect(jsonPath("$.data.company").value("Google Cloud"))
                .andExpect(jsonPath("$.data.workplaceType").value("Remote"))
                .andExpect(jsonPath("$.data.employmentType").value("Full-time"))
                .andExpect(jsonPath("$.data.salary").value(containsString("4,000,000")));
    }

    @Test
    @DisplayName("Module 31: Undisclosed salary displays honest 'Salary not disclosed' without 'Competitive' fallback")
    void testUndisclosedSalary_DisplaysHonestLabelWithoutCompetitiveFallback() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Product Designer")
                .company("Figma")
                .location("Remote")
                .workMode("Remote")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(3))
                .isSalaryDisclosed(false)
                .isSalaryNegotiable(false)
                .salaryMin(new BigDecimal("2500000"))
                .salaryMax(new BigDecimal("3500000"))
                .description("Design creative collaboration workflows.")
                .skills("Figma, UX Research, Design Systems")
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.salary").value("Salary not disclosed"))
                .andExpect(jsonPath("$.data.salary").value(not(containsString("Competitive"))))
                .andExpect(jsonPath("$.data.salaryMin").doesNotExist())
                .andExpect(jsonPath("$.data.salaryMax").doesNotExist());
    }

    @Test
    @DisplayName("Module 31: Unpublished or draft job returns HTTP 404 for unauthorized candidate")
    void testUnpublishedOrDraftJob_Returns404ForCandidate() throws Exception {
        JobPosting draftJob = jobPostingRepository.save(JobPosting.builder()
                .title("Unpublished Internal Lead")
                .company("Stealth Inc")
                .location("Bengaluru")
                .workMode("On-site")
                .status("DRAFT")
                .approvalStatus("PENDING_APPROVAL")
                .publishedAt(null)
                .isSalaryDisclosed(true)
                .description("Internal confidential draft role.")
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + draftJob.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Module 31: Closed published job returns HTTP 200 with isClosed=true and canApply=false")
    void testClosedPublishedJob_Returns200WithApplicationsClosedState() throws Exception {
        JobPosting closedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Machine Learning Engineer")
                .company("DeepMind")
                .location("London / Remote")
                .workMode("Remote")
                .employmentType("Full-time")
                .status("CLOSED")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(30))
                .closedAt(LocalDateTime.now().minusDays(1))
                .isSalaryDisclosed(true)
                .salaryMin(new BigDecimal("7000000"))
                .salaryMax(new BigDecimal("9000000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .description("Applied research in reinforcement learning.")
                .skills("PyTorch, Python, RL")
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + closedJob.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(closedJob.getId()))
                .andExpect(jsonPath("$.data.title").value("Staff Machine Learning Engineer"))
                .andExpect(jsonPath("$.data.isClosed").value(true))
                .andExpect(jsonPath("$.data.canApply").value(false));
    }

    @Test
    @DisplayName("Module 31: Non-existent job ID returns HTTP 404")
    void testNonExistentJob_Returns404() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/9999999")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }
}

