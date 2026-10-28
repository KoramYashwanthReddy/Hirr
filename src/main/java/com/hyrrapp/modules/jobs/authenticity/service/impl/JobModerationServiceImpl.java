package com.hyrrapp.modules.jobs.authenticity.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.authenticity.dto.JobModerationDecisionDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobRiskOverrideRequest;
import com.hyrrapp.modules.jobs.authenticity.enums.JobModerationActionType;
import com.hyrrapp.modules.jobs.authenticity.repository.JobRiskAssessmentRepository;
import com.hyrrapp.modules.jobs.authenticity.service.JobModerationService;
import com.hyrrapp.modules.jobs.authenticity.service.JobRiskAssessmentService;
import com.hyrrapp.modules.jobs.dto.JobDtoMapper;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobModerationServiceImpl implements JobModerationService {

    private final JobPostingRepository jobPostingRepository;
    private final JobRiskAssessmentService riskAssessmentService;
    private final JobRiskAssessmentRepository riskAssessmentRepository;
    private final Optional<NotificationService> notificationService;
    private final Optional<SuperAdminAuditLogService> auditLogService;

    @Override
    @Transactional
    public JobResponse takeModerationDecision(Long jobId, JobModerationDecisionDto decision, String actorEmail) {
        if (jobId == null) {
            throw new BadRequestException("Job ID must not be null");
        }
        if (decision == null || decision.getAction() == null) {
            throw new BadRequestException("Moderation action is mandatory");
        }
        if (decision.getReason() == null || decision.getReason().trim().isEmpty()) {
            throw new BadRequestException("Decision reason is mandatory");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

        JobModerationActionType action = decision.getAction();
        String reason = decision.getReason().trim();
        log.info("Moderator {} applying action {} on job id={}", actorEmail, action, jobId);

        LocalDateTime now = LocalDateTime.now();

        switch (action) {
            case ALLOW_PUBLICATION -> {
                job.setApprovalStatus("APPROVED");
                job.setApprovedBy(actorEmail);
                job.setApprovedAt(now);
                if ("PAUSED".equalsIgnoreCase(job.getStatus()) || "PENDING_APPROVAL".equalsIgnoreCase(job.getStatus())) {
                    job.setStatus("ACTIVE");
                }
                job.setApprovalNotes("Cleared by moderator (" + actorEmail + "): " + reason);
                overrideLatestRiskAssessment(jobId, actorEmail, reason);
            }
            case REQUIRE_VERIFICATION -> {
                job.setApprovalStatus("PENDING_APPROVAL");
                job.setStatus("PAUSED");
                job.setPausedAt(now);
                job.setApprovalNotes("Employer verification required before publication: " + reason);
            }
            case PAUSE_LISTING -> {
                job.setStatus("PAUSED");
                job.setPausedAt(now);
                job.setApprovalNotes("Listing paused by moderation: " + reason);
            }
            case REJECT_LISTING -> {
                job.setStatus("REJECTED");
                job.setApprovalStatus("REJECTED");
                job.setCloseReason(reason);
                job.setApprovalNotes("Rejected by moderation: " + reason);
            }
            case REMOVE_LISTING -> {
                job.setStatus("CLOSED");
                job.setClosedAt(now);
                job.setCloseReason("Removed due to policy violation: " + reason);
                job.setApprovalNotes("Removed by moderation: " + reason);
            }
            case RESTORE_LISTING -> {
                job.setStatus("ACTIVE");
                job.setApprovalStatus("APPROVED");
                job.setCloseReason(null);
                job.setApprovalNotes("Restored by moderator (" + actorEmail + "): " + reason);
                overrideLatestRiskAssessment(jobId, actorEmail, "Restored listing: " + reason);
            }
            case ESCALATE -> {
                job.setApprovalNotes("Escalated to Super Admin Platform Operations by " + actorEmail + ": " + reason);
            }
        }

        job.setUpdatedAt(now);
        JobPosting saved = jobPostingRepository.save(job);

        // Notify employer / poster
        notifyJobOwner(saved, action, reason);

        auditSafe("JOB_MODERATION_" + action.name(),
                "Moderation action " + action.name() + " executed on Job #" + jobId + " (" + saved.getTitle() + "): " + reason,
                "JOB", jobId, actorEmail);

        return JobDtoMapper.toResponse(saved);
    }

    private void overrideLatestRiskAssessment(Long jobId, String actorEmail, String reason) {
        try {
            riskAssessmentRepository.findTopByJobIdOrderByAssessmentTimestampDesc(jobId).ifPresent(assessment -> {
                riskAssessmentService.overrideAssessment(assessment.getId(),
                        JobRiskOverrideRequest.builder().reason(reason).build(),
                        actorEmail);
            });
        } catch (Exception ex) {
            log.warn("Failed to override risk assessment on moderation approval: {}", ex.getMessage());
        }
    }

    private void notifyJobOwner(JobPosting job, JobModerationActionType action, String reason) {
        if (notificationService.isEmpty() || job.getUserId() == null) {
            return;
        }
        try {
            String title = "Moderation Update for Job: " + job.getTitle();
            String message = "Your job listing '" + job.getTitle() + "' has received a moderation decision: " + action.name() +
                             ". Reason: " + reason;

            notificationService.get().createNotification(CreateNotificationCommand.builder()
                    .userId(job.getUserId())
                    .type(NotificationType.JOB_MODERATION_ACTION)
                    .title(title)
                    .message(message)
                    .relatedResourceType(RelatedResourceType.JOB)
                    .relatedResourceId(job.getId())
                    .idempotencyKey("mod-action-" + job.getId() + "-" + action.name() + "-" + System.currentTimeMillis() / 60000)
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to notify job owner: {}", ex.getMessage());
        }
    }

    private void auditSafe(String action, String details, String targetType, Long targetId, String actorEmail) {
        if (auditLogService.isEmpty()) return;
        try {
            auditLogService.get().logAction(
                    null,
                    actorEmail,
                    targetId,
                    null,
                    action,
                    details,
                    targetType,
                    AuditSeverity.HIGH,
                    "SUCCESS",
                    null,
                    "{\"jobId\":" + targetId + ",\"action\":\"" + action + "\"}"
            );
        } catch (Exception ex) {
            log.warn("Failed to audit moderation action: {}", ex.getMessage());
        }
    }
}
