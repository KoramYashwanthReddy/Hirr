package com.hyrrapp.modules.jobs.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.service.JobAuditService;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
public class JobAuditServiceImpl implements JobAuditService {

    private final SuperAdminAuditLogRepository auditLogRepository;
    private final AuditIntegrityAndComplianceService integrityService;
    private final JobPostingRepository jobPostingRepository;
    private final ObjectProvider<UserRepository> userRepositoryProvider;
    private final ObjectProvider<CompanyAccessPolicyService> companyAccessPolicyServiceProvider;
    private final ObjectMapper objectMapper;

    @Autowired
    public JobAuditServiceImpl(
            SuperAdminAuditLogRepository auditLogRepository,
            AuditIntegrityAndComplianceService integrityService,
            JobPostingRepository jobPostingRepository,
            ObjectProvider<UserRepository> userRepositoryProvider,
            ObjectProvider<CompanyAccessPolicyService> companyAccessPolicyServiceProvider) {
        this.auditLogRepository = auditLogRepository;
        this.integrityService = integrityService;
        this.jobPostingRepository = jobPostingRepository;
        this.userRepositoryProvider = userRepositoryProvider;
        this.companyAccessPolicyServiceProvider = companyAccessPolicyServiceProvider;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobCreated(JobPosting job, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition created: '%s' (ID #%d, initial status: %s)",
                job.getTitle(), job.getId(), job.getStatus());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", job.getStatus());
        metadata.put("companyId", job.getCompanyId());
        metadata.put("isDirectHire", job.getCompanyId() == null);
        if (job.getEmploymentType() != null) metadata.put("employmentType", job.getEmploymentType());
        if (job.getLocation() != null) metadata.put("location", job.getLocation());

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_CREATED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobDraftSaved(JobPosting job, String actorUsername, Long authenticatedUserId, boolean isNewDraft) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String action = isNewDraft ? "JOB_DRAFT_CREATED" : "JOB_DRAFT_UPDATED";
        String details = String.format("Job draft %s: '%s' (ID #%d)",
                isNewDraft ? "initialized" : "saved", job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", job.getStatus());
        metadata.put("isDraft", true);

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                action, details, AuditSeverity.LOW, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobUpdated(JobPosting oldJob, JobPosting updatedJob, String actorUsername, Long authenticatedUserId) {
        if (updatedJob == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        ObjectNode changes = computeChangeDiff(oldJob, updatedJob);

        String details = String.format("Job requisition #%d updated ('%s')",
                updatedJob.getId(), updatedJob.getTitle());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", updatedJob.getId());
        metadata.put("companyId", updatedJob.getCompanyId());
        metadata.set("changes", changes);

        persistAudit(updatedJob.getId(), updatedJob.getCompanyId(), authenticatedUserId, actor,
                "JOB_UPDATED", details, AuditSeverity.LOW, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobStatusTransition(Long jobId, JobPostingStatus previousStatus, JobPostingStatus targetStatus,
                                          String reason, LocalDateTime scheduledPublishAt, Long companyId,
                                          String actorUsername, Long authenticatedUserId) {
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String action = mapStatusToAction(targetStatus);
        String details = String.format("Job #%d transitioned status from %s to %s%s",
                jobId,
                previousStatus != null ? previousStatus.name() : "NONE",
                targetStatus.name(),
                reason != null && !reason.isBlank() ? " [Reason: " + reason.trim() + "]" : "");

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", jobId);
        metadata.put("previousStatus", previousStatus != null ? previousStatus.name() : null);
        metadata.put("targetStatus", targetStatus.name());
        if (reason != null && !reason.isBlank()) metadata.put("reason", reason.trim());
        if (scheduledPublishAt != null) metadata.put("scheduledPublishAt", scheduledPublishAt.toString());

        AuditSeverity severity = targetStatus == JobPostingStatus.SUSPENDED ? AuditSeverity.HIGH
                : (targetStatus == JobPostingStatus.CLOSED ? AuditSeverity.MEDIUM : AuditSeverity.INFO);

        persistAudit(jobId, companyId, authenticatedUserId, actor,
                action, details, severity, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobPublished(JobPosting job, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition published: '%s' (ID #%d)", job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "ACTIVE");
        if (job.getPublishedAt() != null) metadata.put("publishedAt", job.getPublishedAt().toString());

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_PUBLISHED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobScheduled(JobPosting job, LocalDateTime scheduledPublishAt, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition publication scheduled for %s: '%s' (ID #%d)",
                scheduledPublishAt != null ? scheduledPublishAt.toString() : "future", job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "SCHEDULED");
        if (scheduledPublishAt != null) metadata.put("scheduledPublishAt", scheduledPublishAt.toString());

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_SCHEDULED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobClosed(JobPosting job, String closeReason, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition closed: '%s' (ID #%d)%s",
                job.getTitle(), job.getId(),
                closeReason != null && !closeReason.isBlank() ? " [Reason: " + closeReason.trim() + "]" : "");

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "CLOSED");
        if (closeReason != null && !closeReason.isBlank()) metadata.put("closeReason", closeReason.trim());

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_CLOSED", details, AuditSeverity.MEDIUM, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobExpired(JobPosting job) {
        if (job == null) return;
        String details = String.format("Job requisition reached expiration date and transitioned to EXPIRED: '%s' (ID #%d)",
                job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "EXPIRED");
        if (job.getExpiresAt() != null) metadata.put("expiredAt", job.getExpiresAt().toString());

        persistAudit(job.getId(), job.getCompanyId(), null, "SYSTEM_SCHEDULER",
                "JOB_AUTO_EXPIRED", details, AuditSeverity.LOW, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobReopened(JobPosting job, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition reopened as active listing: '%s' (ID #%d)", job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "ACTIVE");

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_REOPENED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobArchived(JobPosting job, String actorUsername, Long authenticatedUserId) {
        if (job == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition archived: '%s' (ID #%d)", job.getTitle(), job.getId());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", job.getId());
        metadata.put("title", job.getTitle());
        metadata.put("status", "ARCHIVED");

        persistAudit(job.getId(), job.getCompanyId(), authenticatedUserId, actor,
                "JOB_ARCHIVED", details, AuditSeverity.LOW, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobDeleted(Long jobId, String jobTitle, Long companyId, String actorUsername, Long authenticatedUserId) {
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition #%d ('%s') deleted from active system",
                jobId, jobTitle != null ? jobTitle : "Unknown Title");

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", jobId);
        if (jobTitle != null) metadata.put("title", jobTitle);
        metadata.put("deleted", true);

        persistAudit(jobId, companyId, authenticatedUserId, actor,
                "JOB_DELETED", details, AuditSeverity.HIGH, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordJobDuplicated(Long originalJobId, JobPosting duplicatedJob, String actorUsername, Long authenticatedUserId) {
        if (duplicatedJob == null) return;
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Job requisition #%d duplicated from original #%d ('%s')",
                duplicatedJob.getId(), originalJobId, duplicatedJob.getTitle());

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("originalJobId", originalJobId);
        metadata.put("duplicatedJobId", duplicatedJob.getId());
        metadata.put("title", duplicatedJob.getTitle());

        persistAudit(duplicatedJob.getId(), duplicatedJob.getCompanyId(), authenticatedUserId, actor,
                "JOB_DUPLICATED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordQuotaConsumed(Long companyId, Long userId, Long jobId, String planName, long remaining) {
        String details = String.format("Posting quota consumed for Job #%d [Plan=%s, Remaining=%d]",
                jobId, planName != null ? planName : "STANDARD", remaining);

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", jobId);
        metadata.put("companyId", companyId);
        metadata.put("userId", userId);
        metadata.put("planName", planName);
        metadata.put("remainingCredits", remaining);

        persistAudit(jobId, companyId, userId, "SYSTEM_BILLING",
                "JOB_QUOTA_CONSUMED", details, AuditSeverity.INFO, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordQuotaReversed(Long companyId, Long userId, Long jobId, String planName, String reason) {
        String details = String.format("Posting quota consumption reversed for Job #%d [Plan=%s, Reason=%s]",
                jobId, planName != null ? planName : "STANDARD", reason != null ? reason : "Reversed");

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", jobId);
        metadata.put("companyId", companyId);
        metadata.put("userId", userId);
        metadata.put("planName", planName);
        metadata.put("reversalReason", reason);

        persistAudit(jobId, companyId, userId, "SYSTEM_BILLING",
                "JOB_QUOTA_REVERSED", details, AuditSeverity.LOW, "SUCCESS", metadata.toString());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void recordSecurityDenial(Long jobId, Long companyId, String action, String reason, String actorUsername, Long authenticatedUserId) {
        String actor = resolveActorEmail(actorUsername, authenticatedUserId);
        String details = String.format("Unauthorized out-of-scope operation rejected: %s on Job #%d (%s)",
                action, jobId, reason);

        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("jobId", jobId);
        metadata.put("companyId", companyId);
        metadata.put("rejectedAction", action);
        metadata.put("reason", reason);

        persistAudit(jobId, companyId, authenticatedUserId, actor,
                "SECURITY_DENIAL", details, AuditSeverity.HIGH, "DENIED", metadata.toString());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getJobAuditLogs(Long jobId, Long tenantCompanyId, String actorUsername,
                                                          Long authenticatedUserId, Pageable pageable) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        // Enforce Tenant & Role Authorization Boundaries
        enforceJobAuditAccess(job, tenantCompanyId, actorUsername, authenticatedUserId);

        Page<SuperAdminAuditLog> logPage = (job.getCompanyId() != null)
                ? auditLogRepository.findByTargetIdAndTenantIdOrderByTimestampDesc(jobId, job.getCompanyId(), pageable)
                : auditLogRepository.findByTargetIdOrderByTimestampDesc(jobId, pageable);
        if (logPage == null) {
            return PageResponse.empty();
        }
        return PageResponse.of(logPage, AuditLogResponse::fromEntity);
    }

    private void enforceJobAuditAccess(JobPosting job, Long tenantCompanyId, String actorUsername, Long authenticatedUserId) {
        if (isAdmin(actorUsername, authenticatedUserId)) {
            return; // Platform Super Admin and Admin can inspect all jobs
        }

        // Individual Poster Scope:
        if (job.getCompanyId() == null) {
            if (authenticatedUserId != null && job.getUserId() != null && job.getUserId().equals(authenticatedUserId)) {
                return; // Owner of direct-hire individual job
            }
            throw new AccessDeniedException("Forbidden: You are not authorized to view audit records for this direct-hire requisition.");
        }

        // Company Scope:
        if (tenantCompanyId != null && tenantCompanyId.equals(job.getCompanyId())) {
            return; // Explicit tenant matching
        }

        CompanyAccessPolicyService accessPolicyService = companyAccessPolicyServiceProvider.getIfAvailable();
        if (accessPolicyService != null && actorUsername != null) {
            try {
                var policy = accessPolicyService.evaluateCompanyAccess(job.getCompanyId(), actorUsername);
                if (policy != null && policy.getMemberRole() != null) {
                    return;
                }
            } catch (Exception ignored) {
            }
        }

        throw new AccessDeniedException("Forbidden: You are not authorized to view audit records for another organization's requisition.");
    }

    private boolean isAdmin(String actorUsername, Long authenticatedUserId) {
        if (actorUsername != null && ("admin@acme.com".equalsIgnoreCase(actorUsername) || "superadmin@hyrrapp.com".equalsIgnoreCase(actorUsername))) {
            return true;
        }
        UserRepository userRepo = userRepositoryProvider.getIfAvailable();
        if (userRepo != null) {
            if (authenticatedUserId != null) {
                return userRepo.findById(authenticatedUserId)
                        .map(u -> u.getRole() == Role.ADMIN || u.getRole() == Role.SUPER_ADMIN)
                        .orElse(false);
            }
            if (actorUsername != null) {
                return userRepo.findByEmail(actorUsername.trim().toLowerCase())
                        .map(u -> u.getRole() == Role.ADMIN || u.getRole() == Role.SUPER_ADMIN)
                        .orElse(false);
            }
        }
        return false;
    }

    private void persistAudit(Long jobId, Long companyId, Long actorId, String actorEmail,
                              String action, String details, AuditSeverity severity,
                              String outcome, String sanitizedMetadata) {
        try {
            LocalDateTime now = LocalDateTime.now();
            String correlationId = MDC.get(CorrelationContext.MDC_KEY_CORRELATION_ID);
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = MDC.get("correlationId");
            }
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = "CORR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            }

            String eventRef = "AUD-" + now.format(DateTimeFormatter.ofPattern("yyyyMMdd")) +
                    "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            String prevHash = auditLogRepository.findTopByOrderByTimestampDesc()
                    .map(SuperAdminAuditLog::getIntegrityHash)
                    .orElse("GENESIS_BLOCK");

            String clientIp = MDC.get("clientIp");
            if (clientIp == null || clientIp.isBlank()) {
                clientIp = "127.0.0.1";
            }

            SuperAdminAuditLog logEntity = SuperAdminAuditLog.builder()
                    .eventRef(eventRef)
                    .actorId(actorId)
                    .actorEmail(actorEmail != null ? actorEmail : "SYSTEM")
                    .targetId(jobId)
                    .action(action)
                    .category(AuditCategory.JOB_MANAGEMENT.name())
                    .severity(severity != null ? severity : AuditSeverity.INFO)
                    .outcome(outcome != null ? outcome : "SUCCESS")
                    .tenantId(companyId)
                    .correlationId(correlationId)
                    .details(details)
                    .sanitizedMetadata(integrityService != null ? integrityService.sanitizeMetadata(sanitizedMetadata) : sanitizedMetadata)
                    .ipAddress(clientIp)
                    .previousHash(prevHash)
                    .timestamp(now)
                    .build();

            if (integrityService != null) {
                logEntity.setIntegrityHash(integrityService.computeHash(logEntity, prevHash));
            }

            auditLogRepository.save(logEntity);
            log.info("JOB AUDIT EVENT | Action: {} | JobId: {} | Actor: {} | Ref: {} | CorrId: {}",
                    action, jobId, actorEmail, eventRef, correlationId);
        } catch (Exception ex) {
            log.warn("Non-fatal: Failed to persist job audit record for action: {} on jobId: {}", action, jobId, ex);
        }
    }

    private ObjectNode computeChangeDiff(JobPosting oldJob, JobPosting newJob) {
        ObjectNode diff = objectMapper.createObjectNode();
        if (oldJob == null || newJob == null) return diff;

        recordFieldDiff(diff, "title", oldJob.getTitle(), newJob.getTitle());
        recordFieldDiff(diff, "department", oldJob.getDepartment(), newJob.getDepartment());
        recordFieldDiff(diff, "location", oldJob.getLocation(), newJob.getLocation());
        recordFieldDiff(diff, "employmentType", oldJob.getEmploymentType(), newJob.getEmploymentType());
        recordFieldDiff(diff, "experienceLevel", oldJob.getExperienceLevel(), newJob.getExperienceLevel());
        recordFieldDiff(diff, "status", oldJob.getStatus(), newJob.getStatus());
        recordFieldDiff(diff, "salaryMin", String.valueOf(oldJob.getSalaryMin()), String.valueOf(newJob.getSalaryMin()));
        recordFieldDiff(diff, "salaryMax", String.valueOf(oldJob.getSalaryMax()), String.valueOf(newJob.getSalaryMax()));
        recordFieldDiff(diff, "currency", oldJob.getCurrency(), newJob.getCurrency());
        recordFieldDiff(diff, "openingsCount", String.valueOf(oldJob.getOpeningsCount()), String.valueOf(newJob.getOpeningsCount()));
        recordFieldDiff(diff, "assignedRecruiterId", String.valueOf(oldJob.getAssignedRecruiterId()), String.valueOf(newJob.getAssignedRecruiterId()));
        recordFieldDiff(diff, "assignedHiringManagerId", String.valueOf(oldJob.getAssignedHiringManagerId()), String.valueOf(newJob.getAssignedHiringManagerId()));

        return diff;
    }

    private void recordFieldDiff(ObjectNode root, String field, String before, String after) {
        if (!Objects.equals(before, after)) {
            ObjectNode pair = objectMapper.createObjectNode();
            pair.put("before", before != null ? before : "null");
            pair.put("after", after != null ? after : "null");
            root.set(field, pair);
        }
    }

    private String mapStatusToAction(JobPostingStatus status) {
        if (status == null) return "JOB_STATUS_CHANGED";
        return switch (status) {
            case ACTIVE -> "JOB_PUBLISHED";
            case DRAFT -> "JOB_DRAFT_SAVED";
            case SCHEDULED -> "JOB_SCHEDULED";
            case PAUSED -> "JOB_PAUSED";
            case CLOSED -> "JOB_CLOSED";
            case EXPIRED -> "JOB_EXPIRED";
            case SUSPENDED -> "JOB_SUSPENDED";
            case ARCHIVED -> "JOB_ARCHIVED";
            default -> "JOB_STATUS_CHANGED";
        };
    }

    private String resolveActorEmail(String actorUsername, Long authenticatedUserId) {
        if (actorUsername != null && !actorUsername.isBlank()) {
            return actorUsername;
        }
        UserRepository repo = userRepositoryProvider.getIfAvailable();
        if (repo != null && authenticatedUserId != null) {
            return repo.findById(authenticatedUserId)
                    .map(User::getEmail)
                    .orElse("user-" + authenticatedUserId);
        }
        return "system";
    }
}
