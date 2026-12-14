package com.hyrrapp.modules.jobs;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class JobDetailsAndEmployerTransparencyIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private UserSavedJobRepository userSavedJobRepository;

    @Autowired
    private UserRepository userRepository;

    private Company verifiedCompany;
    private JobPosting publicActiveJob;
    private JobPosting confidentialSalaryJob;
    private JobPosting draftJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        userSavedJobRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobPostingRepository.deleteAll();
        companyRepository.deleteAll();

        // 1. Create a verified company
        verifiedCompany = companyRepository.save(Company.builder()
                .name("Stripe Technologies")
                .domain("stripe.com")
                .website("https://stripe.com")
                .logoUrl("https://stripe.com/logo.png")
                .industry("Financial Services & Fintech")
                .companySize("5000-10000")
                .verification("VERIFIED")
                .verificationStatus("VERIFIED")
                .description("Financial infrastructure for the internet.")
                .city("San Francisco")
                .country("United States")
                .status("ACTIVE")
                .build());

        // 2. Create a public active job with structured content
        publicActiveJob = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Infrastructure Platform Engineer")
                .company("Stripe Technologies")
                .companyId(verifiedCompany.getId())
                .location("Hyderabad, Remote")
                .employmentType("Full-time")
                .department("Infrastructure")
                .experienceLevel("Staff / Principal")
                .minExperienceYears(8)
                .maxExperienceYears(15)
                .skills("Java, Distributed Systems, Kubernetes, AWS, High Concurrency")
                .responsibilities("Architect scalable distributed consensus systems\nLead infrastructure reliability engineering\nMentor staff engineers")
                .requiredSkills("Java, Kubernetes, Distributed Systems")
                .preferredSkills("Rust, eBPF")
                .requiredQualifications("Bachelor's or Master's in CS\n8+ years experience")
                .preferredQualifications("Prior Fintech experience")
                .salaryMin(new BigDecimal("3500000"))
                .salaryMax(new BigDecimal("5000000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(true)
                .status("ACTIVE")
                .externalApplyUrl("https://stripe.com/jobs/apply/12345")
                .applicationsCount(12)
                .createdAt(LocalDateTime.now().minusDays(2))
                .publishedAt(LocalDateTime.now().minusDays(2))
                .build());

        // 3. Create a confidential compensation job
        confidentialSalaryJob = jobPostingRepository.save(JobPosting.builder()
                .title("Executive VP of Global Security")
                .company("Stripe Technologies")
                .companyId(verifiedCompany.getId())
                .location("Bangalore, Hybrid")
                .employmentType("Full-time")
                .department("Security")
                .status("ACTIVE")
                .salaryMin(new BigDecimal("8000000"))
                .salaryMax(new BigDecimal("12000000"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(false) // Confidential salary
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build());

        // 4. Create a draft job
        draftJob = jobPostingRepository.save(JobPosting.builder()
                .title("Confidential Internal Requisition")
                .company("Stripe Technologies")
                .companyId(verifiedCompany.getId())
                .location("Remote")
                .status("DRAFT")
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("Public candidate should retrieve full job details with verified employer transparency metadata")
    void testPublicJobDetails_WithEmployerTransparency() throws Exception {
        mockMvc.perform(get("/api/jobs/{id}/details", publicActiveJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(publicActiveJob.getId()))
                .andExpect(jsonPath("$.data.title").value("Staff Infrastructure Platform Engineer"))
                .andExpect(jsonPath("$.data.workplaceType").value("Remote"))
                .andExpect(jsonPath("$.data.employmentType").value("Full-time"))
                .andExpect(jsonPath("$.data.department").value("Infrastructure"))
                .andExpect(jsonPath("$.data.companyName").value("Stripe Technologies"))
                .andExpect(jsonPath("$.data.isCompanyVerified").value(true))
                .andExpect(jsonPath("$.data.employer.isVerified").value(true))
                .andExpect(jsonPath("$.data.employer.verificationBadgeText").value("Verified Employer"))
                .andExpect(jsonPath("$.data.employer.industry").value("Financial Services & Fintech"))
                .andExpect(jsonPath("$.data.employer.companySize").value("5000-10000"))
                .andExpect(jsonPath("$.data.employer.website").value("https://stripe.com"))
                .andExpect(jsonPath("$.data.salaryMin").value(3500000))
                .andExpect(jsonPath("$.data.salaryMax").value(5000000))
                .andExpect(jsonPath("$.data.salaryCurrency").value("INR"))
                .andExpect(jsonPath("$.data.canApply").value(true))
                .andExpect(jsonPath("$.data.hasApplied").value(false))
                .andExpect(jsonPath("$.data.isStarred").value(false))
                .andExpect(jsonPath("$.data.externalApplyUrl").value("https://stripe.com/jobs/apply/12345"));
    }

    @Test
    @DisplayName("Confidential compensation should be masked for anonymous and public candidates")
    void testConfidentialCompensation_MaskedForPublic() throws Exception {
        mockMvc.perform(get("/api/jobs/{id}/details", confidentialSalaryJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.isSalaryDisclosed").value(false))
                .andExpect(jsonPath("$.data.salaryMin").doesNotExist())
                .andExpect(jsonPath("$.data.salaryMax").doesNotExist())
                .andExpect(jsonPath("$.data.salaryDisplay").value("Salary not disclosed"));
    }

    @Test
    @DisplayName("Draft or inactive job must return 404 Not Found for public user (IDOR protection)")
    void testDraftJob_ConcealedForPublicUser_Returns404() throws Exception {
        mockMvc.perform(get("/api/jobs/{id}/details", draftJob.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Draft job should be visible to company administrator")
    @WithMockUser(username = "admin@stripe.com", roles = {"COMPANY_ADMIN", "ADMIN"})
    void testDraftJob_VisibleToCompanyAdmin() throws Exception {
        mockMvc.perform(get("/api/jobs/{id}/details", draftJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Confidential Internal Requisition"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("Candidate application status should be accurately reflected when candidate has applied")
    void testCandidateApplicationStatus_ReflectedAccurately() throws Exception {
        // Create candidate user
        User candidate = userRepository.save(User.builder()
                .email("candidate_test_" + System.currentTimeMillis() + "@example.com")
                .name("Alex Rivera")
                .password("TestPassword123!")
                .role(Role.USER)
                .build());

        // Create application record
        jobApplicationRepository.save(JobApplication.builder()
                .user(candidate)
                .userId(candidate.getId())
                .jobId(publicActiveJob.getId())
                .status(ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now())
                .build());

        // Perform request authenticated as this candidate
        mockMvc.perform(get("/api/jobs/{id}/details", publicActiveJob.getId())
                        .with(user(UserPrincipal.create(candidate, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasApplied").value(true))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applicationStatus").value("APPLIED"));
    }

    @Test
    @DisplayName("Candidate starred status should be accurately reflected when job is saved")
    void testCandidateStarredStatus_ReflectedAccurately() throws Exception {
        // Create candidate user
        User candidate = userRepository.save(User.builder()
                .email("candidate_star_" + System.currentTimeMillis() + "@example.com")
                .name("Sam Jordan")
                .password("TestPassword123!")
                .role(Role.USER)
                .build());

        // Save job for candidate
        userSavedJobRepository.save(UserSavedJob.builder()
                .userId(candidate.getId())
                .jobId(publicActiveJob.getId())
                .createdAt(LocalDateTime.now())
                .build());

        // Perform request authenticated as this candidate
        mockMvc.perform(get("/api/jobs/{id}/details", publicActiveJob.getId())
                        .with(user(UserPrincipal.create(candidate, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isStarred").value(true));
    }

    @Test
    @DisplayName("Malicious external apply URL with javascript: scheme should be sanitized")
    void testUnsafeExternalApplyUrl_IsSanitized() throws Exception {
        JobPosting maliciousJob = jobPostingRepository.save(JobPosting.builder()
                .title("Vulnerable Role Test")
                .company("Test Co")
                .companyId(verifiedCompany.getId())
                .location("Remote")
                .status("ACTIVE")
                .externalApplyUrl("javascript:alert(document.cookie)")
                .build());

        mockMvc.perform(get("/api/jobs/{id}/details", maliciousJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.externalApplyUrl").doesNotExist());
    }

    @Test
    @DisplayName("Rule-based related jobs in the same department should be returned")
    void testRuleBasedRelatedJobs_Returned() throws Exception {
        JobPosting relatedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Site Reliability Engineer")
                .company("Stripe Technologies")
                .companyId(verifiedCompany.getId())
                .location("Hyderabad")
                .employmentType("Full-time")
                .department("Infrastructure")
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .publishedAt(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/jobs/{id}/details", publicActiveJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.relatedJobs", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.relatedJobs[0].title").value("Senior Site Reliability Engineer"));
    }
}
