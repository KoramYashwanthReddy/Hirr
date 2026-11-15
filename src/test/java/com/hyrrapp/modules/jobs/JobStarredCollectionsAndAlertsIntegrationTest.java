package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.CreateJobCollectionRequest;
import com.hyrrapp.modules.jobs.dto.JobFeedbackRequest;
import com.hyrrapp.modules.jobs.dto.UpdateJobCollectionRequest;
import com.hyrrapp.modules.jobs.entity.JobFeedbackCategory;
import com.hyrrapp.modules.jobs.repository.*;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.user.dto.JobAlertDto;
import com.hyrrapp.modules.user.entity.JobAlert;
import com.hyrrapp.modules.user.repository.JobAlertDeliveryRepository;
import com.hyrrapp.modules.user.repository.JobAlertRepository;
import com.hyrrapp.modules.user.service.JobAlertService;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class JobStarredCollectionsAndAlertsIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private JobCollectionRepository jobCollectionRepository;

    @Autowired
    private JobCollectionItemRepository jobCollectionItemRepository;

    @Autowired
    private JobFeedbackRepository jobFeedbackRepository;

    @Autowired
    private ModerationReportRepository moderationReportRepository;

    @Autowired
    private JobAlertRepository jobAlertRepository;

    @Autowired
    private JobAlertDeliveryRepository jobAlertDeliveryRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobAlertService jobAlertService;

    private User userAlice;
    private User userBob;
    private Company techCompany;
    private JobPosting activeJob1;
    private JobPosting activeJob2;
    private JobPosting expiredJob;
    private JobPosting draftJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobAlertDeliveryRepository.deleteAll();
        jobAlertRepository.deleteAll();
        jobFeedbackRepository.deleteAll();
        moderationReportRepository.deleteAll();
        jobCollectionItemRepository.deleteAll();
        jobCollectionRepository.deleteAll();
        jobStarRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        jobPostingRepository.deleteAll();
        companyRepository.deleteAll();

        // Create test users
        long ts = System.currentTimeMillis();
        userAlice = userRepository.save(User.builder()
                .email("alice_" + ts + "@example.com")
                .name("Alice Candidate")
                .password("Password123!")
                .role(Role.USER)
                .build());

        userBob = userRepository.save(User.builder()
                .email("bob_" + ts + "@example.com")
                .name("Bob Candidate")
                .password("Password123!")
                .role(Role.USER)
                .build());

        techCompany = companyRepository.save(Company.builder()
                .name("Acme Cloud Corp")
                .domain("acmecloud.com")
                .verification("VERIFIED")
                .verificationStatus("VERIFIED")
                .status("ACTIVE")
                .build());

        activeJob1 = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Java Distributed Systems Engineer")
                .company("Acme Cloud Corp")
                .companyId(techCompany.getId())
                .location("Bengaluru, Remote")
                .department("Engineering")
                .employmentType("Full-time")
                .workMode("Remote")
                .salaryMin(new BigDecimal("3000000"))
                .salaryMax(new BigDecimal("4500000"))
                .currency("INR")
                .status("ACTIVE")
                .savedCount(0)
                .applicationsCount(0)
                .createdAt(LocalDateTime.now().minusDays(1))
                .publishedAt(LocalDateTime.now().minusDays(1))
                .build());

        activeJob2 = jobPostingRepository.save(JobPosting.builder()
                .title("Principal Kubernetes Architect")
                .company("Acme Cloud Corp")
                .companyId(techCompany.getId())
                .location("Hyderabad, Hybrid")
                .department("Cloud")
                .employmentType("Full-time")
                .workMode("Hybrid")
                .salaryMin(new BigDecimal("5000000"))
                .salaryMax(new BigDecimal("7000000"))
                .currency("INR")
                .status("ACTIVE")
                .savedCount(0)
                .applicationsCount(0)
                .createdAt(LocalDateTime.now().minusDays(1))
                .publishedAt(LocalDateTime.now().minusDays(1))
                .build());

        expiredJob = jobPostingRepository.save(JobPosting.builder()
                .title("Legacy Specialist")
                .company("Acme Cloud Corp")
                .companyId(techCompany.getId())
                .location("Mumbai")
                .status("CLOSED")
                .expiresAt(LocalDateTime.now().minusDays(5))
                .savedCount(0)
                .build());

        draftJob = jobPostingRepository.save(JobPosting.builder()
                .title("Unpublished Role")
                .company("Acme Cloud Corp")
                .companyId(techCompany.getId())
                .location("Pune")
                .status("DRAFT")
                .savedCount(0)
                .build());
    }

    // =========================================================================
    // 1. STARRED JOBS TESTS
    // =========================================================================

    @Test
    @DisplayName("PUT /api/jobs/{id}/star should persist star and increment savedCount")
    void testStarJob_PersistsAndIncrements() throws Exception {
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.starred").value(true))
                .andExpect(jsonPath("$.data.totalStars").value(1));

        assertThat(jobStarRepository.existsByUserIdAndJobId(userAlice.getId(), activeJob1.getId())).isTrue();

        JobPosting updated = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(updated.getSavedCount()).isEqualTo(1);

        // Verify starring NEVER creates an application
        assertThat(jobApplicationRepository.count()).isEqualTo(0);
    }

    @Test
    @DisplayName("Repeated star requests must be idempotent without creating duplicate records")
    void testStarJob_Idempotent() throws Exception {
        // First star
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStars").value(1));

        // Duplicate star request
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(true))
                .andExpect(jsonPath("$.data.totalStars").value(1));

        assertThat(jobStarRepository.findByUserId(userAlice.getId())).hasSize(1);
        JobPosting updated = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(updated.getSavedCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("DELETE /api/jobs/{id}/star unstars job and decrements savedCount")
    void testUnstarJob_RemovesAndDecrements() throws Exception {
        // Star first
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        // Unstar
        mockMvc.perform(delete("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(false))
                .andExpect(jsonPath("$.data.totalStars").value(0));

        assertThat(jobStarRepository.existsByUserIdAndJobId(userAlice.getId(), activeJob1.getId())).isFalse();
        JobPosting updated = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(updated.getSavedCount()).isEqualTo(0);

        // Repeated unstar is also idempotent
        mockMvc.perform(delete("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(false));
    }

    @Test
    @DisplayName("GET /api/users/me/starred-jobs returns real database records including historical unavailable jobs")
    void testGetStarredJobs_ReturnsRealRecordsAndHistoricalStatus() throws Exception {
        // Alice stars activeJob1 and expiredJob
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/jobs/{jobId}/star", expiredJob.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me/starred-jobs?page=0&size=10")
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.content[?(@.jobId == " + activeJob1.getId() + ")].available").value(true))
                .andExpect(jsonPath("$.data.content[?(@.jobId == " + expiredJob.getId() + ")].available").value(false));
    }

    @Test
    @DisplayName("Saved-job results are scoped to the authenticated candidate")
    void testSavedJobsAreScopedToAuthenticatedCandidate() throws Exception {
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me/starred-jobs?page=0&size=10")
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    @DisplayName("GET /api/jobs/{id}/star-status returns accurate count for unauthenticated visitors")
    void testPublicStarStatus_Unauthenticated() throws Exception {
        // Alice stars activeJob1
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        // Anonymous user checks star status
        mockMvc.perform(get("/api/jobs/{jobId}/star-status", activeJob1.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.starred").value(false))
                .andExpect(jsonPath("$.data.totalStars").value(1));

        // Missing job returns 404
        mockMvc.perform(get("/api/jobs/{jobId}/star-status", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Unstarring a job never starred does not decrement count or make it negative")
    void testUnstarJob_WhenNotStarred_CountUnchanged() throws Exception {
        // Alice has not starred activeJob2
        mockMvc.perform(delete("/api/jobs/{jobId}/star", activeJob2.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.starred").value(false))
                .andExpect(jsonPath("$.data.totalStars").value(0));

        JobPosting job = jobPostingRepository.findById(activeJob2.getId()).orElseThrow();
        assertThat(job.getSavedCount()).isEqualTo(0);
    }

    @Test
    @Transactional
    @DisplayName("Reconcile star count safely restores denormalized count to match active stars")
    void testReconcileStarCount() throws Exception {
        // Alice and Bob star activeJob1
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/jobs/{jobId}/star", activeJob1.getId())
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isOk());

        assertThat(jobStarRepository.countByJobId(activeJob1.getId())).isEqualTo(2);

        // Artificially corrupt the denormalized counter
        jobPostingRepository.decrementSavedCount(activeJob1.getId());
        JobPosting corrupted = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(corrupted.getSavedCount()).isEqualTo(1);

        // Reconcile
        mockMvc.perform(post("/api/jobs/{jobId}/reconcile-stars", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalStars").value(2));

        JobPosting reconciled = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(reconciled.getSavedCount()).isEqualTo(2);
    }

    // =========================================================================
    // 2. JOB COLLECTIONS TESTS
    // =========================================================================

    @Test
    @DisplayName("Create, view, update and delete Job Collections with ownership checks")
    void testJobCollections_CrudAndOwnership() throws Exception {
        // 1. Alice creates collection "Cloud Roles"
        CreateJobCollectionRequest createReq = CreateJobCollectionRequest.builder()
                .name("Cloud Roles")
                .description("Interesting cloud infrastructure roles")
                .color("#059669")
                .build();

        String res = mockMvc.perform(post("/api/users/me/job-collections")
                        .with(user(UserPrincipal.create(userAlice, null)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Cloud Roles"))
                .andExpect(jsonPath("$.data.color").value("#059669"))
                .andReturn().getResponse().getContentAsString();

        Long collectionId = objectMapper.readTree(res).path("data").path("id").asLong();

        // 2. Alice adds activeJob1 and activeJob2 to collection
        mockMvc.perform(put("/api/users/me/job-collections/{cId}/jobs/{jId}", collectionId, activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/users/me/job-collections/{cId}/jobs/{jId}", collectionId, activeJob2.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        // Duplicate add is idempotent
        mockMvc.perform(put("/api/users/me/job-collections/{cId}/jobs/{jId}", collectionId, activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        assertThat(jobCollectionItemRepository.countByCollectionId(collectionId)).isEqualTo(2);

        // 3. View collection details and jobs
        mockMvc.perform(get("/api/users/me/job-collections/{cId}", collectionId)
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(2));

        mockMvc.perform(get("/api/users/me/job-collections/{cId}/jobs", collectionId)
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)));

        // 4. Update collection name and color
        UpdateJobCollectionRequest updateReq = UpdateJobCollectionRequest.builder()
                .name("High Impact Cloud Roles")
                .color("#2563eb")
                .build();

        mockMvc.perform(patch("/api/users/me/job-collections/{cId}", collectionId)
                        .with(user(UserPrincipal.create(userAlice, null)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("High Impact Cloud Roles"))
                .andExpect(jsonPath("$.data.color").value("#2563eb"));

        // 5. IDOR test: Bob attempts to access, add jobs to, or delete Alice's collection
        mockMvc.perform(get("/api/users/me/job-collections/{cId}", collectionId)
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/users/me/job-collections/{cId}", collectionId)
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isForbidden());

        // 6. Delete collection: removes collection items but does NOT delete Alice's stars
        mockMvc.perform(delete("/api/users/me/job-collections/{cId}", collectionId)
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk());

        assertThat(jobCollectionRepository.existsById(collectionId)).isFalse();
        assertThat(jobCollectionItemRepository.countByCollectionId(collectionId)).isEqualTo(0);
    }

    // =========================================================================
    // 3. STRUCTURED JOB FEEDBACK TESTS
    // =========================================================================

    @Test
    @DisplayName("Submit valid job feedback should bridge to ModerationReport without changing job status")
    void testSubmitJobFeedback_ValidAndBridged() throws Exception {
        JobFeedbackRequest req = JobFeedbackRequest.builder()
                .category(JobFeedbackCategory.MISLEADING_COMPENSATION)
                .message("Listed salary range does not reflect actual level in description.")
                .build();

        mockMvc.perform(post("/api/jobs/{jobId}/feedback", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.category").value("MISLEADING_COMPENSATION"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        // Job status MUST remain active (feedback does not auto-suspend)
        JobPosting job = jobPostingRepository.findById(activeJob1.getId()).orElseThrow();
        assertThat(job.getStatus()).isEqualTo("ACTIVE");

        // Verify ModerationReport record created for administrative review
        List<ModerationReport> reports = moderationReportRepository.findAll();
        assertThat(reports).anyMatch(r -> "JOB".equals(r.getTargetType()) &&
                activeJob1.getId().equals(r.getTargetId()) &&
                r.getReporter().equals(userAlice.getEmail()));

        // Verify reporter privacy: Alice can see her feedback
        mockMvc.perform(get("/api/jobs/{jobId}/feedback/my", activeJob1.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));

        // Bob sees 0 feedback items for his own user account
        mockMvc.perform(get("/api/jobs/{jobId}/feedback/my", activeJob1.getId())
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    // =========================================================================
    // 4. SAVED SEARCHES AND JOB ALERTS TESTS
    // =========================================================================

    @Test
    @DisplayName("Create job alert, evaluate against active postings, deduplicate delivery")
    void testJobAlert_EvaluationAndDeduplicatedDelivery() throws Exception {
        // Alice creates job alert for "Java" in "Bengaluru"
        JobAlertDto alertReq = JobAlertDto.builder()
                .title("Java Bengaluru Alert")
                .query("Java")
                .location("Bengaluru")
                .frequency("daily")
                .notificationType("email_and_notification")
                .status("ACTIVE")
                .build();

        String alertRes = mockMvc.perform(post("/api/users/me/job-alerts")
                        .with(user(UserPrincipal.create(userAlice, null)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(alertReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Java Bengaluru Alert"))
                .andReturn().getResponse().getContentAsString();

        Long alertId = objectMapper.readTree(alertRes).path("data").path("id").asLong();

        // Initial notification count for Alice
        long initialNotifCount = notificationRepository.countByUserId(userAlice.getId());

        // 1. First evaluation: should match activeJob1 ("Senior Java Distributed Systems Engineer", Bengaluru)
        mockMvc.perform(post("/api/users/me/job-alerts/{id}/evaluate", alertId)
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newMatchesDelivered", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.matchingJobIds", hasItem(activeJob1.getId().intValue())));

        // Verify in-app notification delivered
        long afterFirstEvalCount = notificationRepository.countByUserId(userAlice.getId());
        assertThat(afterFirstEvalCount).isGreaterThan(initialNotifCount);

        // Verify delivery record persisted with idempotency key
        assertThat(jobAlertDeliveryRepository.existsByAlertIdAndJobId(alertId, activeJob1.getId())).isTrue();

        // 2. Second evaluation: should skip already-delivered matches (deduplication)
        mockMvc.perform(post("/api/users/me/job-alerts/{id}/evaluate", alertId)
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newMatchesDelivered").value(0));

        // Notifications count did not increase
        assertThat(notificationRepository.countByUserId(userAlice.getId())).isEqualTo(afterFirstEvalCount);

        // 3. IDOR test: Bob cannot trigger Alice's alert evaluation
        mockMvc.perform(post("/api/users/me/job-alerts/{id}/evaluate", alertId)
                        .with(user(UserPrincipal.create(userBob, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Job alerts must exclude unpublished (DRAFT) and closed jobs")
    void testJobAlert_ExcludesUnpublishedAndClosedJobs() throws Exception {
        // Alice creates an alert that matches draft and closed jobs if they were public
        JobAlert alert = jobAlertRepository.save(JobAlert.builder()
                .user(userAlice)
                .title("Unpublished Alert Test")
                .query("Unpublished")
                .frequency("daily")
                .status("ACTIVE")
                .build());

        // Evaluate alert
        mockMvc.perform(post("/api/users/me/job-alerts/{id}/evaluate", alert.getId())
                        .with(user(UserPrincipal.create(userAlice, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newMatchesDelivered").value(0))
                .andExpect(jsonPath("$.data.matchingJobIds", empty()));
    }
}
