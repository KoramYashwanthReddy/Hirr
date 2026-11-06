package com.hyrrapp.modules.resumeintelligence.orchestration.engine;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.orchestration.event.ResumeProcessingJobEvent;
import com.hyrrapp.modules.resumeintelligence.orchestration.event.ResumeProcessingStageEvent;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingAttemptRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingStageRepository;
import com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.quota.service.ResumeParsingQuotaService;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.user.entity.UserDocument;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Component
public class ResumeProcessingOrchestratorImpl implements ResumeProcessingOrchestrator {

    private final ResumeProcessingJobRepository jobRepository;
    private final ResumeProcessingStageRepository stageRepository;
    private final ResumeProcessingAttemptRepository attemptRepository;
    private final ApplicationEventPublisher eventPublisher;

    private final ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider;
    private final ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider;
    private final ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider;
    private final ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider;
    private final ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;
    private final ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;
    private final ObjectProvider<ResumeExtractionProvenanceService> provenanceServiceProvider;
    private final ObjectProvider<ResumeParsingQuotaService> quotaServiceProvider;

    public ResumeProcessingOrchestratorImpl(
            ResumeProcessingJobRepository jobRepository,
            ResumeProcessingStageRepository stageRepository,
            ResumeProcessingAttemptRepository attemptRepository,
            ApplicationEventPublisher eventPublisher,
            ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider,
            ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider,
            ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider,
            ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider,
            ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider,
            ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider,
            ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider,
            ObjectProvider<ResumeExtractionProvenanceService> provenanceServiceProvider) {
        this(jobRepository, stageRepository, attemptRepository, eventPublisher,
                textExtractionServiceProvider, formatCompatibilityServiceProvider,
                sectionRecognitionServiceProvider, contactExtractionServiceProvider,
                experienceExtractionServiceProvider, qualificationsExtractionServiceProvider,
                skillCanonicalizationServiceProvider, timelineServiceProvider,
                qualityServiceProvider, provenanceServiceProvider, null);
    }

