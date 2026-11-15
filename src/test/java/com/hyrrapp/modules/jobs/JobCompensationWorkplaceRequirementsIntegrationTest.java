package com.hyrrapp.modules.jobs;

import com.hyrrapp.modules.jobs.compensation.CompensationPeriod;
import com.hyrrapp.modules.jobs.compensation.SalaryDisclosureStatus;
import com.hyrrapp.modules.jobs.workplace.EmploymentType;
import com.hyrrapp.modules.jobs.workplace.WorkMode;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class JobCompensationWorkplaceRequirementsIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    private Company testCompany;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        testCompany = new Company();
        testCompany.setName("Apex Global Software");
        testCompany.setDomain("apexsoftware.com");
        testCompany.setWebsite("https://apexsoftware.com");
        testCompany = companyRepository.save(testCompany);
    }

    @Test
    @DisplayName("Module 33 Scenario 1: Complete job details return structured compensation, workplace, and requirements")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testCompleteJobDetailsReturnsComprehensiveData() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompany.getId())
                .title("Lead Distributed Systems Architect")
                .location("Hyderabad, Telangana, India")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .currency("INR")
                .payPeriod("ANNUAL")
                .salaryMin(new BigDecimal("3000000"))
                .salaryMax(new BigDecimal("4500000"))
                .isSalaryDisclosed(true)
                .isSalaryNegotiable(true)
                .minExperienceYears(7)
                .maxExperienceYears(12)
                .educationRequirement("Bachelor's or Master's in Computer Science or equivalent")
                .certificationsRequirement("AWS Certified Solutions Architect, CKA")
                .skills("Java, Distributed Systems, Kafka, Kubernetes, PostgreSQL")
                .requiredSkills("Java, Distributed Systems, Kafka")
                .preferredSkills("Kubernetes, PostgreSQL")
                .responsibilities("Lead architecture of mission-critical services\nMentor senior engineers\nDesign resilient distributed protocols")
                .benefits("Comprehensive Health Insurance\nRemote Home Office Stipend\nRetirement 401k/PF Matching\nAnnual Learning Budget")
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(job.getId()))
                // 1. Compensation structure
                .andExpect(jsonPath("$.data.salary").value(containsString("3,000,000")))
                .andExpect(jsonPath("$.data.salary").value(containsString("4,500,000")))
                .andExpect(jsonPath("$.data.compensation.disclosureStatus").value(SalaryDisclosureStatus.DISCLOSED.name()))
                .andExpect(jsonPath("$.data.compensation.period").value(CompensationPeriod.ANNUAL.name()))
                .andExpect(jsonPath("$.data.compensation.salaryMin").value(3000000))
                .andExpect(jsonPath("$.data.compensation.salaryMax").value(4500000))
                // 2. Workplace conditions
                .andExpect(jsonPath("$.data.workplaceType").value("Hybrid"))
                .andExpect(jsonPath("$.data.workplaceArrangement.employmentType").value(EmploymentType.FULL_TIME.name()))
                .andExpect(jsonPath("$.data.workplaceArrangement.workMode").value(WorkMode.HYBRID.name()))
                .andExpect(jsonPath("$.data.workplaceArrangement.location.formattedDisplay").exists())
                // 3. Qualifications, Skills & Benefits
                .andExpect(jsonPath("$.data.minExperienceYears").value(7))
                .andExpect(jsonPath("$.data.maxExperienceYears").value(12))
                .andExpect(jsonPath("$.data.educationRequirement").value(containsString("Bachelor's")))
                .andExpect(jsonPath("$.data.certificationsRequirement").value(containsString("Solutions Architect")))
                .andExpect(jsonPath("$.data.requiredSkills").value(containsString("Java")))
                .andExpect(jsonPath("$.data.preferredSkills").value(containsString("Kubernetes")))
                .andExpect(jsonPath("$.data.benefits").value(containsString("Health Insurance")));
    }

    @Test
    @DisplayName("Module 33 Scenario 3: Undisclosed compensation returns honest undisclosed state without fabricating zero")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testUndisclosedCompensationPresentsHonestLabel() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompany.getId())
                .title("Staff Research Scientist")
                .location("Bangalore, India")
                .workMode("On-site")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(3))
                .isSalaryDisclosed(false)
                .isSalaryNegotiable(true)
                .description("Advanced ML research.")
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.salary").value("Salary negotiable"))
                .andExpect(jsonPath("$.data.salaryMin").doesNotExist())
                .andExpect(jsonPath("$.data.salaryMax").doesNotExist())
                .andExpect(jsonPath("$.data.compensation.disclosureStatus").value(SalaryDisclosureStatus.NOT_DISCLOSED.name()));
    }

    @Test
    @DisplayName("Module 33 Scenario 7: Job with no benefits handles empty state honestly")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testJobWithNoBenefitsReturnsEmptyWithoutFabrication() throws Exception {
        JobPosting job = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompany.getId())
                .title("Technical Consultant")
                .location("Remote")
                .workMode("Remote")
                .employmentType("Contract")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .benefits(null)
                .build());

        mockMvc.perform(get("/api/v1/jobs/" + job.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.benefits").doesNotExist())
                .andExpect(jsonPath("$.data.requirementsSummary.benefitsList").isEmpty());
    }
}
