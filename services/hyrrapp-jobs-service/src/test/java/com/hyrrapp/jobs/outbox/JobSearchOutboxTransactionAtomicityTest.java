package com.hyrrapp.jobs.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.common.search.outbox.SearchOutboxPayload;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import com.hyrrapp.jobs.JobsServiceApplication;
import com.hyrrapp.jobs.dto.CreateJobRequest;
import com.hyrrapp.jobs.dto.JobDto;
import com.hyrrapp.jobs.dto.UpdateJobRequest;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.repository.JobAuditEventRepository;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import com.hyrrapp.jobs.security.JobsPrincipal;
import com.hyrrapp.jobs.service.JobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = JobsServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 13: Job Search Outbox Transaction Atomicity & Change Capture Tests")
class JobSearchOutboxTransactionAtomicityTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private JobPostingRepository jobRepository;

    @Autowired
    private JobSearchOutboxEventRepository outboxRepository;

    @Autowired
    private JobAuditEventRepository auditRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private final Long TEST_COMPANY_ID = 1001L;
    private final Long TEST_USER_ID = 501L;
    private JobsPrincipal principal;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        auditRepository.deleteAll();
        jobRepository.deleteAll();

        principal = JobsPrincipal.builder()
                .userId(TEST_USER_ID)
                .email("recruiter@company1001.com")
                .role("RECRUITER")
                .companyId(TEST_COMPANY_ID)
                .build();
    }

    @Test
    @DisplayName("AC-05: Create job commits JobPosting and SearchOutboxEvent atomically with CREATED action")
    void testCreateJob_atomicCommit() throws Exception {
        CreateJobRequest request = CreateJobRequest.builder()
                .title("Lead Distributed Systems Engineer")
                .description("Build outbox pipelines and resilient search infrastructure")
                .department("Infrastructure")
                .location("Hyderabad, India")
                .employmentType("FULL_TIME")
                .workplaceType("HYBRID")
                .experienceLevel("LEAD")
                .minSalary(BigDecimal.valueOf(3500000))
                .maxSalary(BigDecimal.valueOf(5500000))
                .currency("INR")
                .skillsRequired("Java, Spring Boot, PostgreSQL, Kafka, OpenSearch")
                .publishImmediately(false)
                .build();

        JobDto created = jobService.createJob(TEST_COMPANY_ID, request, principal);

        // Verify business entity committed
        assertThat(created.getId()).isNotNull();
        assertThat(jobRepository.existsById(created.getId())).isTrue();

        // Verify outbox record committed in same transaction
        List<JobSearchOutboxEvent> outboxEvents = outboxRepository.findByTenantIdAndAggregateId(TEST_COMPANY_ID, created.getId());
        assertThat(outboxEvents).hasSize(1);

        JobSearchOutboxEvent event = outboxEvents.get(0);
        assertThat(event.getEventId()).isNotBlank();
        assertThat(event.getEventType()).isEqualTo("hirrapp.search.job.v1");
        assertThat(event.getSchemaVersion()).isEqualTo(1);
        assertThat(event.getAggregateType()).isEqualTo("JOB");
        assertThat(event.getAggregateId()).isEqualTo(created.getId());
        assertThat(event.getTenantId()).isEqualTo(TEST_COMPANY_ID);
        assertThat(event.getAction()).isEqualTo(SearchOutboxAction.CREATED);
        assertThat(event.getStatus()).isEqualTo(SearchOutboxStatus.PENDING);
        assertThat(event.getPublishedAt()).isNull();

        // AC-09: Verify payload minimization
        SearchOutboxPayload payload = objectMapper.readValue(event.getPayload(), SearchOutboxPayload.class);
        assertThat(payload.getTitle()).isEqualTo("Lead Distributed Systems Engineer");
        assertThat(payload.getStatus()).isEqualTo("DRAFT");
        assertThat(payload.getVisibility()).isEqualTo("COMPANY_INTERNAL");
        assertThat(payload.getSearchAttributes())
                .containsEntry("department", "Infrastructure")
                .containsEntry("location", "Hyderabad, India")
                .doesNotContainKey("password")
                .doesNotContainKey("secret");
    }

    @Test
    @DisplayName("AC-05 & AC-11: Publish and Update job record atomic STATUS_CHANGED and UPDATED outbox events")
    void testUpdateAndPublishJob_atomicEvents() {
        CreateJobRequest createReq = CreateJobRequest.builder()
                .title("Software Engineer")
                .description("Initial description")
                .department("Core Platform")
                .publishImmediately(false)
                .build();
        JobDto job = jobService.createJob(TEST_COMPANY_ID, createReq, principal);

        // 1. Update job
        UpdateJobRequest updateReq = UpdateJobRequest.builder()
                .title("Senior Software Engineer")
                .department("Core Architecture")
                .expectedVersion(job.getVersion())
                .build();
        JobDto updated = jobService.updateJob(TEST_COMPANY_ID, job.getId(), updateReq, principal);
        assertThat(updated.getTitle()).isEqualTo("Senior Software Engineer");

        // 2. Publish job
        Long currentVersion = jobRepository.findById(job.getId()).orElseThrow().getVersion();
        JobDto published = jobService.publishJob(TEST_COMPANY_ID, job.getId(), currentVersion, principal);
        assertThat(published.getStatus()).isEqualTo(JobPostingStatus.PUBLISHED);

        // 3. Archive job (tombstone)
        Long publishedVersion = jobRepository.findById(job.getId()).orElseThrow().getVersion();
        JobDto archived = jobService.archiveJob(TEST_COMPANY_ID, job.getId(), publishedVersion, principal);
        assertThat(archived.getStatus()).isEqualTo(JobPostingStatus.ARCHIVED);

        // Verify outbox sequence for this aggregate
        List<JobSearchOutboxEvent> events = outboxRepository.findByTenantIdAndAggregateId(TEST_COMPANY_ID, job.getId());
        assertThat(events).hasSize(4);

        assertThat(events.get(0).getAction()).isEqualTo(SearchOutboxAction.CREATED);
        assertThat(events.get(1).getAction()).isEqualTo(SearchOutboxAction.UPDATED);
        assertThat(events.get(2).getAction()).isEqualTo(SearchOutboxAction.STATUS_CHANGED);
        assertThat(events.get(3).getAction()).isEqualTo(SearchOutboxAction.DELETED);

        // All events must remain PENDING until Module 14 publishes them
        assertThat(events).allMatch(e -> e.getStatus() == SearchOutboxStatus.PENDING);
        assertThat(events).allMatch(e -> e.getPublishedAt() == null);
    }

    @Test
    @DisplayName("AC-06: Business transaction rollback leaves neither JobPosting nor SearchOutboxEvent committed")
    void testRollback_revertsBothJobAndOutbox() {
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> txTemplate.execute(status -> {
            CreateJobRequest request = CreateJobRequest.builder()
                    .title("Rollback Candidate Job")
                    .description("This transaction will be rolled back")
                    .department("QA")
                    .build();

            jobService.createJob(TEST_COMPANY_ID, request, principal);

            // Force intentional rollback
            throw new RuntimeException("Simulated business transaction failure");
        })).isInstanceOf(RuntimeException.class).hasMessageContaining("Simulated business transaction failure");

        // Assert zero records committed
        assertThat(jobRepository.count()).isZero();
        assertThat(outboxRepository.count()).isZero();
    }

    @Test
    @DisplayName("AC-08: Tenant identity is strictly derived from authoritative entity and rejects cross-tenant forgery")
    void testTenantIdentityIsolation() {
        CreateJobRequest request = CreateJobRequest.builder()
                .title("Tenant Scoped Position")
                .description("Verification of companyId scalar boundary")
                .department("Security")
                .build();

        JobDto created = jobService.createJob(TEST_COMPANY_ID, request, principal);

        JobSearchOutboxEvent event = outboxRepository.findByTenantIdAndAggregateId(TEST_COMPANY_ID, created.getId()).get(0);
        assertThat(event.getTenantId()).isEqualTo(TEST_COMPANY_ID);

        // Cross-tenant lookup returns empty
        List<JobSearchOutboxEvent> crossTenant = outboxRepository.findByTenantIdAndAggregateId(9999L, created.getId());
        assertThat(crossTenant).isEmpty();
    }

    @Test
    @DisplayName("AC-10: Event aggregateVersion preserves source optimistic locking version")
    void testAggregateVersionPreserved() {
        CreateJobRequest request = CreateJobRequest.builder()
                .title("Versioned Engineer")
                .description("Verifying version field propagation")
                .department("Platform")
                .build();

        JobDto created = jobService.createJob(TEST_COMPANY_ID, request, principal);

        JobPosting entity = jobRepository.findById(created.getId()).orElseThrow();
        JobSearchOutboxEvent event = outboxRepository.findByTenantIdAndAggregateId(TEST_COMPANY_ID, created.getId()).get(0);

        assertThat(event.getAggregateVersion()).isEqualTo(entity.getVersion());
    }
}

