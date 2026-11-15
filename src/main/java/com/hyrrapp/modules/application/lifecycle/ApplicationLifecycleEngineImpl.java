package com.hyrrapp.modules.application.lifecycle;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationLifecycleEngineImpl implements ApplicationLifecycleEngine {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final NotificationService notificationService;
    private final ObjectProvider<CompanyMemberRepository> companyMemberRepositoryProvider;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectProvider<CacheManager> cacheManagerProvider;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public JobApplicationResponse executeTransition(ApplicationTransitionCommand command) {
        if (command == null) {
            throw new BadRequestException("Application transition command is required");
        }
        if (command.getApplicationId() == null) {
            throw new BadRequestException("Application ID is required");
        }
        if (command.getTargetStatus() == null) {
            throw new BadRequestException("Target status is required");
        }

        User actor = findUserByEmail(command.getActorEmail());
        JobApplication application = jobApplicationRepository.findById(command.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", command.getApplicationId()));

        // 1. Optimistic Locking pre-check if expectedVersion provided
        if (command.getExpectedVersion() != null && !command.getExpectedVersion().equals(application.getVersion())) {
            throw new OptimisticLockingFailureException(
                    "Application has been concurrently modified (version mismatch: expected "
                            + command.getExpectedVersion() + ", current " + application.getVersion() + "). Please refresh and retry."
            );
        }

        ApplicationStatus currentStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        ApplicationStatus targetStatus = command.getTargetStatus();

        // 2. Terminal State Immutability check
        if (currentStatus.isTerminal()) {
            throw new InvalidApplicationStatusTransitionException(
                    "Application is in terminal state " + currentStatus + " and cannot be transitioned or modified."
            );
        }

        // 3. Idempotent short-circuit
        if (currentStatus == targetStatus) {
            log.info("Application ID {} is already in target status {}; returning idempotently", application.getId(), targetStatus);
            return JobApplicationResponse.fromEntity(application);
        }

        // 4. Resolve Actor Role
        String resolvedRole = resolveActorRole(actor, application, command);

        // 5. Invariant and Precondition Validation
        validateTransition(application, targetStatus, command.getReason(), actor, resolvedRole);

        // 6. Apply State Change
        application.setStatus(targetStatus);
        if (targetStatus == ApplicationStatus.REJECTED) {
            application.setRejectedAt(LocalDateTime.now());
            application.setRejectionReason(command.getReason() != null ? command.getReason().trim() : null);
        } else if (targetStatus == ApplicationStatus.WITHDRAWN) {
            application.setWithdrawnAt(LocalDateTime.now());
        }

        if (command.getNotes() != null && !command.getNotes().isBlank()) {
            String existingNotes = application.getNotes() != null ? application.getNotes() : "";
            application.setNotes((existingNotes + "\n[" + resolvedRole + "]: " + command.getNotes().trim()).trim());
        }

        // Persist application entity (increments @Version automatically)
        JobApplication saved = jobApplicationRepository.save(application);

        // 7. Durable Audit History Recording
        String auditReason = command.getReason() != null && !command.getReason().isBlank()
                ? command.getReason().trim()
                : "Transitioned from " + currentStatus + " to " + targetStatus;
        if (command.getNotes() != null && !command.getNotes().isBlank()) {
            auditReason += " | Note: " + command.getNotes().trim();
        }
        if (auditReason.length() > 500) {
            auditReason = auditReason.substring(0, 497) + "...";
        }

        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .application(saved)
                .previousStatus(currentStatus)
                .newStatus(targetStatus)
                .changedBy(actor)
                .actorRole(resolvedRole)
                .reason(auditReason)
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);

        // 8. Candidate Notification
        if (saved.getUser() != null) {
            try {
                notificationService.createNotification(
                        CreateNotificationCommand.builder()
                                .userId(saved.getUser().getId())
                                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                                .title("Application Status Updated")
                                .message("Your application for " + saved.getJobTitle() + " at " + saved.getCompanyName() + " is now: " + targetStatus)
                                .relatedResourceType(RelatedResourceType.APPLICATION)
                                .relatedResourceId(saved.getId())
                                .build()
                );
            } catch (Exception ex) {
                log.warn("Failed to notify candidate on status update: {}", ex.getMessage());
            }
        }

        // 9. Transactional Outbox Event
        String eventType = targetStatus == ApplicationStatus.WITHDRAWN
                ? "job_application.withdrawn"
                : "job_application.status_changed";
        publishOutboxEvent(eventType, saved, actor, currentStatus, targetStatus, auditReason);

        // Security & Audit Log
        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                String auditAction = targetStatus == ApplicationStatus.WITHDRAWN
                        ? "APPLICATION_WITHDRAWN"
                        : "APPLICATION_STATUS_UPDATED";
                com.hyrrapp.modules.superadmin.entity.AuditSeverity severity = targetStatus == ApplicationStatus.WITHDRAWN
                        ? com.hyrrapp.modules.superadmin.entity.AuditSeverity.LOW
                        : com.hyrrapp.modules.superadmin.entity.AuditSeverity.MEDIUM;

                auditLogServiceProvider.getIfAvailable().logAction(
                        actor.getId(),
                        actor.getEmail(),
                        saved.getId(),
                        saved.getCandidateEmailSnapshot(),
                        auditAction,
                        "Application #" + saved.getId() + " transitioned from " + currentStatus + " to " + targetStatus + " by " + actor.getEmail() + " (" + resolvedRole + ")",
                        "APPLICATION_LIFECYCLE",
                        severity,
                        "SUCCESS",
                        saved.getCompanyId(),
                        "{\"applicationId\":" + saved.getId() + ",\"fromStatus\":\"" + currentStatus + "\",\"toStatus\":\"" + targetStatus + "\",\"role\":\"" + resolvedRole + "\"}"
                );
            } catch (Exception e) {
                log.warn("Failed to record lifecycle audit log for application {}: {}", saved.getId(), e.getMessage());
            }
        }

        // 10. Cache Invalidation
        evictApplicationCaches(
                saved.getUser() != null ? saved.getUser().getId() : null,
                saved.getCompanyId(),
                saved.getJobId()
        );

        log.info("Successfully executed lifecycle transition on application ID {} from {} to {} by {} ({})",
                saved.getId(), currentStatus, targetStatus, actor.getEmail(), resolvedRole);

        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    public boolean isTransitionAllowed(ApplicationStatus currentStatus, ApplicationStatus targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            return false;
        }
        Set<ApplicationStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        return allowed.contains(targetStatus);
    }

    @Override
    public boolean isTransitionAllowedForRole(ApplicationStatus currentStatus, ApplicationStatus targetStatus, String role) {
        if (!isTransitionAllowed(currentStatus, targetStatus)) {
            return false;
        }
        String normalizedRole = role != null ? role.trim().toUpperCase() : "RECRUITER";

        if ("CANDIDATE".equals(normalizedRole)) {
            return targetStatus == ApplicationStatus.WITHDRAWN || (currentStatus == ApplicationStatus.OFFER && targetStatus == ApplicationStatus.HIRED);
        }
        if ("INTERVIEWER".equals(normalizedRole)) {
            return false;
        }
        if (targetStatus == ApplicationStatus.WITHDRAWN) {
            return false; // Only candidates can withdraw
        }
        if (targetStatus == ApplicationStatus.HIRED) {
            return "COMPANY_OWNER".equals(normalizedRole)
                    || "COMPANY_ADMIN".equals(normalizedRole)
                    || "ADMIN".equals(normalizedRole)
                    || "SUPER_ADMIN".equals(normalizedRole);
        }
        return true;
    }

    @Override
    public Set<ApplicationStatus> getAllowedNextStatuses(ApplicationStatus currentStatus, String role) {
        if (currentStatus == null || currentStatus.isTerminal()) {
            return Collections.emptySet();
        }
        Set<ApplicationStatus> structural = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        Set<ApplicationStatus> filtered = new HashSet<>();
        for (ApplicationStatus candidate : structural) {
            if (isTransitionAllowedForRole(currentStatus, candidate, role)) {
                filtered.add(candidate);
            }
        }
        return Collections.unmodifiableSet(filtered);
    }

    @Override
    public void validateTransition(JobApplication application, ApplicationStatus targetStatus, String reason, User actor, String role) {
        ApplicationStatus currentStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;

        // Terminal state check
        if (currentStatus.isTerminal()) {
            throw new InvalidApplicationStatusTransitionException(
                    "Application is in terminal state " + currentStatus + " and cannot be transitioned or modified."
            );
        }

        // Structural matrix check
        Set<ApplicationStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new InvalidApplicationStatusTransitionException(
                    "Invalid status transition: Cannot move application from " + currentStatus + " to " + targetStatus
            );
        }

        // Role-specific check
        String normalizedRole = role != null ? role.trim().toUpperCase() : "RECRUITER";

        if ("CANDIDATE".equals(normalizedRole)) {
            if (targetStatus != ApplicationStatus.WITHDRAWN && !(currentStatus == ApplicationStatus.OFFER && targetStatus == ApplicationStatus.HIRED)) {
                throw new AccessDeniedException("Candidates may only withdraw their own applications. Transition to " + targetStatus + " is prohibited.");
            }
            if (application.getUser() == null || !application.getUser().getId().equals(actor.getId())) {
                throw new AccessDeniedException("Candidates can only withdraw or accept offers for their own applications.");
            }
        } else {
            // Non-candidate actors
            if (targetStatus == ApplicationStatus.WITHDRAWN) {
                throw new BadRequestException("Recruiters cannot transition an application to WITHDRAWN. Only candidates may withdraw.");
            }
            if ("INTERVIEWER".equals(normalizedRole)) {
                throw new AccessDeniedException("Interviewers are not authorized to transition application lifecycle state.");
            }
            if (targetStatus == ApplicationStatus.HIRED) {
                boolean isPrivileged = "COMPANY_OWNER".equals(normalizedRole)
                        || "COMPANY_ADMIN".equals(normalizedRole)
                        || "ADMIN".equals(normalizedRole)
                        || actor.getRole() == Role.ADMIN
                        || actor.getRole() == Role.SUPER_ADMIN;
                if (!isPrivileged) {
                    throw new AccessDeniedException("Only company owners or administrators can confirm hire for an application.");
                }
            }

            // Tenant isolation check
            if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
                applicationRecruiterAuthorization.authorizeApplication(application, actor.getEmail(), "MANAGE_APPLICATIONS");
            }
        }

        // Rejection reason check
        if (targetStatus == ApplicationStatus.REJECTED) {
            if (reason == null || reason.trim().length() < 3) {
                throw new BadRequestException("A valid rejection reason must be provided when rejecting an application (minimum 3 characters).");
            }
        }
    }

    private String resolveActorRole(User actor, JobApplication application, ApplicationTransitionCommand command) {
        if (command.isCandidateInitiated() || (application.getUser() != null && application.getUser().getId().equals(actor.getId()) && actor.getRole() == Role.USER)) {
            return "CANDIDATE";
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return "ADMIN";
        }
        if (command.getActorRole() != null && !command.getActorRole().isBlank()) {
            return command.getActorRole().trim().toUpperCase();
        }

        CompanyMemberRepository memberRepo = companyMemberRepositoryProvider != null ? companyMemberRepositoryProvider.getIfAvailable() : null;
        if (memberRepo != null && application.getCompanyId() != null) {
            Optional<CompanyMember> memberOpt = memberRepo.findByCompanyIdAndUserId(application.getCompanyId(), actor.getId());
            if (memberOpt.isPresent()) {
                CompanyMember member = memberOpt.get();
                if (member.getStatus() == CompanyMemberStatus.ACTIVE && member.getRole() != null) {
                    return member.getRole().name();
                }
            }
        }

        return "RECRUITER";
    }

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Authenticated user email is required");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private void publishOutboxEvent(String eventType, JobApplication app, User actor, ApplicationStatus fromStatus, ApplicationStatus toStatus, String reason) {
        TransactionalOutboxService outboxService = outboxServiceProvider != null ? outboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null) {
            return;
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("applicationId", app.getId());
        payload.put("jobId", app.getJobId());
        payload.put("companyId", app.getCompanyId());
        payload.put("companyName", app.getCompanyName());
        payload.put("jobTitle", app.getJobTitle());
        payload.put("candidateId", app.getUser() != null ? app.getUser().getId() : null);
        payload.put("candidateEmail", app.getUser() != null ? app.getUser().getEmail() : null);
        payload.put("previousStatus", fromStatus.name());
        payload.put("newStatus", toStatus.name());
        payload.put("changedByUserId", actor.getId());
        payload.put("changedByEmail", actor.getEmail());
        payload.put("reason", reason);
        payload.put("version", app.getVersion());
        payload.put("timestamp", LocalDateTime.now().toString());

        try {
            com.hyrrapp.common.event.EventEnvelope envelope = com.hyrrapp.common.event.EventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId(String.valueOf(app.getId()))
                    .tenantId(app.getCompanyId())
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .occurredAt(java.time.Instant.now())
                    .build();
            outboxService.recordEnvelope(envelope);
        } catch (Exception ex) {
            log.warn("Failed to record outbox envelope for application {}: {}", app.getId(), ex.getMessage());
        }
    }

    private void evictApplicationCaches(Long userId, Long companyId, Long jobId) {
        CacheManager cacheManager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        if (cacheManager == null) {
            return;
        }

        List<String> cacheNames = List.of(
                "applications",
                "application_details",
                "application_pipeline",
                "recruitment_pipeline",
                "recruiter_pipeline_board",
                "recruiter_applications"
        );

        for (String name : cacheNames) {
            try {
                Cache cache = cacheManager.getCache(name);
                if (cache != null) {
                    cache.clear();
                }
            } catch (Exception ex) {
                log.warn("Error evicting cache {}: {}", name, ex.getMessage());
            }
        }
    }
}
