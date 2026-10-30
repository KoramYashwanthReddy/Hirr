package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningAssessment;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.RecruitmentTaskAssignment;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningAssessmentRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.repository.RecruitmentTaskAssignmentRepository;
import com.hyrrapp.modules.recruitment.service.RecruitmentTaskService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentTaskServiceImpl implements RecruitmentTaskService {

    private final RecruitmentTaskAssignmentRepository taskRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationScreeningAssessmentRepository screeningAssessmentRepository;
    private final HiringDecisionRepository hiringDecisionRepository;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
    }

    @Override
    @Transactional
    public RecruitmentTaskAssignmentDto assignTask(Long companyId, AssignTaskRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        User assignee = userRepository.findById(request.getAssigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found with id: " + request.getAssigneeId()));

        LocalDateTime dueAt = request.getDueAt() != null ? request.getDueAt() : LocalDateTime.now().plusHours(48);

        RecruitmentTaskAssignment task = RecruitmentTaskAssignment.builder()
                .applicationId(application.getId())
                .jobId(application.getJobId())
                .companyId(companyId)
                .assigneeId(assignee.getId())
                .assigneeName(assignee.getName() != null ? assignee.getName() : assignee.getEmail())
                .assigneeRole(request.getAssigneeRole())
                .taskType(request.getTaskType())
                .status(TaskAssignmentStatus.PENDING)
                .dueAt(dueAt)
                .assignedByUserId(user.getId())
                .notes(request.getNotes())
                .build();

        RecruitmentTaskAssignment saved = taskRepository.save(task);

        // Also update application assignedRecruiterId if task is screening and role is recruiter
        if (request.getTaskType() == RecruitmentTaskType.APPLICATION_SCREENING &&
                ("RECRUITER".equalsIgnoreCase(request.getAssigneeRole()) || "HIRING_MANAGER".equalsIgnoreCase(request.getAssigneeRole()))) {
            application.setAssignedRecruiterId(assignee.getId());
            application.setAssignedAt(LocalDateTime.now());
            application.setAssignedByUserId(user.getId());
            jobApplicationRepository.save(application);
        }

        // Notify Assignee
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService != null) {
            try {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(assignee.getId())
                        .type(NotificationType.RECRUITER_ASSIGNED)
                        .title("Recruitment Task Assigned: " + request.getTaskType())
                        .message("You have been assigned a recruitment task for application #" + application.getId() + " - Due: " + dueAt)
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(application.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to dispatch task assignment notification: {}", e.getMessage());
            }
        }

        recordAuditLog("ASSIGN_RECRUITMENT_TASK", companyId, "RECRUITMENT_TASK", saved.getId(), user,
                "Assigned task: type=" + request.getTaskType() + " to user=" + assignee.getEmail() + ", dueAt=" + dueAt);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentTaskAssignmentDto updateTaskStatus(Long companyId, Long taskId, TaskAssignmentStatus status, String notes, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        RecruitmentTaskAssignment task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task assignment not found with id: " + taskId));

        if (!companyId.equals(task.getCompanyId())) {
            throw new UnauthorizedException("Access denied: task does not belong to specified company");
        }

        task.setStatus(status);
        if (status == TaskAssignmentStatus.COMPLETED) {
            task.setCompletedAt(LocalDateTime.now());
        }
        if (notes != null && !notes.isBlank()) {
            task.setNotes((task.getNotes() != null ? task.getNotes() + "\n" : "") + notes);
        }

        RecruitmentTaskAssignment saved = taskRepository.save(task);

        recordAuditLog("UPDATE_TASK_STATUS", companyId, "RECRUITMENT_TASK", taskId, user,
                "Task status updated to " + status);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentTaskAssignmentDto reassignTask(Long companyId, Long taskId, ReassignTaskRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        RecruitmentTaskAssignment task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task assignment not found with id: " + taskId));

        if (!companyId.equals(task.getCompanyId())) {
            throw new UnauthorizedException("Access denied: task does not belong to specified company");
        }

        if (task.getStatus() == TaskAssignmentStatus.COMPLETED || task.getStatus() == TaskAssignmentStatus.CANCELLED) {
            throw new BadRequestException("Cannot reassign a task that is already " + task.getStatus());
        }

        User newAssignee = userRepository.findById(request.getNewAssigneeId())
                .orElseThrow(() -> new ResourceNotFoundException("New assignee user not found with id: " + request.getNewAssigneeId()));

        Long previousAssigneeId = task.getAssigneeId();
        String previousAssigneeName = task.getAssigneeName();

        task.setAssigneeId(newAssignee.getId());
        task.setAssigneeName(newAssignee.getName() != null ? newAssignee.getName() : newAssignee.getEmail());
        if (request.getNewAssigneeRole() != null && !request.getNewAssigneeRole().isBlank()) {
            task.setAssigneeRole(request.getNewAssigneeRole());
        }
        if (request.getNewDueAt() != null) {
            task.setDueAt(request.getNewDueAt());
            if (task.getStatus() == TaskAssignmentStatus.OVERDUE && request.getNewDueAt().isAfter(LocalDateTime.now())) {
                task.setStatus(TaskAssignmentStatus.PENDING);
            }
        }
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            task.setNotes((task.getNotes() != null ? task.getNotes() + "\n" : "") +
                    "[REASSIGNED from " + previousAssigneeName + "]: " + request.getNotes());
        }

        RecruitmentTaskAssignment saved = taskRepository.save(task);

        // Notify new assignee
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService != null) {
            try {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(newAssignee.getId())
                        .type(NotificationType.RECRUITER_ASSIGNED)
                        .title("Recruitment Task Reassigned: " + task.getTaskType())
                        .message("You have been assigned recruitment task #" + task.getId() + " - Due: " + task.getDueAt())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(task.getApplicationId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to dispatch task reassignment notification: {}", e.getMessage());
            }
        }

        recordAuditLog("REASSIGN_RECRUITMENT_TASK", companyId, "RECRUITMENT_TASK", saved.getId(), user,
                "Reassigned task from user id " + previousAssigneeId + " to " + newAssignee.getEmail());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentTaskAssignmentDto cancelTask(Long companyId, Long taskId, CancelTaskRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        RecruitmentTaskAssignment task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task assignment not found with id: " + taskId));

        if (!companyId.equals(task.getCompanyId())) {
            throw new UnauthorizedException("Access denied: task does not belong to specified company");
        }

        if (task.getStatus() == TaskAssignmentStatus.COMPLETED) {
            throw new BadRequestException("Cannot cancel an already completed recruitment task");
        }
        if (task.getStatus() == TaskAssignmentStatus.CANCELLED) {
            return mapToDto(task);
        }

        task.setStatus(TaskAssignmentStatus.CANCELLED);
        String cancelNote = "[CANCELLED by " + user.getEmail() + "]: " + request.getReason();
        task.setNotes((task.getNotes() != null ? task.getNotes() + "\n" : "") + cancelNote);

        RecruitmentTaskAssignment saved = taskRepository.save(task);

        recordAuditLog("CANCEL_RECRUITMENT_TASK", companyId, "RECRUITMENT_TASK", saved.getId(), user,
                "Cancelled task: reason=" + request.getReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public int scanAndMarkOverdueTasks(Long companyId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        List<RecruitmentTaskAssignment> activeTasks = taskRepository.findByCompanyIdAndStatusInAndDueAtBefore(
                companyId,
                List.of(TaskAssignmentStatus.PENDING, TaskAssignmentStatus.IN_PROGRESS),
                LocalDateTime.now()
        );

        int updatedCount = 0;
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();

        for (RecruitmentTaskAssignment task : activeTasks) {
            task.setStatus(TaskAssignmentStatus.OVERDUE);
            taskRepository.save(task);
            updatedCount++;

            if (notificationService != null && task.getAssigneeId() != null) {
                try {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(task.getAssigneeId())
                            .type(NotificationType.APPLICATION_STATUS_CHANGED)
                            .title("Recruitment Task Overdue: " + task.getTaskType())
                            .message("Your task #" + task.getId() + " is overdue (was due: " + task.getDueAt() + ")")
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(task.getApplicationId())
                            .build());
                } catch (Exception e) {
                    log.warn("Failed to notify overdue task assignee: {}", e.getMessage());
                }
            }
        }

        if (updatedCount > 0) {
            recordAuditLog("SCAN_OVERDUE_TASKS", companyId, "COMPANY", companyId, user,
                    "Scanned and updated " + updatedCount + " overdue recruitment tasks");
        }

        return updatedCount;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecruitmentTaskAssignmentDto> getMyTasks(String username, TaskAssignmentStatus status, Pageable pageable) {
        User user = getAuthenticatedUser(username);
        Page<RecruitmentTaskAssignment> page;
        if (status != null) {
            page = taskRepository.findByAssigneeIdAndStatus(user.getId(), status, pageable);
        } else {
            page = taskRepository.findByAssigneeId(user.getId(), pageable);
        }

        return PageResponse.of(page.map(this::mapToDto));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecruitmentTaskAssignmentDto> getCompanyTasks(Long companyId, TaskAssignmentStatus status, Pageable pageable) {
        Page<RecruitmentTaskAssignment> page;
        if (status != null) {
            page = taskRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else {
            page = taskRepository.findByCompanyId(companyId, pageable);
        }

        return PageResponse.of(page.map(this::mapToDto));
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentWorkflowSummaryDto getWorkflowSummary(Long companyId) {
        long totalApps = jobApplicationRepository.countByCompanyId(companyId);
        long pendingScreening = screeningAssessmentRepository.countByCompanyIdAndStatus(companyId, ScreeningAssessmentStatus.NOT_STARTED)
                + screeningAssessmentRepository.countByCompanyIdAndStatus(companyId, ScreeningAssessmentStatus.IN_PROGRESS);
        long completedScreening = screeningAssessmentRepository.countByCompanyIdAndStatus(companyId, ScreeningAssessmentStatus.COMPLETED);
        long inInterview = jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.INTERVIEW);
        long pendingApproval = hiringDecisionRepository.countByCompanyIdAndApprovalStatus(companyId, ApprovalStatus.PENDING_APPROVAL);
        long approvedOffers = jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.OFFER);
        long rejectedCount = jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.REJECTED);

        long activeTasks = taskRepository.countByCompanyIdAndStatus(companyId, TaskAssignmentStatus.PENDING)
                + taskRepository.countByCompanyIdAndStatus(companyId, TaskAssignmentStatus.IN_PROGRESS);

        List<RecruitmentTaskAssignment> pendingTasks = taskRepository.findByCompanyIdAndStatus(companyId, TaskAssignmentStatus.PENDING);
        long overdueTasks = pendingTasks.stream()
                .filter(t -> t.getDueAt() != null && t.getDueAt().isBefore(LocalDateTime.now()))
                .count();

        return RecruitmentWorkflowSummaryDto.builder()
                .totalApplications(totalApps)
                .pendingScreening(pendingScreening)
                .completedScreening(completedScreening)
                .inInterview(inInterview)
                .awaitingDecision(inInterview + pendingApproval)
                .pendingApproval(pendingApproval)
                .approvedOffers(approvedOffers)
                .rejectedCount(rejectedCount)
                .activeAssignmentsCount(activeTasks)
                .overdueTasksCount(overdueTasks)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RecruitmentSlaMetricsDto getSlaMetrics(Long companyId) {
        List<ApplicationScreeningAssessment> assessments = screeningAssessmentRepository.findByCompanyId(companyId);
        double totalScreeningHours = 0;
        int completedScreenings = 0;

        for (ApplicationScreeningAssessment a : assessments) {
            if (a.getSubmittedAt() != null && a.getCreatedAt() != null) {
                totalScreeningHours += Duration.between(a.getCreatedAt(), a.getSubmittedAt()).toHours();
                completedScreenings++;
            }
        }
        double avgScreeningHours = completedScreenings > 0 ? (totalScreeningHours / completedScreenings) : 24.0;

        List<HiringDecision> decisions = hiringDecisionRepository.findByCompanyId(companyId);
        double totalDecisionDays = 0;
        int completedDecisions = 0;
        for (HiringDecision d : decisions) {
            if (d.getDecidedAt() != null && d.getCreatedAt() != null) {
                totalDecisionDays += Duration.between(d.getCreatedAt(), d.getDecidedAt()).toDays();
                completedDecisions++;
            }
        }
        double avgDecisionDays = completedDecisions > 0 ? (totalDecisionDays / completedDecisions) : 3.5;

        List<RecruitmentTaskAssignment> pendingTasks = taskRepository.findByCompanyIdAndStatus(companyId, TaskAssignmentStatus.PENDING);
        long overdueScreening = pendingTasks.stream()
                .filter(t -> t.getTaskType() == RecruitmentTaskType.APPLICATION_SCREENING)
                .filter(t -> t.getDueAt() != null && t.getDueAt().isBefore(LocalDateTime.now()))
                .count();

        long overdueDecision = pendingTasks.stream()
                .filter(t -> t.getTaskType() == RecruitmentTaskType.HIRING_DECISION)
                .filter(t -> t.getDueAt() != null && t.getDueAt().isBefore(LocalDateTime.now()))
                .count();

        long totalAssigned = taskRepository.countByCompanyId(companyId);
        long totalOverdue = overdueScreening + overdueDecision;
        double compliance = totalAssigned > 0 ? Math.max(0.0, Math.min(100.0, (1.0 - ((double) totalOverdue / totalAssigned)) * 100.0)) : 100.0;

        return RecruitmentSlaMetricsDto.builder()
                .averageScreeningHours(Math.round(avgScreeningHours * 10.0) / 10.0)
                .averageInterviewDecisionDays(Math.round(avgDecisionDays * 10.0) / 10.0)
                .overdueScreeningCount(overdueScreening)
                .overdueDecisionCount(overdueDecision)
                .slaCompliancePercentage(Math.round(compliance * 10.0) / 10.0)
                .slaAdherencePercentage(Math.round(compliance * 10.0) / 10.0)
                .build();
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist recruitment audit log: {}", e.getMessage());
            }
        }
    }

    private RecruitmentTaskAssignmentDto mapToDto(RecruitmentTaskAssignment t) {
        boolean isOverdue = t.getDueAt() != null &&
                t.getStatus() != TaskAssignmentStatus.COMPLETED &&
                t.getStatus() != TaskAssignmentStatus.CANCELLED &&
                t.getDueAt().isBefore(LocalDateTime.now());

        return RecruitmentTaskAssignmentDto.builder()
                .id(t.getId())
                .applicationId(t.getApplicationId())
                .jobId(t.getJobId())
                .companyId(t.getCompanyId())
                .assigneeId(t.getAssigneeId())
                .assigneeName(t.getAssigneeName())
                .assigneeRole(t.getAssigneeRole())
                .taskType(t.getTaskType())
                .status(t.getStatus())
                .dueAt(t.getDueAt())
                .completedAt(t.getCompletedAt())
                .assignedByUserId(t.getAssignedByUserId())
                .notes(t.getNotes())
                .isOverdue(isOverdue)
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }
}