    @Autowired
    public ResumeProcessingOrchestratorImpl(
            ResumeProcessingJobRepository jobRepository,
            ResumeProcessingStageRepository stageRepository,
            ResumeProcessingAttemptRepository attemptRepository,
            ApplicationEventPublisher eventPublisher,
            ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider,
            ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider,
            ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider,
            ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider,
            ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider,
            ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider,
            ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider,
            ObjectProvider<ResumeExtractionProvenanceService> provenanceServiceProvider,
            ObjectProvider<ResumeParsingQuotaService> quotaServiceProvider) {
        this.jobRepository = jobRepository;
        this.stageRepository = stageRepository;
        this.attemptRepository = attemptRepository;
        this.eventPublisher = eventPublisher;
        this.textExtractionServiceProvider = textExtractionServiceProvider;
        this.formatCompatibilityServiceProvider = formatCompatibilityServiceProvider;
        this.sectionRecognitionServiceProvider = sectionRecognitionServiceProvider;
        this.contactExtractionServiceProvider = contactExtractionServiceProvider;
        this.experienceExtractionServiceProvider = experienceExtractionServiceProvider;
        this.qualificationsExtractionServiceProvider = qualificationsExtractionServiceProvider;
        this.skillCanonicalizationServiceProvider = skillCanonicalizationServiceProvider;
        this.timelineServiceProvider = timelineServiceProvider;
        this.qualityServiceProvider = qualityServiceProvider;
        this.provenanceServiceProvider = provenanceServiceProvider;
        this.quotaServiceProvider = quotaServiceProvider;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void executeJob(Long jobId, String workerId) {
        Optional<ResumeProcessingJobEntity> optionalJob = jobRepository.findById(jobId);
        if (optionalJob.isEmpty()) {
            log.warn("Cannot execute processing job {}: job not found", jobId);
            return;
        }

        ResumeProcessingJobEntity job = optionalJob.get();
        if (job.isCancelled() || job.getStatus() == ProcessingJobStatus.CANCELLED) {
            log.info("Processing job {} is cancelled. Skipping execution.", jobId);
            return;
        }

        if (job.getStatus() == ProcessingJobStatus.COMPLETED) {
            log.info("Processing job {} is already completed. Skipping execution.", jobId);
            return;
        }

        // Transition to RUNNING if queued or in retry wait
        ProcessingJobStatus prevStatus = job.getStatus();
        job.setStatus(ProcessingJobStatus.RUNNING);
        job.setLeaseWorkerId(workerId);
        job.setLeaseExpiresAt(LocalDateTime.now().plusMinutes(5));
        if (job.getStartedAt() == null) {
            job.setStartedAt(LocalDateTime.now());
        }
        job = jobRepository.saveAndFlush(job);
        publishJobEvent(job, prevStatus, ProcessingJobStatus.RUNNING);

        executeNextReadyStages(job, workerId);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void executeNextReadyStages(ResumeProcessingJobEntity job, String workerId) {
        List<ResumeProcessingStageEntity> stages = stageRepository.findByJobIdOrderBySequenceOrderAsc(job.getId());
        Map<ProcessingStageType, ResumeProcessingStageEntity> stageMap = new EnumMap<>(ProcessingStageType.class);
        for (ResumeProcessingStageEntity s : stages) {
            stageMap.put(s.getStageType(), s);
        }

        User candidate = job.getCandidate();
        UserDocument doc = job.getDocument();
        UserPrincipal principal = candidate != null ? UserPrincipal.create(candidate) : null;
        Long docId = doc != null ? doc.getId() : null;

        for (ResumeProcessingStageEntity stage : stages) {
            // Cooperative cancellation check before each stage
            if (isJobCancelled(job.getId())) {
                log.info("Job {} cancelled cooperatively before stage {}", job.getId(), stage.getStageType());
                markJobCancelled(job);
                return;
            }

            // Skip already completed or skipped stages
            if (stage.getStatus() == ProcessingStageStatus.COMPLETED || stage.getStatus() == ProcessingStageStatus.SKIPPED) {
                continue;
            }

            // Check prerequisites
            if (!arePrerequisitesSatisfied(stage, stageMap)) {
                log.debug("Prerequisites not yet satisfied for stage {} of job {}", stage.getStageType(), job.getId());
                return;
            }

            // Execute stage
            boolean success = executeSingleStage(job, stage, principal, docId, workerId);
            if (!success) {
                // If stage failed, execution stops. Job was already updated in executeSingleStage.
                return;
            }
        }

        // Check if all stages completed
        boolean allFinished = true;
        int completedCount = 0;
        for (ResumeProcessingStageEntity s : stages) {
            if (s.getStatus() == ProcessingStageStatus.COMPLETED || s.getStatus() == ProcessingStageStatus.SKIPPED) {
                completedCount++;
            } else {
                allFinished = false;
            }
        }

        job.setCompletedStagesCount(completedCount);
        int percentage = job.getTotalStagesCount() > 0 ? (completedCount * 100) / job.getTotalStagesCount() : 0;
        if (allFinished) {
            percentage = 100;
            job.setStatus(ProcessingJobStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            job.setProgressPercentage(100);
            job.setCurrentStage(null);
            jobRepository.saveAndFlush(job);
            publishJobEvent(job, ProcessingJobStatus.RUNNING, ProcessingJobStatus.COMPLETED);
            log.info("Processing job {} completed all {} stages successfully", job.getId(), stages.size());

            // Commit reserved quota
            ResumeParsingQuotaService quotaService = quotaServiceProvider != null ? quotaServiceProvider.getIfAvailable() : null;
            if (quotaService != null && job.getJobKey() != null) {
                try {
                    quotaService.commitReservation(job.getJobKey());
                } catch (Exception e) {
                    log.error("Failed to commit quota reservation for job {}", job.getJobKey(), e);
                }
            }
        } else {
            job.setProgressPercentage(percentage);
            jobRepository.saveAndFlush(job);
        }
    }

    private boolean executeSingleStage(ResumeProcessingJobEntity job, ResumeProcessingStageEntity stage,
                                       UserPrincipal principal, Long docId, String workerId) {
        ProcessingStageStatus prevStageStatus = stage.getStatus();
        stage.setStatus(ProcessingStageStatus.RUNNING);
        stage.setStartedAt(LocalDateTime.now());
        stageRepository.saveAndFlush(stage);

        job.setCurrentStage(stage.getStageType());
        job.setLeaseExpiresAt(LocalDateTime.now().plusMinutes(5));
        jobRepository.saveAndFlush(job);

        publishStageEvent(job.getId(), stage, prevStageStatus, ProcessingStageStatus.RUNNING);

        long startTime = System.currentTimeMillis();
        try {
            dispatchStageLogic(stage.getStageType(), principal, docId);

            long duration = System.currentTimeMillis() - startTime;
            stage.setStatus(ProcessingStageStatus.COMPLETED);
            stage.setCompletedAt(LocalDateTime.now());
            stage.setDurationMs(duration);
            stage.setErrorMessage(null);
            stageRepository.saveAndFlush(stage);

            recordAttempt(job, stage.getStageType(), ProcessingStageStatus.COMPLETED, null, null, duration, workerId);
            publishStageEvent(job.getId(), stage, ProcessingStageStatus.RUNNING, ProcessingStageStatus.COMPLETED);

            // Update completed count and progress percentage
            job.setCompletedStagesCount(job.getCompletedStagesCount() + 1);
            int percentage = job.getTotalStagesCount() > 0 ? (job.getCompletedStagesCount() * 100) / job.getTotalStagesCount() : 0;
            if (stage.getStageType() == ProcessingStageType.FINALIZATION) {
                percentage = 100;
            }
            job.setProgressPercentage(percentage);
            jobRepository.saveAndFlush(job);

            return true;
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            FailureCategory category = FailureCategory.classify(ex);
            String errorMsg = ex.getMessage() != null && ex.getMessage().length() > 950
                    ? ex.getMessage().substring(0, 950) + "..."
                    : (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());

            log.warn("Processing stage {} of job {} failed: [{}] {}", stage.getStageType(), job.getId(), category, errorMsg);

            stage.setDurationMs(duration);
            stage.setErrorMessage(errorMsg);
            recordAttempt(job, stage.getStageType(), ProcessingStageStatus.FAILED, category, errorMsg, duration, workerId);

            boolean retryable = category.isRetryable() && (job.getRetryCount() < job.getMaxRetries());
            if (retryable) {
                stage.setStatus(ProcessingStageStatus.RETRY_WAIT);
                stage.setRetryCount(stage.getRetryCount() + 1);
                stageRepository.saveAndFlush(stage);

                int nextRetryNumber = job.getRetryCount() + 1;
                long backoffSeconds = (long) Math.min(300, Math.pow(2, nextRetryNumber) * 3) + (long) (Math.random() * 2);

                ProcessingJobStatus prevJobStatus = job.getStatus();
                job.setStatus(ProcessingJobStatus.RETRY_WAIT);
                job.setRetryCount(nextRetryNumber);
                job.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
                job.setLastErrorCategory(category);
                job.setLastErrorMessage(errorMsg);
                jobRepository.saveAndFlush(job);

                publishStageEvent(job.getId(), stage, ProcessingStageStatus.RUNNING, ProcessingStageStatus.RETRY_WAIT);
                publishJobEvent(job, prevJobStatus, ProcessingJobStatus.RETRY_WAIT);
            } else {
                stage.setStatus(ProcessingStageStatus.FAILED);
                stageRepository.saveAndFlush(stage);

                ProcessingJobStatus prevJobStatus = job.getStatus();
                job.setStatus(ProcessingJobStatus.FAILED);
                job.setLastErrorCategory(category);
                job.setLastErrorMessage(errorMsg);
                job.setCompletedAt(LocalDateTime.now());
                jobRepository.saveAndFlush(job);

                publishStageEvent(job.getId(), stage, ProcessingStageStatus.RUNNING, ProcessingStageStatus.FAILED);
                publishJobEvent(job, prevJobStatus, ProcessingJobStatus.FAILED);

                // Release reserved quota on permanent terminal failure
                ResumeParsingQuotaService quotaService = quotaServiceProvider != null ? quotaServiceProvider.getIfAvailable() : null;
                if (quotaService != null && job.getJobKey() != null) {
                    try {
                        quotaService.releaseReservation(job.getJobKey(), "Permanent failure in stage " + stage.getStageType() + ": " + errorMsg);
                    } catch (Exception e) {
                        log.error("Failed to release quota reservation for job {}", job.getJobKey(), e);
                    }
                }
            }

            return false;
        }
    }

    private void dispatchStageLogic(ProcessingStageType stageType, UserPrincipal principal, Long docId) {
        if (principal == null || docId == null) {
            // Null check for detached or mock executions
            return;
        }

        switch (stageType) {
            case INGESTION_VALIDATION -> {
                // Ingestion & document presence validation
                log.debug("Executing INGESTION_VALIDATION for doc {}", docId);
            }
            case TEXT_EXTRACTION -> {
                DocumentTextExtractionService textService = textExtractionServiceProvider.getIfAvailable();
                if (textService != null) {
                    textService.extractResumeText(principal, docId);
                }
            }
            case LAYOUT_ADAPTATION -> {
                ResumeFormatCompatibilityService layoutService = formatCompatibilityServiceProvider.getIfAvailable();
                if (layoutService != null) {
                    layoutService.adaptLayout(principal, docId);
                }
            }
            case SECTION_RECOGNITION -> {
                ResumeSectionRecognitionService sectionService = sectionRecognitionServiceProvider.getIfAvailable();
                if (sectionService != null) {
                    sectionService.recognizeSections(principal, docId);
                }
            }
            case CONTACT_EXTRACTION -> {
                ResumeContactExtractionService contactService = contactExtractionServiceProvider.getIfAvailable();
                if (contactService != null) {
                    contactService.extractContact(principal, docId);
                }
            }
            case EXPERIENCE_EXTRACTION -> {
                ResumeExperienceExtractionService expService = experienceExtractionServiceProvider.getIfAvailable();
                if (expService != null) {
                    expService.extractExperience(principal, docId);
                }
            }
            case QUALIFICATIONS_EXTRACTION -> {
                ResumeQualificationsExtractionService qualService = qualificationsExtractionServiceProvider.getIfAvailable();
                if (qualService != null) {
                    qualService.extractQualifications(principal, docId);
                }
            }
            case SKILL_CANONICALIZATION -> {
                ResumeSkillCanonicalizationService skillService = skillCanonicalizationServiceProvider.getIfAvailable();
                if (skillService != null) {
                    skillService.canonicalizeSkills(principal, docId);
                }
            }
            case TIMELINE_INTELLIGENCE -> {
                ResumeEmploymentTimelineService timelineService = timelineServiceProvider.getIfAvailable();
                if (timelineService != null) {
                    timelineService.calculateTimeline(principal, docId);
                }
            }
            case QUALITY_ASSESSMENT -> {
                ResumeQualityAssessmentService qualityService = qualityServiceProvider.getIfAvailable();
                if (qualityService != null) {
                    qualityService.assessQuality(principal, docId);
                }
            }
            case PROVENANCE_INTEGRATION -> {
                ResumeExtractionProvenanceService provenanceService = provenanceServiceProvider.getIfAvailable();
                if (provenanceService != null) {
                    provenanceService.traceProvenance(principal, docId);
                }
            }
            case FINALIZATION -> {
                log.debug("Executing FINALIZATION stage for doc {}", docId);
            }
        }
    }

    private boolean arePrerequisitesSatisfied(ResumeProcessingStageEntity stage,
                                              Map<ProcessingStageType, ResumeProcessingStageEntity> stageMap) {
        Set<String> prereqs = stage.getStageType().getPrerequisites();
        if (prereqs == null || prereqs.isEmpty()) {
            return true;
        }

        for (String reqName : prereqs) {
            try {
                ProcessingStageType reqType = ProcessingStageType.valueOf(reqName);
                ResumeProcessingStageEntity reqStage = stageMap.get(reqType);
                if (reqStage == null) {
                    return false;
                }
                if (reqStage.getStatus() != ProcessingStageStatus.COMPLETED && reqStage.getStatus() != ProcessingStageStatus.SKIPPED) {
                    return false;
                }
            } catch (IllegalArgumentException e) {
                log.warn("Unknown prerequisite type: {}", reqName);
            }
        }
        return true;
    }

    private boolean isJobCancelled(Long jobId) {
        return jobRepository.findById(jobId)
                .map(j -> j.isCancelled() || j.getStatus() == ProcessingJobStatus.CANCELLED)
                .orElse(true);
    }

    private void markJobCancelled(ResumeProcessingJobEntity job) {
        ProcessingJobStatus prevStatus = job.getStatus();
        job.setStatus(ProcessingJobStatus.CANCELLED);
        job.setCancelled(true);
        job.setCompletedAt(LocalDateTime.now());
        jobRepository.saveAndFlush(job);
        publishJobEvent(job, prevStatus, ProcessingJobStatus.CANCELLED);
    }

    private void recordAttempt(ResumeProcessingJobEntity job, ProcessingStageType stageType,
                               ProcessingStageStatus status, FailureCategory category, String message,
                               long durationMs, String workerId) {
        try {
            int attemptNum = job.getRetryCount() + 1;
            ResumeProcessingAttemptEntity attempt = ResumeProcessingAttemptEntity.builder()
                    .job(job)
                    .stageType(stageType)
                    .attemptNumber(attemptNum)
                    .status(status)
                    .errorCategory(category)
                    .errorMessage(message)
                    .durationMs(durationMs)
                    .workerId(workerId)
                    .executedAt(LocalDateTime.now())
                    .build();
            attemptRepository.saveAndFlush(attempt);
        } catch (Exception ex) {
            log.error("Failed recording processing attempt: {}", ex.getMessage());
        }
    }

    private void publishJobEvent(ResumeProcessingJobEntity job, ProcessingJobStatus prev, ProcessingJobStatus next) {
        try {
            ResumeProcessingJobDto dto = mapJobToDto(job);
            eventPublisher.publishEvent(new ResumeProcessingJobEvent(this, dto, prev, next));
        } catch (Exception ex) {
            log.debug("Error publishing job event: {}", ex.getMessage());
        }
    }

    private void publishStageEvent(Long jobId, ResumeProcessingStageEntity stage, ProcessingStageStatus prev, ProcessingStageStatus next) {
        try {
            ResumeProcessingStageDto dto = mapStageToDto(stage);
            eventPublisher.publishEvent(new ResumeProcessingStageEvent(this, jobId, dto, prev, next));
        } catch (Exception ex) {
            log.debug("Error publishing stage event: {}", ex.getMessage());
        }
    }

    public static ResumeProcessingJobDto mapJobToDto(ResumeProcessingJobEntity job) {
        if (job == null) return null;
        return ResumeProcessingJobDto.builder()
                .id(job.getId())
                .jobKey(job.getJobKey())
                .resumeVersionId(job.getResumeVersion() != null ? job.getResumeVersion().getId() : null)
                .documentId(job.getDocument() != null ? job.getDocument().getId() : null)
                .candidateId(job.getCandidate() != null ? job.getCandidate().getId() : null)
                .workflowType(job.getWorkflowType())
                .status(job.getStatus())
                .currentStage(job.getCurrentStage())
                .progressPercentage(job.getProgressPercentage())
                .totalStagesCount(job.getTotalStagesCount())
                .completedStagesCount(job.getCompletedStagesCount())
                .retryCount(job.getRetryCount())
                .maxRetries(job.getMaxRetries())
                .nextRetryAt(job.getNextRetryAt())
                .lastErrorCategory(job.getLastErrorCategory())
                .lastErrorMessage(job.getLastErrorMessage())
                .isCancelled(job.isCancelled())
                .createdAt(job.getCreatedAt())
                .startedAt(job.getStartedAt())
                .updatedAt(job.getUpdatedAt())
                .completedAt(job.getCompletedAt())
                .build();
    }

    public static ResumeProcessingStageDto mapStageToDto(ResumeProcessingStageEntity s) {
        if (s == null) return null;
        return ResumeProcessingStageDto.builder()
                .id(s.getId())
                .jobId(s.getJob() != null ? s.getJob().getId() : null)
                .stageType(s.getStageType())
                .stageDisplayName(s.getStageType() != null ? s.getStageType().getDisplayName() : null)
                .sequenceOrder(s.getSequenceOrder())
                .status(s.getStatus())
                .retryCount(s.getRetryCount())
                .durationMs(s.getDurationMs())
                .startedAt(s.getStartedAt())
                .completedAt(s.getCompletedAt())
                .errorMessage(s.getErrorMessage())
                .skipReason(s.getSkipReason())
                .prerequisites(s.getStageType() != null ? s.getStageType().getPrerequisites() : Set.of())
                .diagnosticsJson(s.getDiagnosticsJson())
                .build();
    }
}

