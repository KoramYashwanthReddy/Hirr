package com.hyrrapp.modules.application.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.ApplicationPipelineResponse;
import com.hyrrapp.modules.application.dto.ApplicationPipelineSummaryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationPipelineServiceImpl implements ApplicationPipelineService {

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> ALLOWED_TRANSITIONS = Map.of(
            ApplicationStatus.APPLIED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.SCREENING, Set.of(
                    ApplicationStatus.APPLIED,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.SHORTLISTED, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.INTERVIEW, Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.OFFER, Set.of(
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.HIRED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            ),
            ApplicationStatus.HIRED, Set.of(),
            ApplicationStatus.REJECTED, Set.of(),
            ApplicationStatus.WITHDRAWN, Set.of()
    );

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization> applicationRecruiterAuthorizationProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine applicationLifecycleEngine;

    public void setApplicationLifecycleEngine(com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine applicationLifecycleEngine) {
        this.applicationLifecycleEngine = applicationLifecycleEngine;
    }

    @Override
    @Transactional
    public JobApplicationResponse updateStatus(Long applicationId, ApplicationStatus newStatus, String userEmail) {
        if (applicationLifecycleEngine != null) {
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(applicationId)
                            .targetStatus(newStatus)
                            .actorEmail(userEmail)
                            .candidateInitiated(true)
                            .build();
            return applicationLifecycleEngine.executeTransition(cmd);
        }
        User user = findUserByEmail(userEmail);
        JobApplication application = findApplicationByIdAndUser(applicationId, user.getId());

        // This endpoint is candidate-owned. Recruiter status changes go through
        // RecruiterJobApplicationController, which applies role and company checks.
        if (user.getRole() != com.hyrrapp.modules.auth.entity.Role.USER
                || newStatus != ApplicationStatus.WITHDRAWN) {
            throw new AccessDeniedException("Candidates may only withdraw their own applications");
        }

        ApplicationStatus currentStatus = application.getStatus();

        if (currentStatus == newStatus) {
            throw new BadRequestException("Application is already in " + newStatus + " status");
        }

        Set<ApplicationStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(newStatus)) {
            throw new InvalidApplicationStatusTransitionException(
                    "Invalid status transition: Cannot transition application from " + currentStatus + " to " + newStatus
            );
        }

        application.setStatus(newStatus);
        JobApplication savedApplication = jobApplicationRepository.save(application);

        recordHistory(savedApplication, currentStatus, newStatus, user);
        log.info("User {} transitioned application ID {} from {} to {}", user.getId(), applicationId, currentStatus, newStatus);

        try {
            notificationService.createNotification(
                    com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                            .userId(user.getId())
                            .type(com.hyrrapp.modules.notification.entity.NotificationType.APPLICATION_STATUS_CHANGED)
                            .title("Application Status Updated")
                            .message("Your application for " + savedApplication.getJobTitle() + " at " + savedApplication.getCompanyName() + " has been updated to " + newStatus + ".")
                            .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.APPLICATION)
                            .relatedResourceId(savedApplication.getId())
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Failed to create status change notification for user {}: {}", user.getId(), ex.getMessage());
        }

        return JobApplicationResponse.fromEntity(savedApplication);
    }

    @Override
    @Transactional
    public JobApplicationResponse withdrawApplication(Long applicationId, String userEmail) {
        return withdrawApplication(applicationId, "Withdrawn by candidate", userEmail);
    }

    @Override
    @Transactional
    public JobApplicationResponse withdrawApplication(Long applicationId, String reason, String userEmail) {
        User user = findUserByEmail(userEmail);
        JobApplication application = findApplicationByIdAndUser(applicationId, user.getId());

        ApplicationStatus currentStatus = application.getStatus();

        if (currentStatus == ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Application is already withdrawn");
        }

        if (currentStatus == ApplicationStatus.REJECTED) {
            throw new BadRequestException("Cannot withdraw a rejected application");
        }

        if (currentStatus == ApplicationStatus.HIRED) {
            throw new BadRequestException("Cannot withdraw an application that has reached hired status");
        }

        application.setStatus(ApplicationStatus.WITHDRAWN);
        application.setWithdrawnAt(LocalDateTime.now());
        JobApplication savedApplication = jobApplicationRepository.save(application);

        String effectiveReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Withdrawn by candidate";
        recordHistory(savedApplication, currentStatus, ApplicationStatus.WITHDRAWN, user, effectiveReason, "CANDIDATE");
        log.info("User {} withdrew application ID {}", user.getId(), applicationId);

        return JobApplicationResponse.fromEntity(savedApplication);
    }

    @Override
    @Transactional
    public JobApplicationResponse reopenApplication(Long applicationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        JobApplication application = findApplicationByIdAndUser(applicationId, user.getId());

        ApplicationStatus currentStatus = application.getStatus();

        if (currentStatus != ApplicationStatus.REJECTED && currentStatus != ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Only REJECTED or WITHDRAWN applications can be reopened");
        }

        application.setStatus(ApplicationStatus.APPLIED);
        application.setWithdrawnAt(null);
        JobApplication savedApplication = jobApplicationRepository.save(application);

        recordHistory(savedApplication, currentStatus, ApplicationStatus.APPLIED, user, "Reopened by candidate", "CANDIDATE");
        log.info("User {} reopened application ID {} from {}", user.getId(), applicationId, currentStatus);

        return JobApplicationResponse.fromEntity(savedApplication);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationStatusHistoryResponse> getStatusHistory(Long applicationId, String userEmail) {
        User user = findUserByEmail(userEmail);
        JobApplication application = jobApplicationRepository.findById(applicationId).or(() -> jobApplicationRepository.findByIdAndUserId(applicationId, user.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));

        boolean isOwner = application.getUser() != null && application.getUser().getId().equals(user.getId());
        if (!isOwner) {
            if (applicationRecruiterAuthorizationProvider != null && applicationRecruiterAuthorizationProvider.getIfAvailable() != null) {
                applicationRecruiterAuthorizationProvider.getIfAvailable().authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");
            } else if (user.getRole() != com.hyrrapp.modules.auth.entity.Role.ADMIN && user.getRole() != com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
                throw new ResourceNotFoundException("JobApplication", "id", applicationId);
            }
        }

        List<ApplicationStatusHistory> historyList = statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(applicationId);
        return historyList.stream()
                .map(ApplicationStatusHistoryResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationPipelineResponse getPipeline(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        return groupApplicationsIntoPipeline(applications);
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationPipelineSummaryResponse getPipelineSummary(String userEmail) {
        User user = findUserByEmail(userEmail);
        List<JobApplication> applications = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        long applied = 0;
        long screening = 0;
        long interview = 0;
        long offer = 0;
        long rejected = 0;
        long withdrawn = 0;

        for (JobApplication app : applications) {
            if (app.getStatus() == null) continue;
            switch (app.getStatus()) {
                case APPLIED -> applied++;
                case SCREENING -> screening++;
                case INTERVIEW -> interview++;
                case OFFER -> offer++;
                case REJECTED -> rejected++;
                case WITHDRAWN -> withdrawn++;
            }
        }

        return ApplicationPipelineSummaryResponse.builder()
                .applied(applied)
                .screening(screening)
                .interview(interview)
                .offer(offer)
                .rejected(rejected)
                .withdrawn(withdrawn)
                .total(applications.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationPipelineResponse getAdminPipeline() {
        List<JobApplication> applications = jobApplicationRepository.findAllByOrderByCreatedAtDesc();
        return groupApplicationsIntoPipeline(applications);
    }

    private ApplicationPipelineResponse groupApplicationsIntoPipeline(List<JobApplication> applications) {
        List<JobApplicationResponse> applied = new ArrayList<>();
        List<JobApplicationResponse> screening = new ArrayList<>();
        List<JobApplicationResponse> interview = new ArrayList<>();
        List<JobApplicationResponse> offer = new ArrayList<>();
        List<JobApplicationResponse> rejected = new ArrayList<>();
        List<JobApplicationResponse> withdrawn = new ArrayList<>();

        for (JobApplication app : applications) {
            JobApplicationResponse response = JobApplicationResponse.fromEntity(app);
            if (app.getStatus() == null) continue;
            switch (app.getStatus()) {
                case APPLIED -> applied.add(response);
                case SCREENING -> screening.add(response);
                case INTERVIEW -> interview.add(response);
                case OFFER -> offer.add(response);
                case REJECTED -> rejected.add(response);
                case WITHDRAWN -> withdrawn.add(response);
            }
        }

        return ApplicationPipelineResponse.builder()
                .applied(applied)
                .screening(screening)
                .interview(interview)
                .offer(offer)
                .rejected(rejected)
                .withdrawn(withdrawn)
                .build();
    }

    private void recordHistory(JobApplication application, ApplicationStatus previousStatus, ApplicationStatus newStatus, User user) {
        recordHistory(application, previousStatus, newStatus, user, null, "USER");
    }

    private void recordHistory(JobApplication application, ApplicationStatus previousStatus, ApplicationStatus newStatus, User user, String reason, String actorRole) {
        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .application(application)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .changedBy(user)
                .changedAt(LocalDateTime.now())
                .reason(reason)
                .actorRole(actorRole)
                .build();
        statusHistoryRepository.save(history);

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("applicationId", application.getId());
        payload.put("company", application.getCompanyName());
        payload.put("jobTitle", application.getJobTitle());
        payload.put("previousStatus", previousStatus != null ? previousStatus.name() : null);
        payload.put("newStatus", newStatus.name());
        payload.put("status", newStatus.name());
        payload.put("reason", reason);
        payload.put("actorRole", actorRole);
        payload.put("userEmail", user.getEmail());
        payload.put("userName", user.getFirstName() + " " + user.getLastName());

        domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                .eventType(com.hyrrapp.modules.automation.enums.EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(application.getId())
                .userId(user.getId())
                .payload(payload)
                .build());
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private JobApplication findApplicationByIdAndUser(Long applicationId, Long userId) {
        return jobApplicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
    }
}
