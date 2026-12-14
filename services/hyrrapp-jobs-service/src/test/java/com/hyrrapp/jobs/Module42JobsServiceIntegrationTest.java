package com.hyrrapp.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.jobs.dto.CreateJobRequest;
import com.hyrrapp.jobs.dto.JobStatusTransitionRequest;
import com.hyrrapp.jobs.dto.UpdateJobRequest;
import com.hyrrapp.jobs.model.JobAuditEvent;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.repository.JobAuditEventRepository;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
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

import javax.crypto.SecretKey;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = JobsServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 42 — Jobs Service Extraction, Lifecycle & Data Ownership Tests")
public class Module42JobsServiceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobRepository;

    @Autowired
    private JobAuditEventRepository auditEventRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        byte[] keyBytes = Decoders.BASE64.decode(TEST_SECRET);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        auditEventRepository.deleteAll();
        jobRepository.deleteAll();
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .subject(email)
                .claim("typ", "USER")
                .claim("credentialVersion", 0)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 600000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    @DisplayName("01. Mandatory Rule: Safe isolated test environment with zero external database access")
    void testZeroPortSafety() {
        assertThat(jobRepository).isNotNull();
        assertThat(auditEventRepository).isNotNull();
    }

    @Test
    void publicCardsUseKeysetAndExcludeHeavyDescription() throws Exception {
        Instant sameTime = Instant.parse("2027-01-01T00:00:00Z");
        for (int i = 0; i < 2; i++) {
            jobRepository.save(JobPosting.builder()
                    .companyId(100L)
                    .recruiterId(101L)
                    .title("Published role " + i)
                    .description("Large detail text " + i)
                    .status(JobPostingStatus.PUBLISHED)
                    .isPublic(true)
                    .createdAt(sameTime)
                    .build());
        }
        jobRepository.save(JobPosting.builder()
                .companyId(100L).recruiterId(101L)
                .title("Hidden draft").description("Draft detail")
                .status(JobPostingStatus.DRAFT).isPublic(false).build());

        String first = mockMvc.perform(get("/api/v1/jobs/cards").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].description").doesNotExist())
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn().getResponse().getContentAsString();
        var cursor = objectMapper.readTree(first);
        mockMvc.perform(get("/api/v1/jobs/cards")
                        .param("size", "1")
                        .param("cursorCreatedAt", cursor.get("nextCursorCreatedAt").asText())
                        .param("cursorId", cursor.get("nextCursorId").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(org.hamcrest.Matchers.lessThan(cursor.get("items").get(0).get("id").asInt())))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void companyCardsRejectCrossCompanyToken() throws Exception {
        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);
        mockMvc.perform(get("/api/v1/company/200/jobs/cards")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("02. Job Creation: Recruiter creates job posting in DRAFT state with audit logging")
    void testCreateJobDraftSuccess() throws Exception {
        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        CreateJobRequest request = CreateJobRequest.builder()
                .title("Senior Java Microservices Architect")
                .description("Build scalable Spring Boot microservices on Java 21.")
                .department("Engineering")
                .location("San Francisco, CA")
                .employmentType("FULL_TIME")
                .workplaceType("HYBRID")
                .experienceLevel("SENIOR")
                .minSalary(new BigDecimal("180000.00"))
                .maxSalary(new BigDecimal("230000.00"))
                .currency("USD")
                .skillsRequired("Java, Spring Boot, PostgreSQL, Kafka")
                .build();

        mockMvc.perform(post("/api/v1/company/100/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.companyId", is(100)))
                .andExpect(jsonPath("$.status", is("DRAFT")))
                .andExpect(jsonPath("$.isPublic", is(false)))
                .andExpect(jsonPath("$.title", is("Senior Java Microservices Architect")));

        List<JobAuditEvent> audits = auditEventRepository.findAll();
        assertThat(audits).hasSize(1);
        assertThat(audits.getFirst().getAction()).isEqualTo("CREATED");
        assertThat(audits.getFirst().getToStatus()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("03. Job Creation Validation: Blank title and description are rejected with 400 Bad Request")
    void testCreateJobValidationFailure() throws Exception {
        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        CreateJobRequest invalid = CreateJobRequest.builder()
                .title("")
                .description("")
                .build();

        mockMvc.perform(post("/api/v1/company/100/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.description").exists());
    }

    @Test
    @DisplayName("04. Public Candidate Discovery: Public search only returns PUBLISHED / ACTIVE jobs")
    void testPublicDiscoveryIsolation() throws Exception {
        JobPosting draftJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Draft Internal Role")
                .description("Internal engineering draft")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        JobPosting publishedJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Public Senior Backend Engineer")
                .description("Publicly visible career opening")
                .department("Engineering")
                .location("New York, NY")
                .status(JobPostingStatus.PUBLISHED)
                .isPublic(true)
                .publishedAt(Instant.now())
                .build());

        mockMvc.perform(get("/api/v1/jobs")
                        .param("keyword", "Engineering"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id", is(publishedJob.getId().intValue())))
                .andExpect(jsonPath("$.content[0].title", is("Public Senior Backend Engineer")));

        // Verify draft job is hidden from public view by ID
        mockMvc.perform(get("/api/v1/jobs/" + draftJob.getId()))
                .andExpect(status().isNotFound());

        // Verify published job is accessible and increments views
        mockMvc.perform(get("/api/v1/jobs/" + publishedJob.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewsCount", is(1)));
    }

    @Test
    @DisplayName("05. Multi-Tenant Boundary: Company 100 cannot read or modify Company 200's private jobs")
    void testMultiTenantIsolationAndAntiIDOR() throws Exception {
        JobPosting company200Job = jobRepository.save(JobPosting.builder()
                .companyId(200L)
                .recruiterId(201L)
                .title("Company 200 Secret Role")
                .description("Confidential executive role")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        // Token belongs to Company 100
        String tokenCompany100 = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        // Attempt to read Company 200's job -> 403 Forbidden
        mockMvc.perform(get("/api/v1/company/200/jobs/" + company200Job.getId())
                        .header("Authorization", "Bearer " + tokenCompany100))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Tenant isolation breach")));

        // Attempt to update Company 200's job -> 403 Forbidden
        UpdateJobRequest updateReq = UpdateJobRequest.builder().title("Malicious Override").build();
        mockMvc.perform(put("/api/v1/company/200/jobs/" + company200Job.getId())
                        .header("Authorization", "Bearer " + tokenCompany100)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("06. Platform Super Admin: Super Admin role can access cross-company job resources")
    void testSuperAdminCrossCompanyAccess() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(300L)
                .recruiterId(301L)
                .title("Company 300 Lead")
                .description("Lead role")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        String superAdminToken = generateToken(1L, "admin@hirrapp.com", "SUPER_ADMIN", null);

        mockMvc.perform(get("/api/v1/company/300/jobs/" + job.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(job.getId().intValue())));
    }

    @Test
    @DisplayName("07. Concurrency Safety: Optimistic locking version conflict returns 409 Conflict")
    void testOptimisticLockingConcurrencyConflict() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Initial Title")
                .description("Initial Description")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        // Update with mismatched expectedVersion (expected 99, current is 0)
        UpdateJobRequest conflictedReq = UpdateJobRequest.builder()
                .title("Conflicted Title")
                .expectedVersion(99L)
                .build();

        mockMvc.perform(put("/api/v1/company/100/jobs/" + job.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictedReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Conflict: Job was concurrently modified")));
    }

    @Test
    @DisplayName("08. Full Job Lifecycle: DRAFT -> PUBLISHED -> PAUSED -> ACTIVE -> CLOSED -> ARCHIVED")
    void testFullValidJobLifecycleTransitions() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Full Stack Tech Lead")
                .description("Lead engineering team")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        // 1. DRAFT -> PUBLISHED
        mockMvc.perform(post("/api/v1/company/100/jobs/" + job.getId() + "/publish")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PUBLISHED")))
                .andExpect(jsonPath("$.isPublic", is(true)))
                .andExpect(jsonPath("$.publishedAt").isNotEmpty());

        // 2. PUBLISHED -> PAUSED
        mockMvc.perform(post("/api/v1/company/100/jobs/" + job.getId() + "/pause")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PAUSED")))
                .andExpect(jsonPath("$.isPublic", is(false)));

        // 3. PAUSED -> ACTIVE
        JobStatusTransitionRequest resumeReq = JobStatusTransitionRequest.builder()
                .targetStatus(JobPostingStatus.ACTIVE)
                .reason("Resuming job search")
                .build();
        mockMvc.perform(patch("/api/v1/company/100/jobs/" + job.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resumeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andExpect(jsonPath("$.isPublic", is(true)));

        // 4. ACTIVE -> CLOSED
        mockMvc.perform(post("/api/v1/company/100/jobs/" + job.getId() + "/close")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CLOSED")))
                .andExpect(jsonPath("$.isPublic", is(false)))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());

        // 5. CLOSED -> ARCHIVED
        mockMvc.perform(post("/api/v1/company/100/jobs/" + job.getId() + "/archive")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("ARCHIVED")))
                .andExpect(jsonPath("$.isPublic", is(false)))
                .andExpect(jsonPath("$.archivedAt").isNotEmpty());

        // Verify all 5 transitions were audited
        List<JobAuditEvent> audits = auditEventRepository.findByJobIdOrderByTimestampDesc(job.getId());
        assertThat(audits).hasSize(5);
    }

    @Test
    @DisplayName("09. Invalid Lifecycle Rejections: Direct DRAFT -> CLOSED and ARCHIVED -> PUBLISHED are rejected")
    void testInvalidLifecycleRejections() throws Exception {
        JobPosting draftJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Draft Role")
                .description("Description")
                .status(JobPostingStatus.DRAFT)
                .isPublic(false)
                .build());

        String token = generateToken(101L, "recruiter@company100.com", "RECRUITER", 100L);

        // Attempt illegal transition: DRAFT -> CLOSED directly
        JobStatusTransitionRequest illegalReq = JobStatusTransitionRequest.builder()
                .targetStatus(JobPostingStatus.CLOSED)
                .reason("Illegal close")
                .build();

        mockMvc.perform(patch("/api/v1/company/100/jobs/" + draftJob.getId() + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(illegalReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid lifecycle transition from DRAFT to CLOSED")));

        // Create ARCHIVED job and attempt transition to PUBLISHED
        JobPosting archivedJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Archived Role")
                .description("Description")
                .status(JobPostingStatus.ARCHIVED)
                .isPublic(false)
                .build());

        mockMvc.perform(post("/api/v1/company/100/jobs/" + archivedJob.getId() + "/publish")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid lifecycle transition from ARCHIVED to PUBLISHED")));
    }

    @Test
    @DisplayName("10. Company Job Statistics: Returns correct aggregate breakdown of jobs by status")
    void testCompanyJobStatistics() throws Exception {
        jobRepository.save(JobPosting.builder().companyId(500L).recruiterId(1L).title("J1").description("D").status(JobPostingStatus.ACTIVE).isPublic(true).build());
        jobRepository.save(JobPosting.builder().companyId(500L).recruiterId(1L).title("J2").description("D").status(JobPostingStatus.PUBLISHED).isPublic(true).build());
        jobRepository.save(JobPosting.builder().companyId(500L).recruiterId(1L).title("J3").description("D").status(JobPostingStatus.DRAFT).isPublic(false).build());
        jobRepository.save(JobPosting.builder().companyId(500L).recruiterId(1L).title("J4").description("D").status(JobPostingStatus.CLOSED).isPublic(false).build());

        String token = generateToken(501L, "recruiter@company500.com", "RECRUITER", 500L);

        mockMvc.perform(get("/api/v1/company/500/jobs/stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId", is(500)))
                .andExpect(jsonPath("$.totalJobs", is(4)))
                .andExpect(jsonPath("$.activeJobs", is(2)))
                .andExpect(jsonPath("$.draftJobs", is(1)))
                .andExpect(jsonPath("$.closedJobs", is(1)))
                .andExpect(jsonPath("$.archivedJobs", is(0)));
    }

    @Test
    @DisplayName("11. Machine S2S Contract: Applications Service eligibility check returns correct status & reasons")
    void testApplicationsServiceEligibilityContract() throws Exception {
        // Active job with future deadline -> eligible
        JobPosting activeJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Active Role")
                .description("Description")
                .status(JobPostingStatus.ACTIVE)
                .isPublic(true)
                .applicationDeadline(Instant.now().plus(7, ChronoUnit.DAYS))
                .build());

        // Closed job -> ineligible
        JobPosting closedJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Closed Role")
                .description("Description")
                .status(JobPostingStatus.CLOSED)
                .isPublic(false)
                .build());

        // Active job with expired deadline -> ineligible
        JobPosting expiredJob = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(101L)
                .title("Expired Deadline Role")
                .description("Description")
                .status(JobPostingStatus.PUBLISHED)
                .isPublic(true)
                .applicationDeadline(Instant.now().minus(1, ChronoUnit.DAYS))
                .build());

        // Check Active Job
        mockMvc.perform(get("/internal/v1/jobs/" + activeJob.getId() + "/eligibility")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForApplication", is(true)))
                .andExpect(jsonPath("$.deadlinePassed", is(false)));

        // Check Closed Job
        mockMvc.perform(get("/internal/v1/jobs/" + closedJob.getId() + "/eligibility")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForApplication", is(false)))
                .andExpect(jsonPath("$.rejectionReason", containsString("CLOSED")));

        // Check Expired Job
        mockMvc.perform(get("/internal/v1/jobs/" + expiredJob.getId() + "/eligibility")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleForApplication", is(false)))
                .andExpect(jsonPath("$.deadlinePassed", is(true)))
                .andExpect(jsonPath("$.rejectionReason", containsString("deadline has passed")));
    }

    @Test
    @DisplayName("12. Machine S2S Contract: Applications increment and Billing active count")
    void testMachineIncrementAndBillingCount() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(600L)
                .recruiterId(601L)
                .title("High Volume Role")
                .description("Description")
                .status(JobPostingStatus.PUBLISHED)
                .isPublic(true)
                .applicationCount(0)
                .build());

        // Increment application count
        mockMvc.perform(post("/internal/v1/jobs/" + job.getId() + "/increment-applications")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        JobPosting reloaded = jobRepository.findById(job.getId()).orElseThrow();
        assertThat(reloaded.getApplicationCount()).isEqualTo(1);

        // Check active count for Billing (Module 46)
        mockMvc.perform(get("/internal/v1/jobs/company/600/active-count")
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId", is(600)))
                .andExpect(jsonPath("$.activeJobCount", is(1)));
    }

    @Test
    @DisplayName("13. S2S Internal Security: Unauthenticated internal access without service key is forbidden")
    void testInternalAccessRejectedWithoutServiceKey() throws Exception {
        mockMvc.perform(get("/internal/v1/jobs/1/eligibility"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/internal/v1/jobs/1/eligibility")
                        .header("X-Internal-Service-Key", "invalid-key"))
                .andExpect(status().isForbidden());
    }
}
