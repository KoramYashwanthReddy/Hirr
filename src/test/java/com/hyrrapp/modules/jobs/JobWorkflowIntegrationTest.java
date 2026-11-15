package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.entity.JobStar;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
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
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 35: Save, Skip, Apply & Job Navigation Workflow Integration Tests.
 * Validates complete end-to-end user journeys (Journeys A-E), idempotency,
 * candidate ownership boundaries, cross-surface consistency, and security controls.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class JobWorkflowIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSavedJobRepository userSavedJobRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private ObjectMapper objectMapper;

    private User candidateA;
    private User candidateB;
    private Company testCompany;
    private JobPosting testJob1;
    private JobPosting testJob2;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Candidate A
        candidateA = userRepository.findByEmail("candidate.a@workflow.test").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("candidate.a@workflow.test")
                        .password("hashedPassword123")
                        .firstName("Alice")
                        .lastName("Candidate")
                        .role(Role.USER)
                        .active(true)
                        .build()));

        // 2. Candidate B
        candidateB = userRepository.findByEmail("candidate.b@workflow.test").orElseGet(() ->
                userRepository.save(User.builder()
                        .email("candidate.b@workflow.test")
                        .password("hashedPassword123")
                        .firstName("Bob")
                        .lastName("Candidate")
                        .role(Role.USER)
                        .active(true)
                        .build()));

        // 3. Test Company
        testCompany = companyRepository.save(Company.builder()
                .name("Workflow Tech Solutions")
                .domain("workflowtech.test")
                .industry("Software Engineering")
                .website("https://workflowtech.test")
                .verification("VERIFIED")
                .verificationStatus("VERIFIED")
                .build());

        // 4. Test Job 1 (Active, discoverable)
        testJob1 = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompany.getId())
                .title("Senior Cloud Architect")
                .description("Design high-concurrency cloud infrastructure and workflows.")
                .location("Bengaluru, India")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .salaryMin(java.math.BigDecimal.valueOf(3000000))
                .salaryMax(java.math.BigDecimal.valueOf(4500000))
                .isSalaryDisclosed(true)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .savedCount(0)
                .applicationsCount(0)
                .createdAt(LocalDateTime.now().minusDays(2))
                .publishedAt(LocalDateTime.now().minusDays(2))
                .build());

        // 5. Test Job 2 (Active, discoverable)
        testJob2 = jobPostingRepository.save(JobPosting.builder()
                .companyId(testCompany.getId())
                .title("Staff Backend Engineer")
                .description("Build microservices, messaging, and search integration.")
                .location("Hyderabad, India")
                .workMode("Remote")
                .employmentType("Full-time")
                .salaryMin(java.math.BigDecimal.valueOf(2800000))
                .salaryMax(java.math.BigDecimal.valueOf(4200000))
                .isSalaryDisclosed(true)
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .savedCount(0)
                .applicationsCount(0)
                .createdAt(LocalDateTime.now().minusDays(1))
                .publishedAt(LocalDateTime.now().minusDays(1))
                .build());
    }

    // =========================================================================
    // JOURNEY A: SAVE / UNSAVE & IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("Journey A1: Candidate saves job, verifies savedCount increment and presence in saved jobs")
    @WithMockUser(username = "candidate.a@workflow.test", roles = {"USER"})
    void testSaveJobAndVerifyPersistence() throws Exception {
        // Save Job 1
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(true));

        // Verify UserSavedJob and JobStar persistence
        assertTrue(userSavedJobRepository.existsByUserIdAndJobId(candidateA.getId(), testJob1.getId()));
        assertTrue(jobStarRepository.existsByUserIdAndJobId(candidateA.getId(), testJob1.getId()));

        // Verify Saved Count incremented
        JobPosting updated = jobPostingRepository.findById(testJob1.getId()).orElseThrow();
        assertEquals(1, updated.getSavedCount());

        // Fetch Saved Jobs
        mockMvc.perform(get("/api/v1/jobs/saved"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].id").value(testJob1.getId()))
                .andExpect(jsonPath("$.data.content[0].isSaved").value(true));
    }

    @Test
    @DisplayName("Journey A2: Duplicate save is idempotent and does not double-count")
    @WithMockUser(username = "candidate.a@workflow.test", roles = {"USER"})
    void testDuplicateSaveIdempotency() throws Exception {
        // First save
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().isOk());

        // Second save (idempotent)
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        JobPosting updated = jobPostingRepository.findById(testJob1.getId()).orElseThrow();
        assertEquals(1, updated.getSavedCount(), "Saved count must remain 1 after duplicate save");
    }

    @Test
    @DisplayName("Journey A3: Unsave job decrements savedCount and removes from saved list")
    @WithMockUser(username = "candidate.a@workflow.test", roles = {"USER"})
    void testUnsaveJob() throws Exception {
        // Save first
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().isOk());

        // Then unsave
        mockMvc.perform(delete("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value(true));

        // Verify removal
        assertFalse(userSavedJobRepository.existsByUserIdAndJobId(candidateA.getId(), testJob1.getId()));
        assertFalse(jobStarRepository.existsByUserIdAndJobId(candidateA.getId(), testJob1.getId()));

        JobPosting updated = jobPostingRepository.findById(testJob1.getId()).orElseThrow();
        assertEquals(0, updated.getSavedCount());

        // Saved jobs endpoint now empty for Job 1
        mockMvc.perform(get("/api/v1/jobs/saved"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", not(hasItem(hasEntry("id", testJob1.getId().intValue())))));
    }

    // =========================================================================
    // JOURNEY B: CANDIDATE OWNERSHIP BOUNDARIES (TENANT ISOLATION)
    // =========================================================================

    @Test
    @DisplayName("Journey B1: Candidate B cannot see Candidate A's saved jobs")
    void testCandidateOwnershipIsolation() throws Exception {
        // Candidate A saves Job 1
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId())
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("candidate.a@workflow.test").roles("USER")))
                .andExpect(status().isOk());

        // Candidate B checks saved jobs -> must NOT contain Job 1
        mockMvc.perform(get("/api/v1/jobs/saved")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("candidate.b@workflow.test").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));

        // Candidate B attempts to unsave Job 1 -> returns unsaved=false and Candidate A's save is untouched
        mockMvc.perform(delete("/api/v1/jobs/{id}/save", testJob1.getId())
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("candidate.b@workflow.test").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(false));

        assertTrue(userSavedJobRepository.existsByUserIdAndJobId(candidateA.getId(), testJob1.getId()),
                "Candidate A's saved job must remain intact");
    }

    // =========================================================================
    // JOURNEY C: SKIP / DISMISSAL WORKFLOW & RESTORE
    // =========================================================================

    @Test
    @DisplayName("Journey C1: Candidate dismisses job and undos dismissal without altering job data")
    @WithMockUser(username = "candidate.a@workflow.test", roles = {"USER"})
    void testDismissAndUndoDismissJob() throws Exception {
        // Dismiss Job 1
        mockMvc.perform(post("/api/v1/jobs/{id}/dismiss", testJob1.getId())
                .param("reason", "Not interested in hybrid roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Job posting is still active and exists in database
        JobPosting jobStillPresent = jobPostingRepository.findById(testJob1.getId()).orElseThrow();
        assertEquals("ACTIVE", jobStillPresent.getStatus());

        // Undo dismissal
        mockMvc.perform(post("/api/v1/jobs/{id}/undo-dismiss", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // JOURNEY D: APPLICATION WORKFLOW & SEARCH-TO-DETAIL STATUS CONTINUITY
    // =========================================================================

    @Test
    @DisplayName("Journey D1: Submitting application reflects hasApplied=true in search and job detail")
    @WithMockUser(username = "candidate.a@workflow.test", roles = {"USER"})
    void testApplicationSubmissionAndCrossSurfaceReflection() throws Exception {
        // Before application: search returns hasApplied = false
        mockMvc.perform(get("/api/v1/jobs/search").param("q", "Cloud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + testJob1.getId() + ")].hasApplied").value(hasItem(false)));

        // Before application: details return hasApplied = false, canApply = true
        mockMvc.perform(get("/api/v1/jobs/{id}", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasApplied").value(false))
                .andExpect(jsonPath("$.data.canApply").value(true));

        // Candidate A submits application
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateA)
                .jobId(testJob1.getId())
                .jobTitle(testJob1.getTitle())
                .companyName(testCompany.getName())
                .companyId(testCompany.getId())
                .status(com.hyrrapp.modules.application.entity.ApplicationStatus.APPLIED)
                .createdAt(LocalDateTime.now())
                .build());

        // Verify Application created
        assertTrue(jobApplicationRepository.existsByJobIdAndUserId(testJob1.getId(), candidateA.getId()));

        // After application: Candidate A searches jobs -> hasApplied MUST BE TRUE
        mockMvc.perform(get("/api/v1/jobs/search").param("q", "Cloud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + testJob1.getId() + ")].hasApplied").value(hasItem(true)));

        // After application: Candidate A views job details -> hasApplied = true, canApply = false, applicationStatus = "APPLIED"
        mockMvc.perform(get("/api/v1/jobs/{id}", testJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasApplied").value(true))
                .andExpect(jsonPath("$.data.canApply").value(false))
                .andExpect(jsonPath("$.data.applicationStatus").value("APPLIED"));

        // Duplicate application guard: existsByJobIdAndUserId is true
        assertTrue(jobApplicationRepository.existsByJobIdAndUserId(testJob1.getId(), candidateA.getId()));

        // Candidate B searches -> hasApplied MUST BE FALSE for Candidate B
        mockMvc.perform(get("/api/v1/jobs/search").param("q", "Cloud")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("candidate.b@workflow.test").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + testJob1.getId() + ")].hasApplied").value(hasItem(false)));

        // Unauthenticated search -> hasApplied MUST BE FALSE
        mockMvc.perform(get("/api/v1/jobs/search").param("q", "Cloud")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[?(@.id == " + testJob1.getId() + ")].hasApplied").value(hasItem(false)));
    }

    // =========================================================================
    // JOURNEY E: UNAUTHENTICATED ACCESS AND SECURITY ENFORCEMENT
    // =========================================================================

    @Test
    @DisplayName("Journey E1: Unauthenticated user cannot save, view saved jobs, or dismiss jobs")
    void testUnauthenticatedAccessRejected() throws Exception {
        // Save job requires auth
        mockMvc.perform(post("/api/v1/jobs/{id}/save", testJob1.getId()))
                .andExpect(status().is4xxClientError());

        // Saved jobs requires auth
        mockMvc.perform(get("/api/v1/jobs/saved"))
                .andExpect(status().is4xxClientError());

        // Dismiss job requires auth
        mockMvc.perform(post("/api/v1/jobs/{id}/dismiss", testJob1.getId()))
                .andExpect(status().is4xxClientError());
    }
}
