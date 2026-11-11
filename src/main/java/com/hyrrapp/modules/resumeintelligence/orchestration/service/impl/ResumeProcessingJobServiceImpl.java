package com.hyrrapp.modules.resumeintelligence.orchestration.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingAttemptDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.engine.ResumeProcessingOrchestratorImpl;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingQueueService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ResumeProcessingJobServiceImpl implements ResumeProcessingJobService {

    private final ResumeProcessingJobRepository jobRepository;
    private final ResumeProcessingStageRepository stageRepository;
    private final ResumeProcessingAttemptRepository attemptRepository;
    private final ResumeProcessingQueueService queueService;
    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionService resumeVersionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService quotaService;

    public void setQuotaService(com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService quotaService) {
        this.quotaService = quotaService;
    }

    public ResumeProcessingJobServiceImpl(
            ResumeProcessingJobRepository jobRepository,
            ResumeProcessingStageRepository stageRepository,
            ResumeProcessingAttemptRepository attemptRepository,
            ResumeProcessingQueueService queueService,
            UserDocumentRepository userDocumentRepository,
            UserRepository userRepository,
            ResumeVersionService resumeVersionService) {
        this.jobRepository = jobRepository;
        this.stageRepository = stageRepository;
        this.attemptRepository = attemptRepository;
        this.queueService = queueService;
        this.userDocumentRepository = userDocumentRepository;
        this.userRepository = userRepository;
        this.resumeVersionService = resumeVersionService;
    }

    @Override
    @Transactional
    public ResumeProcessingJobDto createOrGetJob(UserPrincipal principal, Long documentId, String workflowType) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // Check if there is already an active job for this document
        Optional<ResumeProcessingJobEntity> latestOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(doc.getId());
        if (latestOpt.isPresent()) {
            ResumeProcessingJobEntity existing = latestOpt.get();
            if (existing.getStatus() == ProcessingJobStatus.QUEUED
                    || existing.getStatus() == ProcessingJobStatus.RUNNING
                    || existing.getStatus() == ProcessingJobStatus.RETRY_WAIT) {
                log.info("Found existing active processing job {} in status {}", existing.getId(), existing.getStatus());
                return enrichJobDto(existing);
            }
        }

        // Initialize new processing job
        String jobKey = "job_" + doc.getId() + "_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);

        // Module 17: Concurrency-safe quota reservation before creating job
        if (quotaService != null) {
            quotaService.reserveQuota(principal, com.hyrrapp.modules.resumeintelligence.quota.dto.ReserveQuotaRequest.builder()
                    .documentId(doc.getId())
                    .resumeVersionId(version != null ? version.getId() : null)
                    .jobKey(jobKey)
                    .build());
        }

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .jobKey(jobKey)
                .document(doc)
                .resumeVersion(version)
                .candidate(user)
                .workflowType(workflowType != null && !workflowType.isBlank() ? workflowType : "STANDARD_PIPELINE")
                .status(ProcessingJobStatus.QUEUED)
                .progressPercentage(0)
                .totalStagesCount(12)
                .completedStagesCount(0)
                .retryCount(0)
                .maxRetries(3)
                .isCancelled(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ResumeProcessingJobEntity savedJob = jobRepository.saveAndFlush(job);

        // Create the 12 stages in sequence
        for (ProcessingStageType stageType : ProcessingStageType.values()) {
            ResumeProcessingStageEntity stage = ResumeProcessingStageEntity.builder()
                    .job(savedJob)
                    .stageType(stageType)
                    .sequenceOrder(stageType.getSequenceOrder())
                    .status(stageType.getSequenceOrder() == 1 ? ProcessingStageStatus.READY : ProcessingStageStatus.PENDING)
                    .retryCount(0)
                    .durationMs(0L)
                    .prerequisitesJson(stageType.getPrerequisites().toString())
                    .build();
            stageRepository.save(stage);
        }
        stageRepository.flush();

        // Enqueue asynchronously
        queueService.enqueueJob(savedJob.getId());

        return enrichJobDto(savedJob);
    }

    @Override
    @Transactional
    public ResumeProcessingJobDto createCreditBackedJob(
            UserPrincipal principal,
            Long documentId,
            String workflowType,
            String preAllocatedJobKey,
            String creditOperationReference,
            String billingMode,
            String creditReservationReference
    ) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeProcessingJobEntity> latestOpt = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(doc.getId());
        if (latestOpt.isPresent()) {
            ResumeProcessingJobEntity existing = latestOpt.get();
            if (existing.getStatus() == ProcessingJobStatus.QUEUED
                    || existing.getStatus() == ProcessingJobStatus.RUNNING
                    || existing.getStatus() == ProcessingJobStatus.RETRY_WAIT) {
                log.info("Found existing active processing job {} in status {}", existing.getId(), existing.getStatus());
                return enrichJobDto(existing);
            }
        }

        String jobKey = (preAllocatedJobKey != null && !preAllocatedJobKey.isBlank())
                ? preAllocatedJobKey
                : "job_" + doc.getId() + "_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .jobKey(jobKey)
                .document(doc)
                .resumeVersion(version)
                .candidate(user)
                .workflowType(workflowType != null && !workflowType.isBlank() ? workflowType : "STANDARD_PIPELINE")
                .status(ProcessingJobStatus.QUEUED)
                .progressPercentage(0)
                .totalStagesCount(12)
                .completedStagesCount(0)
                .retryCount(0)
                .maxRetries(3)
                .isCancelled(false)
                .creditOperationReference(creditOperationReference)
                .billingMode(billingMode != null ? billingMode : "CREDIT_PAID")
                .creditReservationReference(creditReservationReference)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ResumeProcessingJobEntity savedJob = jobRepository.saveAndFlush(job);

        for (ProcessingStageType stageType : ProcessingStageType.values()) {
            ResumeProcessingStageEntity stage = ResumeProcessingStageEntity.builder()
                    .job(savedJob)
                    .stageType(stageType)
                    .sequenceOrder(stageType.getSequenceOrder())
                    .status(stageType.getSequenceOrder() == 1 ? ProcessingStageStatus.READY : ProcessingStageStatus.PENDING)
                    .retryCount(0)
                    .durationMs(0L)
                    .prerequisitesJson(stageType.getPrerequisites().toString())
                    .build();
            stageRepository.save(stage);
        }
        stageRepository.flush();

        queueService.enqueueJob(savedJob.getId());

        return enrichJobDto(savedJob);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingJobDto getJobById(UserPrincipal principal, Long jobId) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        authorizeJobAccess(user, job);
        return enrichJobDto(job);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingJobDto getJobByKey(UserPrincipal principal, String jobKey) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findByJobKey(jobKey)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with key: " + jobKey));

        authorizeJobAccess(user, job);
        return enrichJobDto(job);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProcessingJobDto getLatestJobForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeProcessingJobEntity job = jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(doc.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No processing jobs found for document ID: " + documentId));

        authorizeJobAccess(user, job);
        return enrichJobDto(job);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeProcessingStageDto> getStagesForJob(UserPrincipal principal, Long jobId) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        authorizeJobAccess(user, job);
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(jobId);
        return stages.stream().map(ResumeProcessingOrchestratorImpl::mapStageToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeProcessingAttemptDto> getAttemptsForJob(UserPrincipal principal, Long jobId) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        authorizeJobAccess(user, job);
        List<ResumeProcessingAttemptEntity> attempts = attemptRepository.findByJobIdOrderByExecutedAtDesc(jobId);
        return attempts.stream().map(this::mapAttemptToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ResumeProcessingJobDto retryJob(UserPrincipal principal, Long jobId) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        authorizeJobAccess(user, job);

        if (!job.getStatus().canBeRetried()) {
            throw new BadRequestException("Job " + jobId + " cannot be retried in state: " + job.getStatus());
        }

        job.setStatus(ProcessingJobStatus.QUEUED);
        job.setCancelled(false);
        job.setLastErrorCategory(null);
        job.setLastErrorMessage(null);
        job.setNextRetryAt(null);
        job.setCompletedAt(null);
        jobRepository.saveAndFlush(job);

        // Reset non-completed stages to PENDING or READY
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(jobId);
        for (ResumeProcessingStageEntity s : stages) {
            if (s.getStatus() != ProcessingStageStatus.COMPLETED && s.getStatus() != ProcessingStageStatus.SKIPPED) {
                s.setStatus(ProcessingStageStatus.PENDING);
                s.setErrorMessage(null);
                stageRepository.save(s);
            }
        }
        stageRepository.flush();

        queueService.enqueueJob(job.getId());
        return enrichJobDto(job);
    }

    @Override
    @Transactional
    public ResumeProcessingJobDto cancelJob(UserPrincipal principal, Long jobId) {
        User user = resolveUser(principal);
        ResumeProcessingJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume processing job not found with ID: " + jobId));

        authorizeJobAccess(user, job);

        if (!job.getStatus().canBeCancelled()) {
            throw new BadRequestException("Job " + jobId + " cannot be cancelled in state: " + job.getStatus());
        }

        job.setStatus(ProcessingJobStatus.CANCELLED);
        job.setCancelled(true);
        job.setCompletedAt(LocalDateTime.now());
        jobRepository.saveAndFlush(job);

        // Module 17: Release reserved quota on cancellation
        if (quotaService != null) {
            quotaService.releaseReservation(job.getJobKey(), "Job cancelled by candidate");
        }

        // Mark any pending or running stages as cancelled
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(jobId);
        for (ResumeProcessingStageEntity s : stages) {
            if (s.getStatus() == ProcessingStageStatus.PENDING || s.getStatus() == ProcessingStageStatus.READY
                    || s.getStatus() == ProcessingStageStatus.RUNNING || s.getStatus() == ProcessingStageStatus.RETRY_WAIT) {
                s.setStatus(ProcessingStageStatus.CANCELLED);
                stageRepository.save(s);
            }
        }
        stageRepository.flush();

        return enrichJobDto(job);
    }

    private ResumeProcessingJobDto enrichJobDto(ResumeProcessingJobEntity job) {
        ResumeProcessingJobDto dto = ResumeProcessingOrchestratorImpl.mapJobToDto(job);
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(job.getId());
        dto.setStages(stages.stream().map(ResumeProcessingOrchestratorImpl::mapStageToDto).collect(Collectors.toList()));

        List<ResumeProcessingAttemptEntity> attempts = attemptRepository.findByJobIdOrderByExecutedAtDesc(job.getId());
        dto.setAttempts(attempts.stream().map(this::mapAttemptToDto).collect(Collectors.toList()));
        return dto;
    }

    private ResumeProcessingAttemptDto mapAttemptToDto(ResumeProcessingAttemptEntity a) {
        if (a == null) return null;
        return ResumeProcessingAttemptDto.builder()
                .id(a.getId())
                .jobId(a.getJob() != null ? a.getJob().getId() : null)
                .stageType(a.getStageType())
                .attemptNumber(a.getAttemptNumber())
                .status(a.getStatus())
                .errorCategory(a.getErrorCategory())
                .errorMessage(a.getErrorMessage())
                .durationMs(a.getDurationMs())
                .workerId(a.getWorkerId())
                .executedAt(a.getExecutedAt())
                .build();
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume processing");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found in repository"));
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with id: " + documentId));

        if (doc.getUser() == null || !doc.getUser().getId().equals(user.getId())) {
            log.warn("Access denied: User [{}] attempted to access resume [{}] belonging to [{}]",
                    user.getId(), documentId, doc.getUser() != null ? doc.getUser().getId() : null);
            throw new AccessDeniedException("You do not have permission to access this resume");
        }

        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new BadRequestException("Resume document is inactive or marked for deletion");
        }

        return doc;
    }

    private void authorizeJobAccess(User user, ResumeProcessingJobEntity job) {
        if (job.getCandidate() == null || !job.getCandidate().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access job ID: " + job.getId());
        }
    }

    private void validateScanStatus(UserDocument doc) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                throw new BadRequestException("Document " + doc.getId() + " scan status is " + scan + "; cannot be processed");
            }
        }
    }
}
