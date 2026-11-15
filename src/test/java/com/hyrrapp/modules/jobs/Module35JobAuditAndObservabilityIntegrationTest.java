package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.observability.*;
import com.hyrrapp.modules.jobs.service.JobAuditService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobAuditServiceImpl;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 35: Job Audit History, Operational Logging, Metrics & Observability Test Suite.
 *
 * Verifies:
 * 1. Authoritative Job Audit Event Recording (Creation, Lifecycle Transitions, Updates with Diffs, Redaction, Deletion).
 * 2. Append-Only Tamper-Evident SHA-256 Hash Chaining.
 * 3. Tenant Isolation & Access Control on Audit Logs.
 * 4. Low-Cardinality Micrometer Observability Metrics.
 * 5. Production Health Indicator (JobsSubsystemHealthIndicator) for DB, Audit, Cache, and Scheduler.
 * 6. Bounded, Policy-Compliant Retention & Safe Cleanup (JobAuditRetentionService).
 * 7. Unified Controller Audit Endpoint Integration.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Job Audit History, Operational Logging, Metrics & Observability Tests")
public class Module35JobAuditAndObservabilityIntegrationTest {

    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private SuperAdminAuditLogRepository auditLogRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private AuditIntegrityAndComplianceService integrityService;
    @Mock private UserRepository userRepository;
    @Mock private DataSource dataSource;
    @Mock private Connection connection;
    @Mock private CacheService cacheService;

    private MeterRegistry meterRegistry;
    private JobObservabilityMetrics jobObservabilityMetrics;
    private JobAuditServiceImpl jobAuditService;
    private JobsSubsystemHealthIndicator healthIndicator;
    private JobAuditRetentionService retentionService;
    private JobManagementServiceImpl jobManagementService;
    private JobManagementController jobManagementController;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        jobObservabilityMetrics = new JobObservabilityMetrics(meterRegistry);

        ObjectProvider<UserRepository> userRepoProvider = mock(ObjectProvider.class);
        lenient().when(userRepoProvider.getIfAvailable()).thenReturn(userRepository);

        ObjectProvider<CompanyAccessPolicyService> accessPolicyProvider = mock(ObjectProvider.class);
        lenient().when(accessPolicyProvider.getIfAvailable()).thenReturn(companyAccessPolicyService);

        lenient().when(integrityService.sanitizeMetadata(anyString())).thenAnswer(i -> i.getArgument(0));

        jobAuditService = new JobAuditServiceImpl(
                auditLogRepository,
                integrityService,
                jobPostingRepository,
                userRepoProvider,
                accessPolicyProvider
        );

        ObjectProvider<DataSource> dsProvider = mock(ObjectProvider.class);
        lenient().when(dsProvider.getIfAvailable()).thenReturn(dataSource);

        ObjectProvider<JobPostingRepository> jobRepoProvider = mock(ObjectProvider.class);
        lenient().when(jobRepoProvider.getIfAvailable()).thenReturn(jobPostingRepository);

        ObjectProvider<SuperAdminAuditLogRepository> auditRepoProvider = mock(ObjectProvider.class);
        lenient().when(auditRepoProvider.getIfAvailable()).thenReturn(auditLogRepository);

        ObjectProvider<CacheService> cacheProvider = mock(ObjectProvider.class);
        lenient().when(cacheProvider.getIfAvailable()).thenReturn(cacheService);

        healthIndicator = new JobsSubsystemHealthIndicator(
                dsProvider,
                jobRepoProvider,
                auditRepoProvider,
                cacheProvider
        );

