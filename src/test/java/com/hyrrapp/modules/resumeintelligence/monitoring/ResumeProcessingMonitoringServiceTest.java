package com.hyrrapp.modules.resumeintelligence.monitoring;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.monitoring.dto.*;
import com.hyrrapp.modules.resumeintelligence.monitoring.service.impl.ResumeProcessingMonitoringServiceImpl;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingQueueService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.user.entity.UserDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 24: Resume Processing Administrative Monitoring & Observability Service Tests")
class ResumeProcessingMonitoringServiceTest {

    @Mock
    private ResumeProcessingJobRepository jobRepository;

    @Mock
    private ResumeProcessingStageRepository stageRepository;

    @Mock
    private ResumeProcessingAttemptRepository attemptRepository;

    @Mock
    private ResumeProcessingQueueService queueService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @InjectMocks
    private ResumeProcessingMonitoringServiceImpl monitoringService;

    private User adminUser;
    private UserPrincipal adminPrincipal;
    private User candidateUser;
    private UserDocument testDocument;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(monitoringService, "auditLogService", auditLogService);

        adminUser = User.builder()
                .id(999L)
                .email("admin@hyrrapp.internal")
                .role(Role.ADMIN)
                .build();

        adminPrincipal = UserPrincipal.create(adminUser);

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        testDocument = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("senior-architect-resume.pdf")
                .active(true)
                .build();
    }

    @Test
    @DisplayName("getOverviewMetrics: calculates correct rates, durations, and counts from actual data")
    void getOverviewMetrics_CalculatesCorrectRatesAndCounts() {
        when(jobRepository.count()).thenReturn(10L);
        when(jobRepository.countByStatus(ProcessingJobStatus.QUEUED)).thenReturn(2L);
        when(jobRepository.countByStatus(ProcessingJobStatus.RUNNING)).thenReturn(1L);
        when(jobRepository.countByStatus(ProcessingJobStatus.COMPLETED)).thenReturn(5L);
        when(jobRepository.countByStatus(ProcessingJobStatus.FAILED)).thenReturn(2L);
        when(jobRepository.countByStatus(ProcessingJobStatus.RETRY_WAIT)).thenReturn(0L);
        when(jobRepository.countByStatus(ProcessingJobStatus.CANCELLED)).thenReturn(0L);

        ResumeProcessingJobEntity completedJob = ResumeProcessingJobEntity.builder()
                .id(1L)
                .status(ProcessingJobStatus.COMPLETED)
                .startedAt(LocalDateTime.now().minusSeconds(10))
                .completedAt(LocalDateTime.now())
                .build();

        when(jobRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(List.of(completedJob)));
        when(jobRepository.findByStatusAndLeaseExpiresAtBefore(eq(ProcessingJobStatus.RUNNING), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.FAILED))
                .thenReturn(Collections.emptyList());

        ResumeProcessingOverviewMetricsDto metrics = monitoringService.getOverviewMetrics(1440);

        assertThat(metrics.getTotalJobsCount()).isEqualTo(10L);
        assertThat(metrics.getQueuedJobsCount()).isEqualTo(2L);
        assertThat(metrics.getRunningJobsCount()).isEqualTo(1L);
        assertThat(metrics.getCompletedJobsCount()).isEqualTo(5L);
        assertThat(metrics.getFailedJobsCount()).isEqualTo(2L);
        // (5 / 7) * 100 = 71.4%
        assertThat(metrics.getSuccessRatePercentage()).isEqualTo(71.4);
        // (2 / 7) * 100 = 28.6%
        assertThat(metrics.getFailureRatePercentage()).isEqualTo(28.6);
        assertThat(metrics.getSubsystemHealthStatus()).isEqualTo("UP");
    }

    @Test
    @DisplayName("getOverviewMetrics: flags DEGRADED health when stale worker leases exist")
    void getOverviewMetrics_DegradedHealthWhenStaleJobsExist() {
        when(jobRepository.count()).thenReturn(5L);
        when(jobRepository.countByStatus(any())).thenReturn(1L);
        when(jobRepository.findAll(any(PageRequest.class))).thenReturn(new PageImpl<>(Collections.emptyList()));

        ResumeProcessingJobEntity staleJob = ResumeProcessingJobEntity.builder()
                .id(2L)
                .status(ProcessingJobStatus.RUNNING)
                .leaseWorkerId("worker-node-1")
                .leaseExpiresAt(LocalDateTime.now().minusMinutes(5))
                .build();

        when(jobRepository.findByStatusAndLeaseExpiresAtBefore(eq(ProcessingJobStatus.RUNNING), any(LocalDateTime.class)))
                .thenReturn(List.of(staleJob));
        when(jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.FAILED))
                .thenReturn(Collections.emptyList());

        ResumeProcessingOverviewMetricsDto metrics = monitoringService.getOverviewMetrics(1440);

        assertThat(metrics.getStaleJobsCount()).isEqualTo(1L);
        assertThat(metrics.getSubsystemHealthStatus()).isEqualTo("DEGRADED");
    }

    @Test
    @DisplayName("listProcessingJobs: returns filtered job summaries with masked candidate identities")
    void listProcessingJobs_ReturnsFilteredJobSummariesWithMaskedCandidates() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(10L)
                .jobKey("job_501_12345")
                .correlationId("corr-abc-123")
                .document(testDocument)
                .candidate(candidateUser)
                .workflowType("STANDARD_PIPELINE")
                .status(ProcessingJobStatus.FAILED)
                .currentStage(ProcessingStageType.TEXT_EXTRACTION)
                .progressPercentage(16)
                .retryCount(1)
                .maxRetries(3)
                .startedAt(LocalDateTime.now().minusMinutes(2))
                .completedAt(LocalDateTime.now().minusMinutes(1))
                .createdAt(LocalDateTime.now().minusMinutes(5))
                .lastErrorCategory(FailureCategory.TRANSIENT_INFRASTRUCTURE)
                .lastErrorMessage("Connection reset by peer while connecting to storage")
                .build();

        Page<ResumeProcessingJobEntity> mockPage = new PageImpl<>(List.of(job));
        when(jobRepository.findFilteredJobs(any(), any(), any(), any(), any(Pageable.class))).thenReturn(mockPage);

        Page<ResumeProcessingJobSummaryDto> result = monitoringService.listProcessingJobs(
                adminPrincipal, ProcessingJobStatus.FAILED, null, null, null, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        ResumeProcessingJobSummaryDto summary = result.getContent().get(0);
        assertThat(summary.getId()).isEqualTo(10L);
        assertThat(summary.getJobKey()).isEqualTo("job_501_12345");
        assertThat(summary.getCorrelationId()).isEqualTo("corr-abc-123");
        // Privacy invariant: Candidate personal info is masked
        assertThat(summary.getCandidateIdMasked()).isEqualTo("Candidate #101");
        assertThat(summary.getCurrentStageDisplayName()).isEqualTo("Deterministic Text Extraction");
        assertThat(summary.isRetryEligible()).isTrue();
    }

    @Test
    @DisplayName("getJobDetail: returns full stage transitions, attempts, and sanitized diagnostics")
    void getJobDetail_ReturnsFullStageTransitionsAndAttemptLogs() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(15L)
                .jobKey("job_501_99999")
                .correlationId("corr-xyz-789")
                .document(testDocument)
                .candidate(candidateUser)
                .status(ProcessingJobStatus.FAILED)
                .currentStage(ProcessingStageType.CONTACT_EXTRACTION)
                .retryCount(2)
                .maxRetries(3)
                .lastErrorCategory(FailureCategory.DATABASE_CONNECTIVITY)
                .lastErrorMessage("SQL connection timeout; password=secret_pw123")
                .build();

        when(jobRepository.findById(15L)).thenReturn(Optional.of(job));

        ResumeProcessingStageEntity stage = ResumeProcessingStageEntity.builder()
                .id(101L)
                .job(job)
                .stageType(ProcessingStageType.INGESTION_VALIDATION)
                .sequenceOrder(1)
                .status(ProcessingStageStatus.COMPLETED)
                .durationMs(150L)
                .build();

        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(15L)).thenReturn(List.of(stage));

        ResumeProcessingAttemptEntity attempt = ResumeProcessingAttemptEntity.builder()
                .id(201L)
                .job(job)
                .attemptNumber(1)
                .status(ProcessingStageStatus.FAILED)
                .errorCategory(FailureCategory.DATABASE_CONNECTIVITY)
                .errorMessage("SQL error: connection refused; password=secret_pw123")
                .durationMs(500L)
                .workerId("worker-1")
                .executedAt(LocalDateTime.now())
                .build();

        when(attemptRepository.findByJobIdOrderByExecutedAtDesc(15L)).thenReturn(List.of(attempt));

        ResumeProcessingJobDetailDto detail = monitoringService.getJobDetail(adminPrincipal, 15L);

        assertThat(detail.getId()).isEqualTo(15L);
        assertThat(detail.getStages()).hasSize(1);
        assertThat(detail.getAttempts()).hasSize(1);
        assertThat(detail.isRetryEligible()).isTrue();
        // Security invariant: Sensitive passwords/tokens sanitized
        assertThat(detail.getSanitizedErrorMessage()).doesNotContain("secret_pw123");
        assertThat(detail.getSanitizedErrorMessage()).contains("password=***");
        assertThat(detail.getAttempts().get(0).getSanitizedErrorMessage()).contains("password=***");
    }

    @Test
    @DisplayName("retryJob: eligible failed job successfully resets stages, requeues, and logs audit")
    void retryJob_EligibleFailedJob_SuccessfullyRequeuesAndLogsAudit() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(20L)
                .jobKey("job_501_recoverable")
                .correlationId("corr-retry-456")
                .document(testDocument)
                .candidate(candidateUser)
                .status(ProcessingJobStatus.FAILED)
                .retryCount(1)
                .maxRetries(3)
                .lastErrorCategory(FailureCategory.TRANSIENT_INFRASTRUCTURE)
                .lastErrorMessage("Temporary network partition")
                .build();

        when(jobRepository.findById(20L)).thenReturn(Optional.of(job));

        ResumeProcessingStageEntity stage1 = ResumeProcessingStageEntity.builder()
                .id(301L)
                .job(job)
                .stageType(ProcessingStageType.INGESTION_VALIDATION)
                .status(ProcessingStageStatus.COMPLETED)
                .build();

        ResumeProcessingStageEntity stage2 = ResumeProcessingStageEntity.builder()
                .id(302L)
                .job(job)
                .stageType(ProcessingStageType.TEXT_EXTRACTION)
                .status(ProcessingStageStatus.FAILED)
                .errorMessage("Read timed out")
                .build();

        when(stageRepository.findByJobIdOrderBySequenceOrderAsc(20L)).thenReturn(List.of(stage1, stage2));

        ResumeProcessingRetryRequest request = ResumeProcessingRetryRequest.builder()
                .reason("Transient network blip resolved by SRE team")
                .resetFailedStagesOnly(true)
                .confirmed(true)
                .build();

        ResumeProcessingRetryResultDto result = monitoringService.retryJob(adminPrincipal, 20L, request);

        assertThat(result.getJobId()).isEqualTo(20L);
        assertThat(result.getPreviousStatus()).isEqualTo(ProcessingJobStatus.FAILED);
        assertThat(result.getNewStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        assertThat(result.getRetryCount()).isEqualTo(2);
        assertThat(result.getResetStagesCount()).isEqualTo(1); // stage2 reset to PENDING

        verify(queueService).enqueueJob(20L);
        verify(auditLogService).logAction(
                eq(999L),
                eq("admin@hyrrapp.internal"),
                eq(20L),
                isNull(),
                eq("RESUME_PROCESSING_ADMIN_RETRY"),
                contains("Transient network blip resolved by SRE team"),
                eq("RESUME_PROCESSING_OPERATIONS"),
                any(),
                eq("SUCCESS"),
                isNull(),
                anyString()
        );
    }

    @Test
    @DisplayName("retryJob: throws BadRequestException when job has already completed")
    void retryJob_CompletedJob_ThrowsBadRequestException() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(25L)
                .status(ProcessingJobStatus.COMPLETED)
                .build();

        when(jobRepository.findById(25L)).thenReturn(Optional.of(job));

        ResumeProcessingRetryRequest request = ResumeProcessingRetryRequest.builder()
                .reason("Accidental retry attempt")
                .confirmed(true)
                .build();

        assertThatThrownBy(() -> monitoringService.retryJob(adminPrincipal, 25L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("has already completed successfully and cannot be retried");
    }

    @Test
    @DisplayName("retryJob: throws BadRequestException when job is actively running")
    void retryJob_RunningJob_ThrowsBadRequestException() {
        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .id(26L)
                .status(ProcessingJobStatus.RUNNING)
                .leaseWorkerId("worker-node-2")
                .build();

        when(jobRepository.findById(26L)).thenReturn(Optional.of(job));

        ResumeProcessingRetryRequest request = ResumeProcessingRetryRequest.builder()
                .reason("Concurrent retry test")
                .confirmed(true)
                .build();

        assertThatThrownBy(() -> monitoringService.retryJob(adminPrincipal, 26L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("is currently running on worker lease and cannot be concurrently retried");
    }

    @Test
    @DisplayName("retryJob: throws BadRequestException when explicit confirmation is missing")
    void retryJob_Unconfirmed_ThrowsBadRequestException() {
        ResumeProcessingRetryRequest request = ResumeProcessingRetryRequest.builder()
                .reason("Test reason")
                .confirmed(false)
                .build();

        assertThatThrownBy(() -> monitoringService.retryJob(adminPrincipal, 30L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Explicit confirmation is required");
    }

    @Test
    @DisplayName("getSubsystemHealth: aggregates database status, queue backlog, and warnings")
    void getSubsystemHealth_AggregatesStatusAndWarnings() {
        when(jobRepository.countByStatus(ProcessingJobStatus.RUNNING)).thenReturn(3L);
        when(jobRepository.countByStatus(ProcessingJobStatus.QUEUED)).thenReturn(75L); // Elevated backlog (>50)
        when(jobRepository.countByStatus(ProcessingJobStatus.RETRY_WAIT)).thenReturn(2L);
        when(jobRepository.findByStatusAndLeaseExpiresAtBefore(eq(ProcessingJobStatus.RUNNING), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(jobRepository.findTopByStatusOrderByCompletedAtDesc(ProcessingJobStatus.COMPLETED))
                .thenReturn(Optional.of(ResumeProcessingJobEntity.builder().completedAt(LocalDateTime.now().minusMinutes(2)).build()));

        ResumeProcessingSubsystemHealthDto health = monitoringService.getSubsystemHealth();

        assertThat(health.isDatabaseConnectivity()).isTrue();
        assertThat(health.getActiveRunningWorkers()).isEqualTo(3L);
        assertThat(health.getQueuedBacklogCount()).isEqualTo(75L);
        assertThat(health.getStatus()).isEqualTo("DEGRADED");
        assertThat(health.getWarnings()).anyMatch(w -> w.contains("queue backlog is elevated (75 jobs waiting)"));
    }

    @Test
    @DisplayName("getFailureAnalysis: groups failure distribution by stage and error category")
    void getFailureAnalysis_GroupsFailuresByStageAndCategory() {
        when(jobRepository.countByStatus(ProcessingJobStatus.FAILED)).thenReturn(2L);

        List<Object[]> stageCounts = new ArrayList<>();
        stageCounts.add(new Object[]{ProcessingStageType.TEXT_EXTRACTION.name(), 1L});
        stageCounts.add(new Object[]{ProcessingStageType.CONTACT_EXTRACTION.name(), 1L});
        when(stageRepository.countFailuresByStageType()).thenReturn(stageCounts);

        ResumeProcessingJobEntity failed1 = ResumeProcessingJobEntity.builder()
                .id(41L)
                .status(ProcessingJobStatus.FAILED)
                .lastErrorCategory(FailureCategory.TRANSIENT_INFRASTRUCTURE)
                .retryCount(1)
                .maxRetries(3)
                .build();

        ResumeProcessingJobEntity failed2 = ResumeProcessingJobEntity.builder()
                .id(42L)
                .status(ProcessingJobStatus.FAILED)
                .lastErrorCategory(FailureCategory.SECURITY_SCAN_REJECTION)
                .retryCount(0)
                .maxRetries(3)
                .build();

        when(jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.FAILED))
                .thenReturn(List.of(failed1, failed2));
        when(jobRepository.findRecentFailures(any(PageRequest.class)))
                .thenReturn(List.of(failed1, failed2));

        ResumeProcessingFailureAnalysisDto analysis = monitoringService.getFailureAnalysis(adminPrincipal);

        assertThat(analysis.getTotalFailedJobs()).isEqualTo(2L);
        assertThat(analysis.getRecoverableFailures()).isEqualTo(1L); // failed1 is recoverable
        assertThat(analysis.getUnrecoverableFailures()).isEqualTo(1L); // failed2 has non-retryable security scan error
        assertThat(analysis.getFailuresByStage()).containsEntry("TEXT_EXTRACTION", 1L);
        assertThat(analysis.getFailuresByCategory()).containsEntry("TRANSIENT_INFRASTRUCTURE", 1L);
        assertThat(analysis.getFailuresByCategory()).containsEntry("SECURITY_SCAN_REJECTION", 1L);
        assertThat(analysis.getRecentFailures()).hasSize(2);
    }
}
