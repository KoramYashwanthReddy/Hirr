package com.hyrrapp.modules.resumeintelligence.orchestration.service.impl;

import com.hyrrapp.modules.resumeintelligence.orchestration.engine.ResumeProcessingOrchestrator;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingQueueService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ResumeProcessingQueueServiceImpl implements ResumeProcessingQueueService {

    private final ResumeProcessingJobRepository jobRepository;
    private final ResumeProcessingOrchestrator orchestrator;

    public ResumeProcessingQueueServiceImpl(
            ResumeProcessingJobRepository jobRepository,
            ResumeProcessingOrchestrator orchestrator) {
        this.jobRepository = jobRepository;
        this.orchestrator = orchestrator;
    }

    @Override
    public void enqueueJob(Long jobId) {
        String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);
        log.info("Enqueuing processing job {} with worker ID {}", jobId, workerId);
        executeWorkerAsync(jobId, workerId);
    }

    @Async("resumeProcessingTaskExecutor")
    public void executeWorkerAsync(Long jobId, String workerId) {
        try {
            orchestrator.executeJob(jobId, workerId);
        } catch (Exception ex) {
            log.error("Unhandled exception in worker thread for job {}: {}", jobId, ex.getMessage(), ex);
        }
    }

    @Override
    @Transactional
    public void processQueuedJobs() {
        List<ResumeProcessingJobEntity> queuedJobs = jobRepository.findByStatusOrderByCreatedAtAsc(ProcessingJobStatus.QUEUED);
        for (ResumeProcessingJobEntity job : queuedJobs) {
            if (job.getLeaseExpiresAt() == null || job.getLeaseExpiresAt().isBefore(LocalDateTime.now())) {
                enqueueJob(job.getId());
            }
        }
    }

    @Override
    @Transactional
    public void recoverStaleRunningJobs() {
        LocalDateTime now = LocalDateTime.now();
        List<ResumeProcessingJobEntity> staleJobs = jobRepository.findByStatusAndLeaseExpiresAtBefore(ProcessingJobStatus.RUNNING, now);
        for (ResumeProcessingJobEntity job : staleJobs) {
            log.warn("Recovering stale RUNNING job {} (lease expired at {}). Resuming processing...", job.getId(), job.getLeaseExpiresAt());
            enqueueJob(job.getId());
        }
    }

    @Override
    @Transactional
    public void processRetryJobs() {
        LocalDateTime now = LocalDateTime.now();
        List<ResumeProcessingJobEntity> retryJobs = jobRepository.findByStatusAndNextRetryAtBefore(ProcessingJobStatus.RETRY_WAIT, now);
        for (ResumeProcessingJobEntity job : retryJobs) {
            log.info("Processing RETRY_WAIT job {} (retry timestamp {} elapsed)", job.getId(), job.getNextRetryAt());
            enqueueJob(job.getId());
        }
    }
}