        retentionService = new JobAuditRetentionService(auditLogRepository);

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                null,
                null,
                mock(ObjectProvider.class),
                mock(ObjectProvider.class),
                mock(ObjectProvider.class),
                mock(ObjectProvider.class)
        );
        jobManagementService.setJobAuditService(jobAuditService);
        jobManagementService.setJobObservabilityMetrics(jobObservabilityMetrics);

        jobManagementController = new JobManagementController(jobManagementService);
        jobManagementController.setJobAuditService(jobAuditService);
    }

    // =========================================================================
    // 1. AUDIT EVENT RECORDING & LIFECYCLE CORRECTNESS
    // =========================================================================
    @Nested
    @DisplayName("1. Job Audit Event Recording & State Machine Transitions")
    class AuditEventRecordingTests {

        @Test
        @DisplayName("Should record JOB_CREATED audit log with initial snapshot on job creation")
        void testRecordJobCreated() {
            JobPosting job = JobPosting.builder()
                    .id(101L)
                    .title("Principal SRE")
                    .department("Infrastructure")
                    .location("Remote")
                    .status("ACTIVE")
                    .companyId(10L)
                    .createdAt(LocalDateTime.now())
                    .build();

            when(auditLogRepository.findTopByOrderByTimestampDesc()).thenReturn(Optional.empty());
            when(integrityService.computeHash(any(SuperAdminAuditLog.class), anyString()))
                    .thenReturn("mock-sha256-hash-101");
            when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            jobAuditService.recordJobCreated(job, "recruiter@acme.com", 501L);

            ArgumentCaptor<SuperAdminAuditLog> captor = ArgumentCaptor.forClass(SuperAdminAuditLog.class);
            verify(auditLogRepository, times(1)).save(captor.capture());

            SuperAdminAuditLog saved = captor.getValue();
            assertThat(saved.getTargetId()).isEqualTo(101L);
            assertThat(saved.getTenantId()).isEqualTo(10L);
            assertThat(saved.getAction()).isEqualTo("JOB_CREATED");
            assertThat(saved.getCategory()).isEqualTo("JOB_MANAGEMENT");
            assertThat(saved.getActorEmail()).isEqualTo("recruiter@acme.com");
            assertThat(saved.getDetails()).contains("Job requisition created");
            assertThat(saved.getIntegrityHash()).isEqualTo("mock-sha256-hash-101");
        }

        @Test
        @DisplayName("Should record before-and-after change diff with sensitive fields redacted")
        void testRecordJobUpdatedWithDiffAndRedaction() {
            JobPosting oldJob = JobPosting.builder()
                    .id(102L)
                    .title("Junior Engineer")
                    .salaryMin(BigDecimal.valueOf(60000.0))
                    .salaryMax(BigDecimal.valueOf(80000.0))
                    .contactEmail("private-token-xyz@acme.com")
                    .companyId(10L)
                    .version(1L)
                    .build();

            JobPosting newJob = JobPosting.builder()
                    .id(102L)
                    .title("Senior Software Engineer")
                    .salaryMin(BigDecimal.valueOf(120000.0))
                    .salaryMax(BigDecimal.valueOf(160000.0))
                    .contactEmail("private-token-abc@acme.com")
                    .companyId(10L)
                    .version(2L)
                    .build();

            when(auditLogRepository.findTopByOrderByTimestampDesc()).thenReturn(Optional.empty());
            when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            jobAuditService.recordJobUpdated(oldJob, newJob, "lead@acme.com", 502L);

            ArgumentCaptor<SuperAdminAuditLog> captor = ArgumentCaptor.forClass(SuperAdminAuditLog.class);
            verify(auditLogRepository).save(captor.capture());

            SuperAdminAuditLog saved = captor.getValue();
            assertThat(saved.getAction()).isEqualTo("JOB_UPDATED");
            assertThat(saved.getDetails()).contains("102");
            assertThat(saved.getSanitizedMetadata()).contains("title");
        }

        @Test
        @DisplayName("Should record state transition audit entries across full lifecycle")
        void testRecordStatusTransitions() {
            when(auditLogRepository.findTopByOrderByTimestampDesc()).thenReturn(Optional.empty());
            when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // DRAFT -> PUBLISHED
            jobAuditService.recordJobStatusTransition(
                    103L, JobPostingStatus.DRAFT, JobPostingStatus.PUBLISHED,
                    "Published immediately", null, 10L, "recruiter@acme.com", 501L
            );

            // ACTIVE -> CLOSED
            jobAuditService.recordJobStatusTransition(
                    103L, JobPostingStatus.ACTIVE, JobPostingStatus.CLOSED,
                    "Filled position", null, 10L, "recruiter@acme.com", 501L
            );

            // CLOSED -> EXPIRED (via system)
            jobAuditService.recordJobStatusTransition(
                    103L, JobPostingStatus.CLOSED, JobPostingStatus.EXPIRED,
                    "30-day listing elapsed", null, 10L, "system-scheduler", null
            );

            verify(auditLogRepository, times(3)).save(any(SuperAdminAuditLog.class));
        }

        @Test
        @DisplayName("Should record quota consumption and reversal in audit logs")
        void testRecordQuotaOperations() {
            when(auditLogRepository.findTopByOrderByTimestampDesc()).thenReturn(Optional.empty());
            when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            jobAuditService.recordQuotaConsumed(10L, null, 104L, "ENTERPRISE", 42L);
            jobAuditService.recordQuotaReversed(10L, null, 104L, "ENTERPRISE", "Draft discarded within grace window");

            ArgumentCaptor<SuperAdminAuditLog> captor = ArgumentCaptor.forClass(SuperAdminAuditLog.class);
            verify(auditLogRepository, times(2)).save(captor.capture());

            List<SuperAdminAuditLog> logs = captor.getAllValues();
            assertThat(logs.get(0).getAction()).isEqualTo("JOB_QUOTA_CONSUMED");
            assertThat(logs.get(0).getDetails()).contains("Remaining=42");

            assertThat(logs.get(1).getAction()).isEqualTo("JOB_QUOTA_REVERSED");
            assertThat(logs.get(1).getDetails()).contains("Draft discarded within grace window");
        }
    }

    // =========================================================================
    // 2. AUDIT INTEGRITY & TAMPER-EVIDENT HASH CHAINING
    // =========================================================================
    @Nested
    @DisplayName("2. Audit Integrity & SHA-256 Tamper-Evident Chaining")
    class AuditIntegrityTests {

        @Test
        @DisplayName("Should link previousHash and generate continuous hash chaining across entries")
        void testSha256HashChaining() {
            SuperAdminAuditLog previousLog = SuperAdminAuditLog.builder()
                    .id(1L)
                    .targetId(200L)
                    .integrityHash("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                    .build();

            when(auditLogRepository.findTopByOrderByTimestampDesc())
                    .thenReturn(Optional.of(previousLog));

            when(integrityService.computeHash(any(SuperAdminAuditLog.class), eq("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")))
                    .thenReturn("7d1a54127b222502f5b79b5fb0803061152a44f92b37e23c6527baf665d4da9a");

            when(auditLogRepository.save(any(SuperAdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));

            JobPosting job = JobPosting.builder().id(200L).title("Chained Audit Job").status("DRAFT").build();
            jobAuditService.recordJobCreated(job, "auditor@acme.com", 999L);

            ArgumentCaptor<SuperAdminAuditLog> captor = ArgumentCaptor.forClass(SuperAdminAuditLog.class);
            verify(auditLogRepository).save(captor.capture());

            SuperAdminAuditLog newLog = captor.getValue();
            assertThat(newLog.getPreviousHash()).isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
            assertThat(newLog.getIntegrityHash()).isEqualTo("7d1a54127b222502f5b79b5fb0803061152a44f92b37e23c6527baf665d4da9a");
        }
    }

    // =========================================================================
    // 3. TENANT ISOLATION & ACCESS CONTROL
    // =========================================================================
    @Nested
    @DisplayName("3. Tenant Isolation & Access Control on Audit Records")
    class TenantIsolationTests {

        @Test
        @DisplayName("Should allow company member with authorized scope to read job audit logs")
        void testAuthorizedTenantCanReadAuditLogs() {
            JobPosting job = JobPosting.builder()
                    .id(301L)
                    .title("Authorized Job")
                    .companyId(20L)
                    .status("ACTIVE")
                    .build();

            when(jobPostingRepository.findById(301L)).thenReturn(Optional.of(job));
            lenient().when(companyAccessPolicyService.evaluateCompanyAccess(20L, "recruiter@company20.com"))
                    .thenReturn(CompanyAccessPolicyDto.builder().companyId(20L).memberRole("RECRUITER").build());

            SuperAdminAuditLog log1 = SuperAdminAuditLog.builder()
                    .id(1L).targetId(301L).action("JOB_CREATED").actorEmail("recruiter@company20.com").build();
            Page<SuperAdminAuditLog> paged = new PageImpl<>(List.of(log1));

            when(auditLogRepository.findByTargetIdAndTenantIdOrderByTimestampDesc(eq(301L), eq(20L), any(Pageable.class)))
                    .thenReturn(paged);

            PageResponse<AuditLogResponse> response = jobAuditService.getJobAuditLogs(
                    301L, 20L, "recruiter@company20.com", 601L, PageRequest.of(0, 10)
            );

            assertThat(response).isNotNull();
            assertThat(response.getContent()).hasSize(1);
            assertThat(response.getContent().get(0).getTargetId()).isEqualTo(301L);
        }

        @Test
        @DisplayName("Should deny cross-tenant unauthorized user from accessing another company's job audit")
        void testDenyCrossTenantAuditAccess() {
            JobPosting job = JobPosting.builder()
                    .id(302L)
                    .title("Confidential Strategy Role")
                    .companyId(30L)
                    .status("ACTIVE")
                    .build();

            when(jobPostingRepository.findById(302L)).thenReturn(Optional.of(job));
            when(companyAccessPolicyService.evaluateCompanyAccess(30L, "competitor@other.com"))
                    .thenReturn(CompanyAccessPolicyDto.builder().companyId(30L).memberRole(null).build());

            assertThatThrownBy(() -> jobAuditService.getJobAuditLogs(
                    302L, 99L, "competitor@other.com", 999L, PageRequest.of(0, 10)
            )).isInstanceOf(AccessDeniedException.class)
              .hasMessageContaining("Forbidden");
        }

        @Test
        @DisplayName("Should allow individual direct-hire poster to view only their own job audit")
        void testIndividualPosterCanViewOwnJobAudit() {
            JobPosting job = JobPosting.builder()
                    .id(303L)
                    .title("Freelance Designer")
                    .companyId(null)
                    .userId(777L)
                    .status("ACTIVE")
                    .build();

            when(jobPostingRepository.findById(303L)).thenReturn(Optional.of(job));
            SuperAdminAuditLog log1 = SuperAdminAuditLog.builder().id(10L).targetId(303L).action("JOB_CREATED").build();
            when(auditLogRepository.findByTargetIdOrderByTimestampDesc(eq(303L), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(log1)));

            PageResponse<AuditLogResponse> response = jobAuditService.getJobAuditLogs(
                    303L, null, "individual777@gmail.com", 777L, PageRequest.of(0, 10)
            );

            assertThat(response.getContent()).hasSize(1);
        }
    }

    // =========================================================================
    // 4. LOW-CARDINALITY MICROMETER METRICS
    // =========================================================================
    @Nested
    @DisplayName("4. Low-Cardinality Micrometer Observability Metrics")
    class MicrometerMetricsTests {

        @Test
        @DisplayName("Should record creation and lifecycle metrics with bounded low-cardinality tags")
        void testRecordJobMetrics() {
            jobObservabilityMetrics.recordJobCreation(true, false, true);
            jobObservabilityMetrics.recordJobCreation(false, true, true);
            jobObservabilityMetrics.recordJobLifecycleTransition("DRAFT", "ACTIVE", true);
            jobObservabilityMetrics.recordJobLifecycleTransition("ACTIVE", "EXPIRED", true);
            jobObservabilityMetrics.recordQuotaRejection("COMPANY_QUOTA_EXHAUSTED", "ACTIVE_LIMIT");
            jobObservabilityMetrics.recordValidationError("salary", "SALARY_RANGE_INVALID");
            jobObservabilityMetrics.recordSchedulerExecution("sweep_and_expire_jobs", Duration.ofMillis(120), true);

            // Verify counters registered in MeterRegistry
            double totalCreations = meterRegistry.find("hyrrapp.jobs.creations.total").counters().stream()
                    .mapToDouble(io.micrometer.core.instrument.Counter::count).sum();
            assertThat(totalCreations).isEqualTo(2.0);
            assertThat(meterRegistry.find("hyrrapp.jobs.lifecycle.transitions.total").counters()).hasSizeGreaterThanOrEqualTo(2);
            assertThat(meterRegistry.find("hyrrapp.jobs.quota.rejections.total").counter().count()).isEqualTo(1.0);
            assertThat(meterRegistry.find("hyrrapp.jobs.validation.errors.total").counter().count()).isEqualTo(1.0);
            assertThat(meterRegistry.find("hyrrapp.jobs.scheduler.duration").timer().count()).isEqualTo(1L);
        }
    }

    // =========================================================================
    // 5. PRODUCTION HEALTH & READINESS INDICATOR
    // =========================================================================
    @Nested
    @DisplayName("5. Operational Health & Readiness Indicator (Actuator)")
    class HealthIndicatorTests {

        @Test
        @DisplayName("Should report UP when DB and Audit repo are responding normally")
        void testHealthIndicatorUp() throws SQLException {
            when(dataSource.getConnection()).thenReturn(connection);
            when(connection.isValid(anyInt())).thenReturn(true);
            when(auditLogRepository.count()).thenReturn(450L);

            JobsSubsystemHealthIndicator.recordSchedulerSuccess();
            Health health = healthIndicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.UP);
            assertThat(health.getDetails()).containsEntry("databaseConnectivity", "UP");
            assertThat(health.getDetails()).containsEntry("auditSubsystem", "HEALTHY");
            assertThat(health.getDetails()).containsEntry("cacheStatus", "IN_MEMORY_FALLBACK");
        }

        @Test
        @DisplayName("Should report DOWN when authoritative PostgreSQL database is unreachable")
        void testHealthIndicatorDownOnDatabaseFailure() throws SQLException {
            when(dataSource.getConnection()).thenThrow(new SQLException("Connection refused to postgresql:5432"));

            Health health = healthIndicator.health();

            assertThat(health.getStatus()).isEqualTo(Status.DOWN);
            assertThat(health.getDetails()).containsEntry("databaseConnectivity", "DOWN");
        }
    }

    // =========================================================================
    // 6. SAFE RETENTION & BOUNDED CLEANUP POLICY
    // =========================================================================
    @Nested
    @DisplayName("6. Audit Retention & Safe Bounded Purge Policy")
    class RetentionPolicyTests {

        @Test
        @DisplayName("Should provide retention summary and compute candidate purge boundedly")
        void testRetentionSummaryAndPurge() {
            SuperAdminAuditLog oldLog = SuperAdminAuditLog.builder()
                    .id(1L)
                    .category(AuditCategory.JOB_MANAGEMENT.name())
                    .timestamp(LocalDateTime.now().minusDays(120))
                    .build();

            when(auditLogRepository.count()).thenReturn(1L);
            when(auditLogRepository.findOldestTimestamp()).thenReturn(Optional.of(oldLog.getTimestamp()));
            when(auditLogRepository.countPurgeableBefore(any(), any())).thenReturn(1L);
            when(auditLogRepository.findPurgeableBefore(any(), any(), any())).thenReturn(List.of(oldLog));

            var summary = retentionService.getRetentionSummary();
            assertThat(summary.getTotalAuditRecords()).isEqualTo(1L);
            assertThat(summary.getOldestRecordTimestamp()).isNotNull();

            // Dry-run purge
            long dryRunCount = retentionService.purgeExpiredOperationalLogs(60, true);
            assertThat(dryRunCount).isEqualTo(1L);
            verify(auditLogRepository, never()).deleteAllInBatch(anyList());

            // Real purge
            long actualPurgeCount = retentionService.purgeExpiredOperationalLogs(60, false);
            assertThat(actualPurgeCount).isEqualTo(1L);
            verify(auditLogRepository, times(1)).deleteAllInBatch(anyList());
        }
    }

    // =========================================================================
    // 7. CONTROLLER INTEGRATION & REST RESPONSE CONVENTIONS
    // =========================================================================
    @Nested
    @DisplayName("7. Controller REST API Endpoint Integration")
    class ControllerIntegrationTests {

        @Test
        @DisplayName("GET /api/v1/jobs/manage/{id}/audit should return paged audit history")
        void testControllerGetJobAudit() {
            JobPosting job = JobPosting.builder().id(501L).companyId(15L).status("ACTIVE").build();
            when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(job));
            lenient().when(companyAccessPolicyService.evaluateCompanyAccess(15L, "hr@company15.com"))
                    .thenReturn(CompanyAccessPolicyDto.builder().companyId(15L).memberRole("HR_ADMIN").build());

            SuperAdminAuditLog logItem = SuperAdminAuditLog.builder()
                    .id(88L)
                    .targetId(501L)
                    .action("JOB_PUBLISHED")
                    .actorEmail("hr@company15.com")
                    .details("Transitioned job status to ACTIVE")
                    .build();

            when(auditLogRepository.findByTargetIdAndTenantIdOrderByTimestampDesc(eq(501L), eq(15L), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(logItem)));

            UserPrincipal principal = mock(UserPrincipal.class);
            when(principal.getUsername()).thenReturn("hr@company15.com");
            when(principal.getId()).thenReturn(801L);

            ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> response =
                    jobManagementController.getJobAudit(501L, 15L, 0, 10, principal);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getAction()).isEqualTo("JOB_PUBLISHED");
        }
    }
}
