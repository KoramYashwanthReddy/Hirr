package com.hyrrapp.modules.jobs.authenticity.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportRequest;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportStatusUpdateRequest;
import com.hyrrapp.modules.jobs.authenticity.entity.JobFraudReport;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import com.hyrrapp.modules.jobs.authenticity.repository.JobFraudReportRepository;
import com.hyrrapp.modules.jobs.authenticity.service.JobFraudReportingService;
import com.hyrrapp.modules.jobs.authenticity.service.JobRiskAssessmentService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobFraudReportingServiceImpl implements JobFraudReportingService {

    private final JobFraudReportRepository fraudReportRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobRiskAssessmentService riskAssessmentService;
    private final ModerationReportRepository moderationReportRepository;
    private final Optional<NotificationService> notificationService;
    private final Optional<SuperAdminAuditLogService> auditLogService;

    private static final Set<JobFraudReportStatus> TERMINAL_STATUSES = Set.of(
            JobFraudReportStatus.RESOLVED,
            JobFraudReportStatus.CLOSED,
            JobFraudReportStatus.NOT_SUBSTANTIATED
    );

    @Override
    @Transactional
    public JobFraudReportDto submitReport(Long jobId, Long reporterUserId, String reporterEmail, JobFraudReportRequest request) {
        if (jobId == null) {
            throw new BadRequestException("Job ID must not be null");
        }
        if (request == null || request.getCategory() == null) {
            throw new BadRequestException("Report category is mandatory");
        }
        if (request.getDescription() == null || request.getDescription().trim().length() < 10) {
            throw new BadRequestException("Report description must contain at least 10 characters explaining the issue");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting not found with id: " + jobId));

        // Abuse Prevention: Rate limit to 5 reports per hour per user
        if (reporterUserId != null) {
            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
            long recentReports = fraudReportRepository.countByReporterUserIdAndCreatedAtAfter(reporterUserId, oneHourAgo);
            if (recentReports >= 5) {
                throw new BadRequestException("Report submission limit exceeded (maximum 5 reports per hour). Please try again later.");
            }

            // Deduplication: prevent repeat reports for the same job if an open investigation already exists
            boolean duplicateExists = fraudReportRepository.existsByJobIdAndReporterUserIdAndStatusNotIn(
                    jobId, reporterUserId, TERMINAL_STATUSES);
            if (duplicateExists) {
                throw new BadRequestException("You have already submitted an active report for this job listing. Our trust and safety team is investigating.");
            }
        }

        // Validate safe evidence URL if provided
        if (request.getEvidenceUrl() != null) {
            String urlLower = request.getEvidenceUrl().toLowerCase().trim();
            if (urlLower.contains("javascript:") || urlLower.contains("<script") ||
                urlLower.endsWith(".exe") || urlLower.endsWith(".sh") || urlLower.endsWith(".bat")) {
                throw new BadRequestException("Invalid or unsafe evidence URL provided");
            }
        }

        String reportCode = "FRD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        JobFraudReport report = JobFraudReport.builder()
                .reportCode(reportCode)
                .jobId(jobId)
                .reporterUserId(reporterUserId)
                .reporterEmail(reporterEmail != null ? reporterEmail : "user-" + reporterUserId)
                .category(request.getCategory())
                .description(request.getDescription().trim())
                .evidenceUrl(request.getEvidenceUrl() != null ? request.getEvidenceUrl().trim() : null)
                .status(JobFraudReportStatus.SUBMITTED)
                .build();

        JobFraudReport saved = fraudReportRepository.save(report);
        log.info("Fraud report {} created for job {} by user {}", reportCode, jobId, reporterUserId);

        // Re-assess job risk in real time upon substantiated/suspicious report intake
        try {
            riskAssessmentService.assessJobRisk(jobId, "FRAUD_REPORT_SUBMITTED: " + request.getCategory().name());
        } catch (Exception ex) {
            log.warn("Failed to trigger automatic risk re-assessment on fraud report: {}", ex.getMessage());
        }

        // Bridge to existing Super Admin ModerationReport queue for platform oversight
        try {
            ModerationReport modReport = ModerationReport.builder()
                    .reportCode(reportCode)
                    .targetType("JOB")
                    .targetId(jobId)
                    .targetTitle(job.getTitle() != null ? job.getTitle() : "Job Posting #" + jobId)
                    .reporter(reporterEmail != null ? reporterEmail : "user-" + reporterUserId)
                    .reason(request.getCategory().name())
                    .details(request.getDescription())
                    .evidence(request.getEvidenceUrl())
                    .status("PENDING")
                    .build();
            moderationReportRepository.save(modReport);
        } catch (Exception ex) {
            log.warn("Failed to bridge fraud report to moderation_reports: {}", ex.getMessage());
        }

        auditSafe("JOB_FRAUD_REPORTED",
                "Fraud report " + reportCode + " filed against Job #" + jobId + " (" + request.getCategory() + ")",
                "JOB", jobId, reporterEmail != null ? reporterEmail : "user-" + reporterUserId);

        return mapToDto(saved, job);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobFraudReportDto> getMyReports(Long reporterUserId, Pageable pageable) {
        if (reporterUserId == null) {
            throw new BadRequestException("Reporter user ID must not be null");
        }
        Page<JobFraudReport> page = fraudReportRepository.findByReporterUserIdOrderByCreatedAtDesc(reporterUserId, pageable);
        return PageResponse.<JobFraudReportDto>builder()
                .content(page.getContent().stream().map(r -> {
                    JobPosting j = jobPostingRepository.findById(r.getJobId()).orElse(null);
                    return mapToDto(r, j);
                }).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobFraudReportDto> getMyReports(Long reporterUserId) {
        if (reporterUserId == null) {
            throw new BadRequestException("Reporter user ID must not be null");
        }
        return fraudReportRepository.findByReporterUserIdOrderByCreatedAtDesc(reporterUserId).stream()
                .map(r -> {
                    JobPosting j = jobPostingRepository.findById(r.getJobId()).orElse(null);
                    return mapToDto(r, j);
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobFraudReportDto> getReportsQueue(JobFraudReportStatus status, JobFraudReportCategory category,
                                                           Long jobId, String query, Pageable pageable) {
        Page<JobFraudReport> page = fraudReportRepository.findFiltered(status, category, jobId, query, pageable);
        return PageResponse.<JobFraudReportDto>builder()
                .content(page.getContent().stream().map(r -> {
                    JobPosting j = jobPostingRepository.findById(r.getJobId()).orElse(null);
                    return mapToDto(r, j);
                }).toList())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public JobFraudReportDto getReportById(Long reportId) {
        JobFraudReport report = fraudReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("JobFraudReport not found with id: " + reportId));
        JobPosting job = jobPostingRepository.findById(report.getJobId()).orElse(null);
        return mapToDto(report, job);
    }

    @Override
    @Transactional
    public JobFraudReportDto updateReportStatus(Long reportId, JobFraudReportStatusUpdateRequest request, String reviewerEmail) {
        if (reportId == null) {
            throw new BadRequestException("Report ID must not be null");
        }
        if (request == null || request.getStatus() == null) {
            throw new BadRequestException("Status update payload is mandatory");
        }

        JobFraudReport report = fraudReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("JobFraudReport not found with id: " + reportId));

        report.setStatus(request.getStatus());
        if (request.getAssignedTo() != null) {
            report.setAssignedTo(request.getAssignedTo());
        }
        if (request.getResolutionCategory() != null) {
            report.setResolutionCategory(request.getResolutionCategory());
        }
        if (request.getReviewerNotes() != null) {
            report.setReviewerNotes(request.getReviewerNotes());
        }

        if (request.getStatus() == JobFraudReportStatus.RESOLVED ||
            request.getStatus() == JobFraudReportStatus.SUBSTANTIATED ||
            request.getStatus() == JobFraudReportStatus.NOT_SUBSTANTIATED ||
            request.getStatus() == JobFraudReportStatus.CLOSED) {
            report.setResolvedBy(reviewerEmail != null ? reviewerEmail : "moderator");
            report.setResolvedAt(LocalDateTime.now());
        }

        JobFraudReport saved = fraudReportRepository.save(report);
        JobPosting job = jobPostingRepository.findById(saved.getJobId()).orElse(null);

        // Notify reporter of status update
        notifyReporter(saved);

        auditSafe("JOB_FRAUD_REPORT_STATUS_UPDATED",
                "Fraud report " + report.getReportCode() + " status transitioned to " + request.getStatus() + " by " + reviewerEmail,
                "JOB_REPORT", report.getId(), reviewerEmail);

        return mapToDto(saved, job);
    }

    private void notifyReporter(JobFraudReport report) {
        if (notificationService.isEmpty() || report.getReporterUserId() == null) {
            return;
        }
        try {
            String title = "Job Report Update: " + report.getReportCode();
            String message = "Your report " + report.getReportCode() + " has been updated to: " + report.getStatus().name() +
                             ". Thank you for helping keep our recruitment community safe.";

            notificationService.get().createNotification(CreateNotificationCommand.builder()
                    .userId(report.getReporterUserId())
                    .type(NotificationType.JOB_REPORT_UPDATE)
                    .title(title)
                    .message(message)
                    .relatedResourceType(RelatedResourceType.JOB)
                    .relatedResourceId(report.getJobId())
                    .idempotencyKey("rep-status-" + report.getId() + "-" + report.getStatus().name())
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to notify reporter: {}", ex.getMessage());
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
                    AuditSeverity.MEDIUM,
                    "SUCCESS",
                    null,
                    "{\"reportId\":" + targetId + ",\"action\":\"" + action + "\"}"
            );
        } catch (Exception ex) {
            log.warn("Failed to audit fraud report event: {}", ex.getMessage());
        }
    }

    private JobFraudReportDto mapToDto(JobFraudReport r, JobPosting job) {
        String jobTitle = (job != null && job.getTitle() != null) ? job.getTitle() : "Job #" + r.getJobId();
        String companyName = (job != null && job.getCompany() != null) ? job.getCompany() : "Unknown";

        return JobFraudReportDto.builder()
                .id(r.getId())
                .reportCode(r.getReportCode())
                .jobId(r.getJobId())
                .jobTitle(jobTitle)
                .companyName(companyName)
                .reporterUserId(r.getReporterUserId())
                .reporterEmail(r.getReporterEmail())
                .category(r.getCategory())
                .description(r.getDescription())
                .evidenceUrl(r.getEvidenceUrl())
                .status(r.getStatus())
                .assignedTo(r.getAssignedTo())
                .resolutionCategory(r.getResolutionCategory())
                .reviewerNotes(r.getReviewerNotes())
                .resolvedBy(r.getResolvedBy())
                .resolvedAt(r.getResolvedAt())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}
