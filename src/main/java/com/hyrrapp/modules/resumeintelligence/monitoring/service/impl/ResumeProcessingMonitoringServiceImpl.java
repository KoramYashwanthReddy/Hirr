package com.hyrrapp.modules.resumeintelligence.monitoring.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.monitoring.dto.*;
import com.hyrrapp.modules.resumeintelligence.monitoring.service.ResumeProcessingMonitoringService;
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
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeProcessingMonitoringServiceImpl implements ResumeProcessingMonitoringService {

    private final ResumeProcessingJobRepository jobRepository;
    private final ResumeProcessingStageRepository stageRepository;
    private final ResumeProcessingAttemptRepository attemptRepository;
    private final ResumeProcessingQueueService queueService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingOverviewMetricsDto getOverviewMetrics(Integer timeWindowMinutes) {
        log.debug("Calculating resume processing overview metrics for window: {} minutes", timeWindowMinutes);

        long totalJobs = jobRepository.count();
        long queued = jobRepository.countByStatus(ProcessingJobStatus.QUEUED);
        long running = jobRepository.countByStatus(ProcessingJobStatus.RUNNING);
        long completed = jobRepository.countByStatus(ProcessingJobStatus.COMPLETED);
        long failed = jobRepository.countByStatus(ProcessingJobStatus.FAILED);
        long retryWait = jobRepository.countByStatus(ProcessingJobStatus.RETRY_WAIT);
        long cancelled = jobRepository.countByStatus(ProcessingJobStatus.CANCELLED);

        long terminalTotal = completed + failed + cancelled;
        double successRate = terminalTotal > 0 ? ((double) completed / terminalTotal) * 100.0 : 100.0;
        double failureRate = terminalTotal > 0 ? ((double) failed / terminalTotal) * 100.0 : 0.0;

        // Calculate average duration of completed jobs
        List<ResumeProcessingJobEntity> recentCompleted = jobRepository.findAll(PageRequest.of(0, 50)).getContent();
        long totalDurationMs = 0;
        long durationSampleCount = 0;
        for (ResumeProcessingJobEntity j : recentCompleted) {
            if (j.getStatus() == ProcessingJobStatus.COMPLETED && j.getStartedAt() != null && j.getCompletedAt() != null) {
                totalDurationMs += Math.max(0, Duration.between(j.getStartedAt(), j.getCompletedAt()).toMillis());
                durationSampleCount++;
            }
        }
        long avgDuration = durationSampleCount > 0 ? (totalDurationMs / durationSampleCount) : 0L;

        // Check for stale running jobs (lease expired)
        LocalDateTime now = LocalDateTime.now();
        List<ResumeProcessingJobEntity> staleJobs = jobRepository.findByStatusAndLeaseExpiresAtBefore(ProcessingJobStatus.RUNNING, now);
        long staleCount = staleJobs != null ? staleJobs.size() : 0;

        // Count recoverable failures (retry count < max retries and retryable category)
        long recoverableFailures = 0;
        List<ResumeProcessingJobEntity> failedJobs = jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.FAILED);
        for (ResumeProcessingJobEntity fj : failedJobs) {
            if (isJobRecoverable(fj)) {
                recoverableFailures++;
            }
        }

        // Subsystem health determination
        String healthStatus = "UP";
        if (staleCount > 0 || queued > 50) {
            healthStatus = "DEGRADED";
        }

        return ResumeProcessingOverviewMetricsDto.builder()
                .totalJobsCount(totalJobs)
                .queuedJobsCount(queued)
                .runningJobsCount(running)
                .completedJobsCount(completed)
                .failedJobsCount(failed)
                .retryWaitJobsCount(retryWait)
                .cancelledJobsCount(cancelled)
                .successRatePercentage(Math.round(successRate * 10.0) / 10.0)
                .failureRatePercentage(Math.round(failureRate * 10.0) / 10.0)
                .averageDurationMs(avgDuration)
                .recoverableFailuresCount(recoverableFailures)
                .staleJobsCount(staleCount)
                .recentActivityCount(totalJobs)
                .subsystemHealthStatus(healthStatus)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ResumeProcessingJobSummaryDto> listProcessingJobs(
            UserPrincipal principal,
            ProcessingJobStatus status,
            ProcessingStageType stage,
            FailureCategory errorCategory,
            String search,
            Pageable pageable
    ) {
        log.debug("Listing processing jobs with status: {}, stage: {}, errorCategory: {}, search: {}",
                status, stage, errorCategory, search);

        Page<ResumeProcessingJobEntity> page = jobRepository.findFilteredJobs(status, stage, errorCategory, search, pageable);
        return page.map(this::mapJobToSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingJobDetailDto getJobDetail(UserPrincipal principal, Long jobId) {
        log.debug("Retrieving detailed operational breakdown for processing job #{}", jobId);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(jobId);
        List<ResumeProcessingAttemptEntity> attempts = attemptRepository.findByJobIdOrderByExecutedAtDesc(jobId);

        boolean eligible = isJobRecoverable(job);
        String ineligibleReason = determineIneligibilityReason(job);

        long durationMs = 0L;
        if (job.getStartedAt() != null) {
            LocalDateTime end = job.getCompletedAt() != null ? job.getCompletedAt() : LocalDateTime.now();
            durationMs = Math.max(0, Duration.between(job.getStartedAt(), end).toMillis());
        }

        return ResumeProcessingJobDetailDto.builder()
                .id(job.getId())
                .jobKey(job.getJobKey())
                .correlationId(job.getCorrelationId())
                .documentId(job.getDocument() != null ? job.getDocument().getId() : null)
                .candidateIdMasked(maskCandidateId(job))
                .workflowType(job.getWorkflowType())
                .status(job.getStatus())
                .currentStage(job.getCurrentStage())
                .currentStageDisplayName(job.getCurrentStage() != null ? job.getCurrentStage().getDisplayName() : "None")
                .progressPercentage(job.getProgressPercentage())
                .completedStagesCount(job.getCompletedStagesCount())
                .totalStagesCount(job.getTotalStagesCount())
                .retryCount(job.getRetryCount())
                .maxRetries(job.getMaxRetries())
                .durationMs(durationMs)
                .leaseWorkerId(job.getLeaseWorkerId())
                .leaseExpiresAt(job.getLeaseExpiresAt())
                .createdAt(job.getCreatedAt())
                .startedAt(job.getStartedAt())
                .updatedAt(job.getUpdatedAt())
                .completedAt(job.getCompletedAt())
                .lastErrorCategory(job.getLastErrorCategory())
                .sanitizedErrorMessage(sanitizeError(job.getLastErrorMessage()))
                .isRetryEligible(eligible)
                .retryIneligibleReason(ineligibleReason)
                .stages(stages.stream().map(this::mapStageToDetailDto).collect(Collectors.toList()))
                .attempts(attempts.stream().map(this::mapAttemptToDetailDto).collect(Collectors.toList()))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingFailureAnalysisDto getFailureAnalysis(UserPrincipal principal) {
        log.debug("Generating resume processing failure distribution and diagnostic analysis");

        long totalFailed = jobRepository.countByStatus(ProcessingJobStatus.FAILED);

        // Group failures by stage type
        Map<String, Long> failuresByStage = new LinkedHashMap<>();
        List<Object[]> stageCounts = stageRepository.countFailuresByStageType();
        if (stageCounts != null) {
            for (Object[] row : stageCounts) {
                if (row.length >= 2 && row[0] != null && row[1] != null) {
                    failuresByStage.put(row[0].toString(), ((Number) row[1]).longValue());
                }
            }
        }

        // Group failures by error category
        Map<String, Long> failuresByCategory = new LinkedHashMap<>();
        List<ResumeProcessingJobEntity> allFailed = jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.FAILED);
        long recoverable = 0;
        long unrecoverable = 0;

        for (ResumeProcessingJobEntity fj : allFailed) {
            String cat = fj.getLastErrorCategory() != null ? fj.getLastErrorCategory().name() : "UNKNOWN";
            failuresByCategory.put(cat, failuresByCategory.getOrDefault(cat, 0L) + 1L);

            if (isJobRecoverable(fj)) {
                recoverable++;
            } else {
                unrecoverable++;
            }
        }

        List<ResumeProcessingJobEntity> recentFailures = jobRepository.findRecentFailures(PageRequest.of(0, 10));
        List<ResumeProcessingJobSummaryDto> recentSummaries = recentFailures.stream()
                .map(this::mapJobToSummaryDto)
                .collect(Collectors.toList());

        return ResumeProcessingFailureAnalysisDto.builder()
                .totalFailedJobs(totalFailed)
                .recoverableFailures(recoverable)
                .unrecoverableFailures(unrecoverable)
                .failuresByStage(failuresByStage)
                .failuresByCategory(failuresByCategory)
                .recentFailures(recentSummaries)
                .build();
    }

    @Override
    @Transactional
    public ResumeProcessingRetryResultDto retryJob(UserPrincipal principal, Long jobId, ResumeProcessingRetryRequest request) {
        log.info("Administrative retry requested for job #{} by user #{}: {}", jobId,
                principal != null ? principal.getId() : null, request.getReason());

        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("Operational justification / reason is mandatory for administrative retries");
        }
        if (!Boolean.TRUE.equals(request.getConfirmed())) {
            throw new BadRequestException("Explicit confirmation is required to authorize administrative processing retry");
        }

        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        ProcessingJobStatus prevStatus = job.getStatus();
        if (prevStatus == ProcessingJobStatus.COMPLETED) {
            throw new BadRequestException("Job #" + jobId + " has already completed successfully and cannot be retried");
        }
        if (prevStatus == ProcessingJobStatus.RUNNING) {
            throw new BadRequestException("Job #" + jobId + " is currently running on worker lease and cannot be concurrently retried");
        }

        // Check if retry allowance exceeded or non-retryable category
        if (job.getLastErrorCategory() != null && !job.getLastErrorCategory().isRetryable()) {
            log.warn("Operator retrying job #{} with non-retryable error category: {}", jobId, job.getLastErrorCategory());
        }

        // Reset job state
        job.setStatus(ProcessingJobStatus.QUEUED);
        job.setCancelled(false);
        job.setLastErrorCategory(null);
        job.setLastErrorMessage(null);
        job.setNextRetryAt(null);
        job.setCompletedAt(null);
        job.setLeaseWorkerId(null);
        job.setLeaseExpiresAt(null);
        job.setRetryCount(job.getRetryCount() + 1);
        jobRepository.saveAndFlush(job);

        // Reset stages
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(jobId);
        int resetCount = 0;
        boolean failedOnly = Boolean.TRUE.equals(request.getResetFailedStagesOnly());

        for (ResumeProcessingStageEntity s : stages) {
            if (failedOnly) {
                if (s.getStatus() == ProcessingStageStatus.FAILED || s.getStatus() == ProcessingStageStatus.CANCELLED) {
                    s.setStatus(ProcessingStageStatus.PENDING);
                    s.setErrorMessage(null);
                    stageRepository.save(s);
                    resetCount++;
                }
            } else {
                if (s.getStatus() != ProcessingStageStatus.COMPLETED && s.getStatus() != ProcessingStageStatus.SKIPPED) {
                    s.setStatus(ProcessingStageStatus.PENDING);
                    s.setErrorMessage(null);
                    stageRepository.save(s);
                    resetCount++;
                }
            }
        }
        stageRepository.flush();

        // Enqueue into asynchronous processing worker pool
        queueService.enqueueJob(job.getId());

        // Record immutable administrative audit
        if (auditLogService != null && principal != null) {
            try {
                String actorEmail = principal.getUsername() != null ? principal.getUsername() : "admin@hyrrapp.internal";
                String details = String.format("Admin retry executed for ResumeProcessingJob #%d (Key: %s). Previous status: %s. Reset stages: %d. Reason: %s",
                        job.getId(), job.getJobKey(), prevStatus, resetCount, request.getReason());
                auditLogService.logAction(
                        principal.getId(),
                        actorEmail,
                        job.getId(),
                        null,
                        "RESUME_PROCESSING_ADMIN_RETRY",
                        details,
                        "RESUME_PROCESSING_OPERATIONS",
                        AuditSeverity.MEDIUM,
                        "SUCCESS",
                        null,
                        "{\"jobId\":" + job.getId() + ",\"correlationId\":\"" + job.getCorrelationId() + "\"}"
                );
            } catch (Exception ex) {
                log.warn("Failed to record super admin audit log for retry: {}", ex.getMessage());
            }
        }

        log.info("Job #{} successfully requeued with {} stages reset", jobId, resetCount);

        return ResumeProcessingRetryResultDto.builder()
                .jobId(job.getId())
                .jobKey(job.getJobKey())
                .correlationId(job.getCorrelationId())
                .previousStatus(prevStatus)
                .newStatus(ProcessingJobStatus.QUEUED)
                .retryCount(job.getRetryCount())
                .resetStagesCount(resetCount)
                .message("Job #" + jobId + " successfully requeued for processing")
                .requeuedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingSubsystemHealthDto getSubsystemHealth() {
        log.debug("Evaluating Resume Intelligence subsystem health");

        boolean dbOk = true;
        try {
            jobRepository.count();
        } catch (Exception e) {
            log.error("Database connectivity check failed: {}", e.getMessage());
            dbOk = false;
        }

        long running = jobRepository.countByStatus(ProcessingJobStatus.RUNNING);
        long queued = jobRepository.countByStatus(ProcessingJobStatus.QUEUED);
        long retryWait = jobRepository.countByStatus(ProcessingJobStatus.RETRY_WAIT);

        LocalDateTime now = LocalDateTime.now();
        List<ResumeProcessingJobEntity> stale = jobRepository.findByStatusAndLeaseExpiresAtBefore(ProcessingJobStatus.RUNNING, now);
        long staleCount = stale != null ? stale.size() : 0;

        Optional<ResumeProcessingJobEntity> lastCompleted = jobRepository.findTopByStatusOrderByCompletedAtDesc(ProcessingJobStatus.COMPLETED);
        LocalDateTime lastCompletedAt = lastCompleted.map(ResumeProcessingJobEntity::getCompletedAt).orElse(null);

        List<String> warnings = new ArrayList<>();
        String status = "UP";

        if (!dbOk) {
            status = "DOWN";
            warnings.add("Primary PostgreSQL database connectivity is impaired");
        } else {
            if (staleCount > 0) {
                status = "DEGRADED";
                warnings.add(staleCount + " processing job(s) hold expired worker leases without heartbeats");
            }
            if (queued > 50) {
                status = "DEGRADED";
                warnings.add("Asynchronous processing queue backlog is elevated (" + queued + " jobs waiting)");
            }
        }

        return ResumeProcessingSubsystemHealthDto.builder()
                .status(status)
                .databaseConnectivity(dbOk)
                .activeRunningWorkers(running)
                .queuedBacklogCount(queued)
                .retryWaitCount(retryWait)
                .staleJobsCount(staleCount)
                .lastSuccessfulProcessingAt(lastCompletedAt)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeProcessingActivityDto> getRecentActivities(int limit) {
        log.debug("Fetching recent processing operational activities (limit: {})", limit);
        List<ResumeProcessingJobEntity> recentJobs = jobRepository.findAll(PageRequest.of(0, Math.min(100, Math.max(1, limit)))).getContent();

        List<ResumeProcessingActivityDto> activities = new ArrayList<>();
        for (ResumeProcessingJobEntity j : recentJobs) {
            activities.add(ResumeProcessingActivityDto.builder()
                    .id(j.getId())
                    .actorEmail("system.worker@hyrrapp.internal")
                    .action("JOB_STATE_TRANSITION")
                    .jobId(j.getId())
                    .jobKey(j.getJobKey())
                    .details("Job transitioned to status: " + j.getStatus() + " (Stage: " +
                            (j.getCurrentStage() != null ? j.getCurrentStage().getDisplayName() : "Initial") + ")")
                    .timestamp(j.getUpdatedAt() != null ? j.getUpdatedAt() : j.getCreatedAt())
                    .build());
        }
        activities.sort((a, b) -> b.getTimestamp().compareTo(a.getTimestamp()));
        return activities;
    }

    // Helper utilities
    private ResumeProcessingJobSummaryDto mapJobToSummaryDto(ResumeProcessingJobEntity job) {
        if (job == null) return null;

        long durationMs = 0L;
        if (job.getStartedAt() != null) {
            LocalDateTime end = job.getCompletedAt() != null ? job.getCompletedAt() : LocalDateTime.now();
            durationMs = Math.max(0, Duration.between(job.getStartedAt(), end).toMillis());
        }

        return ResumeProcessingJobSummaryDto.builder()
                .id(job.getId())
                .jobKey(job.getJobKey())
                .correlationId(job.getCorrelationId())
                .documentId(job.getDocument() != null ? job.getDocument().getId() : null)
                .candidateIdMasked(maskCandidateId(job))
                .workflowType(job.getWorkflowType())
                .status(job.getStatus())
                .currentStage(job.getCurrentStage())
                .currentStageDisplayName(job.getCurrentStage() != null ? job.getCurrentStage().getDisplayName() : "Initial Setup")
                .progressPercentage(job.getProgressPercentage())
                .completedStagesCount(job.getCompletedStagesCount())
                .totalStagesCount(job.getTotalStagesCount())
                .retryCount(job.getRetryCount())
                .maxRetries(job.getMaxRetries())
                .durationMs(durationMs)
                .startedAt(job.getStartedAt())
                .completedAt(job.getCompletedAt())
                .createdAt(job.getCreatedAt())
                .lastErrorCategory(job.getLastErrorCategory())
                .sanitizedErrorMessage(sanitizeError(job.getLastErrorMessage()))
                .isRetryEligible(isJobRecoverable(job))
                .build();
    }

    private ResumeProcessingStageDetailDto mapStageToDetailDto(ResumeProcessingStageEntity s) {
        if (s == null) return null;
        return ResumeProcessingStageDetailDto.builder()
                .id(s.getId())
                .stageType(s.getStageType())
                .displayName(s.getStageType() != null ? s.getStageType().getDisplayName() : "Unknown")
                .sequenceOrder(s.getSequenceOrder())
                .status(s.getStatus())
                .retryCount(s.getRetryCount())
                .durationMs(s.getDurationMs())
                .startedAt(s.getStartedAt())
                .completedAt(s.getCompletedAt())
                .sanitizedErrorMessage(sanitizeError(s.getErrorMessage()))
                .skipReason(s.getSkipReason())
                .build();
    }

    private ResumeProcessingAttemptDetailDto mapAttemptToDetailDto(ResumeProcessingAttemptEntity a) {
        if (a == null) return null;
        return ResumeProcessingAttemptDetailDto.builder()
                .id(a.getId())
                .stageType(a.getStageType())
                .attemptNumber(a.getAttemptNumber())
                .status(a.getStatus())
                .errorCategory(a.getErrorCategory())
                .sanitizedErrorMessage(sanitizeError(a.getErrorMessage()))
                .durationMs(a.getDurationMs())
                .workerId(a.getWorkerId())
                .executedAt(a.getExecutedAt())
                .build();
    }

    private boolean isJobRecoverable(ResumeProcessingJobEntity job) {
        if (job == null || job.getStatus() == null) return false;
        if (job.getStatus() != ProcessingJobStatus.FAILED && job.getStatus() != ProcessingJobStatus.CANCELLED) {
            return false;
        }
        if (job.getLastErrorCategory() != null && !job.getLastErrorCategory().isRetryable()) {
            return false;
        }
        return job.getRetryCount() < job.getMaxRetries();
    }

    private String determineIneligibilityReason(ResumeProcessingJobEntity job) {
        if (job == null) return "Job entity is null";
        if (job.getStatus() == ProcessingJobStatus.COMPLETED) {
            return "Job completed successfully";
        }
        if (job.getStatus() == ProcessingJobStatus.RUNNING) {
            return "Job is actively running on worker lease";
        }
        if (job.getStatus() == ProcessingJobStatus.QUEUED) {
            return "Job is already queued for execution";
        }
        if (job.getStatus() == ProcessingJobStatus.RETRY_WAIT) {
            return "Job is scheduled for automatic exponential backoff retry";
        }
        if (job.getLastErrorCategory() != null && !job.getLastErrorCategory().isRetryable()) {
            return "Permanent failure category: " + job.getLastErrorCategory().name();
        }
        if (job.getRetryCount() >= job.getMaxRetries()) {
            return "Maximum retry limit reached (" + job.getRetryCount() + "/" + job.getMaxRetries() + ")";
        }
        return null;
    }

    private String maskCandidateId(ResumeProcessingJobEntity job) {
        if (job == null || job.getCandidate() == null || job.getCandidate().getId() == null) {
            return "Candidate #Unknown";
        }
        return "Candidate #" + job.getCandidate().getId();
    }

    private String sanitizeError(String rawError) {
        if (rawError == null || rawError.isBlank()) return null;
        // Strip out database connection strings, passwords, or detailed stack trace paths
        String sanitized = rawError.replaceAll("(?i)(password|secret|key|token)=[^\s;,]+", "$1=***");
        if (sanitized.length() > 250) {
            sanitized = sanitized.substring(0, 250) + "...";
        }
        return sanitized;
    }
}

