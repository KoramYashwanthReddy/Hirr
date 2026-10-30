package com.hyrrapp.modules.application.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationCollaborationComment;
import com.hyrrapp.modules.application.entity.ApplicationFollowupTask;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.enums.CommentVisibility;
import com.hyrrapp.modules.application.enums.FollowupTaskStatus;
import com.hyrrapp.modules.application.enums.TaskPriority;
import com.hyrrapp.modules.application.repository.ApplicationCollaborationCommentRepository;
import com.hyrrapp.modules.application.repository.ApplicationFollowupTaskRepository;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.application.service.CandidateCollaborationService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateCollaborationServiceImpl implements CandidateCollaborationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationCollaborationCommentRepository commentRepository;
    private final ApplicationFollowupTaskRepository followupTaskRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final InterviewRepository interviewRepository;
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;

    @Override
    @Transactional
    public JobApplicationResponse assignHiringManager(Long applicationId, HiringManagerAssignmentRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "ASSIGN_HIRING_MANAGER");
        User actor = resolveUser(userEmail);

        Long hmUserId = request.getHiringManagerUserId();
        User hiringManager = userRepository.findById(hmUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", hmUserId));

        // Validate that user is a member of this company with appropriate role
        validateCompanyMemberRole(application.getCompanyId(), hmUserId, List.of("HIRING_MANAGER", "COMPANY_ADMIN", "COMPANY_OWNER"));

        application.setAssignedHiringManagerId(hmUserId);
        application.setHiringManagerAssignedAt(LocalDateTime.now());
        application.setHiringManagerAssignedById(actor.getId());

        JobApplication saved = jobApplicationRepository.save(application);
        log.info("Application ID {} assigned to hiring manager ID {} by {}", applicationId, hmUserId, userEmail);

        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse unassignHiringManager(Long applicationId, String notes, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "UNASSIGN_HIRING_MANAGER");

        application.setAssignedHiringManagerId(null);
        application.setHiringManagerAssignedAt(null);
        application.setHiringManagerAssignedById(null);

        JobApplication saved = jobApplicationRepository.save(application);
        log.info("Application ID {} unassigned from hiring manager by {}", applicationId, userEmail);

        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public ApplicationCommentDto addComment(Long applicationId, CreateApplicationCommentRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "ADD_INTERNAL_COMMENT");
        enforceFeatureAccess(application.getCompanyId(), "recruiter.pipeline.internal_comments", "Internal Candidate Comments & Threads");

        User actor = resolveUser(userEmail);
        String actorRole = resolveUserRole(application.getCompanyId(), actor.getId());

        ApplicationCollaborationComment comment = ApplicationCollaborationComment.builder()
                .applicationId(application.getId())
                .companyId(application.getCompanyId())
                .authorUserId(actor.getId())
                .authorName(actor.getName() != null && !actor.getName().isBlank() ? actor.getName() : actor.getEmail())
                .authorRole(actorRole)
                .commentText(request.getCommentText().trim())
                .visibility(request.getVisibility() != null ? request.getVisibility() : CommentVisibility.TEAM)
                .isEdited(false)
                .build();

        ApplicationCollaborationComment saved = commentRepository.save(comment);
        log.info("User {} added internal comment ID {} to application ID {}", userEmail, saved.getId(), applicationId);

        return mapToCommentDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationCommentDto> getComments(Long applicationId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "VIEW_INTERNAL_COMMENTS");
        enforceFeatureAccess(application.getCompanyId(), "recruiter.pipeline.internal_comments", "Internal Candidate Comments & Threads");

        return commentRepository.findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(application.getCompanyId(), applicationId)
                .stream()
                .map(this::mapToCommentDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteComment(Long applicationId, Long commentId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "DELETE_INTERNAL_COMMENT");
        User actor = resolveUser(userEmail);

        ApplicationCollaborationComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationCollaborationComment", "id", commentId));

        if (!Objects.equals(comment.getApplicationId(), applicationId) || !Objects.equals(comment.getCompanyId(), application.getCompanyId())) {
            throw new BadRequestException("Comment does not belong to the specified application");
        }

        // Only author or company admin/owner can delete comment
        boolean isAuthor = Objects.equals(comment.getAuthorUserId(), actor.getId());
        boolean isAdmin = isCompanyAdminOrOwner(application.getCompanyId(), actor.getId());
        if (!isAuthor && !isAdmin) {
            throw new AccessDeniedException("Only the comment author or company administrators can delete internal comments");
        }

        commentRepository.delete(comment);
        log.info("User {} deleted internal comment ID {} from application ID {}", userEmail, commentId, applicationId);
    }

    @Override
    @Transactional
    public ApplicationFollowupTaskDto createTask(Long applicationId, CreateFollowupTaskRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "CREATE_TASK");
        enforceFeatureAccess(application.getCompanyId(), "recruiter.pipeline.followup_tasks", "Candidate Follow-up Tasks & Deadlines");

        User creator = resolveUser(userEmail);
        User assignee = userRepository.findById(request.getAssignedUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssignedUserId()));

        validateCompanyMember(application.getCompanyId(), assignee.getId());
        String assigneeRole = resolveUserRole(application.getCompanyId(), assignee.getId());

        ApplicationFollowupTask task = ApplicationFollowupTask.builder()
                .applicationId(application.getId())
                .companyId(application.getCompanyId())
                .jobId(application.getJobId() != null ? application.getJobId() : 0L)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .assignedUserId(assignee.getId())
                .assignedUserName(assignee.getName() != null && !assignee.getName().isBlank() ? assignee.getName() : assignee.getEmail())
                .assignedUserRole(assigneeRole)
                .priority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM)
                .status(FollowupTaskStatus.PENDING)
                .dueAt(request.getDueAt())
                .createdByUserId(creator.getId())
                .build();

        ApplicationFollowupTask saved = followupTaskRepository.save(task);
        log.info("Task ID {} created for application ID {} assigned to user ID {}", saved.getId(), applicationId, assignee.getId());

        return mapToTaskDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationFollowupTaskDto> getTasks(Long applicationId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "VIEW_TASKS");
        enforceFeatureAccess(application.getCompanyId(), "recruiter.pipeline.followup_tasks", "Candidate Follow-up Tasks & Deadlines");

        return followupTaskRepository.findByCompanyIdAndApplicationIdOrderByDueAtAsc(application.getCompanyId(), applicationId)
                .stream()
                .map(this::mapToTaskDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ApplicationFollowupTaskDto updateTask(Long applicationId, Long taskId, UpdateFollowupTaskRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "UPDATE_TASK");
        enforceFeatureAccess(application.getCompanyId(), "recruiter.pipeline.followup_tasks", "Candidate Follow-up Tasks & Deadlines");

        ApplicationFollowupTask task = followupTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationFollowupTask", "id", taskId));

        if (!Objects.equals(task.getApplicationId(), applicationId) || !Objects.equals(task.getCompanyId(), application.getCompanyId())) {
            throw new BadRequestException("Task does not belong to specified application");
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            task.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription());
        }
        if (request.getPriority() != null) {
            task.setPriority(request.getPriority());
        }
        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
            if (request.getStatus() == FollowupTaskStatus.COMPLETED) {
                task.setCompletedAt(LocalDateTime.now());
                User actor = resolveUser(userEmail);
                task.setCompletedByUserId(actor.getId());
            }
        }
        if (request.getDueAt() != null) {
            task.setDueAt(request.getDueAt());
        }
        if (request.getAssignedUserId() != null && !Objects.equals(request.getAssignedUserId(), task.getAssignedUserId())) {
            User newAssignee = userRepository.findById(request.getAssignedUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssignedUserId()));
            validateCompanyMember(application.getCompanyId(), newAssignee.getId());
            task.setAssignedUserId(newAssignee.getId());
            task.setAssignedUserName(newAssignee.getName() != null && !newAssignee.getName().isBlank() ? newAssignee.getName() : newAssignee.getEmail());
            task.setAssignedUserRole(resolveUserRole(application.getCompanyId(), newAssignee.getId()));
        }

        ApplicationFollowupTask saved = followupTaskRepository.save(task);
        return mapToTaskDto(saved);
    }

    @Override
    @Transactional
    public ApplicationFollowupTaskDto completeTask(Long applicationId, Long taskId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "COMPLETE_TASK");
        User actor = resolveUser(userEmail);

        ApplicationFollowupTask task = followupTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationFollowupTask", "id", taskId));

        if (!Objects.equals(task.getApplicationId(), applicationId) || !Objects.equals(task.getCompanyId(), application.getCompanyId())) {
            throw new BadRequestException("Task does not belong to specified application");
        }

        task.setStatus(FollowupTaskStatus.COMPLETED);
        task.setCompletedAt(LocalDateTime.now());
        task.setCompletedByUserId(actor.getId());

        ApplicationFollowupTask saved = followupTaskRepository.save(task);
        return mapToTaskDto(saved);
    }

    @Override
    @Transactional
    public ApplicationFollowupTaskDto cancelTask(Long applicationId, Long taskId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "CANCEL_TASK");

        ApplicationFollowupTask task = followupTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("ApplicationFollowupTask", "id", taskId));

        if (!Objects.equals(task.getApplicationId(), applicationId) || !Objects.equals(task.getCompanyId(), application.getCompanyId())) {
            throw new BadRequestException("Task does not belong to specified application");
        }

        task.setStatus(FollowupTaskStatus.CANCELLED);
        ApplicationFollowupTask saved = followupTaskRepository.save(task);
        return mapToTaskDto(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse updateTags(Long applicationId, CandidateTagsUpdateRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "UPDATE_TAGS");

        String tagsStr = (request.getTags() != null && !request.getTags().isEmpty())
                ? String.join(",", request.getTags().stream().map(String::trim).filter(s -> !s.isBlank()).toList())
                : null;

        application.setCandidateTags(tagsStr);
        JobApplication saved = jobApplicationRepository.save(application);
        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobApplicationResponse updateNextAction(Long applicationId, NextActionUpdateRequest request, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "UPDATE_NEXT_ACTION");

        application.setNextAction(request.getNextAction() != null ? request.getNextAction().trim() : null);
        application.setNextActionDueAt(request.getDueAt());

        JobApplication saved = jobApplicationRepository.save(application);
        return JobApplicationResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationTimelineEventDto> getTimeline(Long applicationId, String userEmail) {
        JobApplication application = getAndAuthorizeApplication(applicationId, userEmail, "VIEW_TIMELINE");
        List<ApplicationTimelineEventDto> timeline = new ArrayList<>();

        // 1. Application Submission Event
        timeline.add(ApplicationTimelineEventDto.builder()
                .id("sub-" + application.getId())
                .eventType("SUBMISSION")
                .timestamp(application.getCreatedAt() != null ? application.getCreatedAt() : LocalDateTime.now())
                .actorName(application.getCandidateNameSnapshot() != null ? application.getCandidateNameSnapshot() : "Candidate")
                .actorRole("CANDIDATE")
                .summary("Application Submitted")
                .detail("Candidate applied for " + (application.getJobTitle() != null ? application.getJobTitle() : "job"))
                .metadata(Map.of("status", application.getStatus().name()))
                .build());

        // 2. Status History Transitions
        List<ApplicationStatusHistory> historyList = statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(applicationId);
        for (ApplicationStatusHistory hist : historyList) {
            String actorName = "Recruiter";
            if (hist.getChangedBy() != null) {
                actorName = hist.getChangedBy().getName() != null && !hist.getChangedBy().getName().isBlank()
                        ? hist.getChangedBy().getName()
                        : hist.getChangedBy().getEmail();
            }
            String prev = hist.getPreviousStatus() != null ? hist.getPreviousStatus().name() : "INITIAL";
            String next = hist.getNewStatus() != null ? hist.getNewStatus().name() : "UPDATED";
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("stat-" + hist.getId())
                    .eventType("STAGE_TRANSITION")
                    .timestamp(hist.getChangedAt() != null ? hist.getChangedAt() : LocalDateTime.now())
                    .actorName(actorName)
                    .actorRole(hist.getActorRole() != null ? hist.getActorRole() : "RECRUITER")
                    .summary("Stage changed to " + next)
                    .detail(hist.getReason() != null ? hist.getReason() : "Transitioned from " + prev)
                    .metadata(Map.of("fromStatus", prev, "toStatus", next))
                    .build());
        }

        // 3. Recruiter Assignment
        if (application.getAssignedRecruiterId() != null && application.getAssignedAt() != null) {
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("assign-rec-" + application.getId())
                    .eventType("RECRUITER_ASSIGNMENT")
                    .timestamp(application.getAssignedAt())
                    .actorName("Hiring Team")
                    .actorRole("RECRUITER")
                    .summary("Recruiter Assigned")
                    .detail("Application assigned to recruiter #" + application.getAssignedRecruiterId())
                    .metadata(Map.of("recruiterId", application.getAssignedRecruiterId()))
                    .build());
        }

        // 4. Hiring Manager Assignment
        if (application.getAssignedHiringManagerId() != null && application.getHiringManagerAssignedAt() != null) {
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("assign-hm-" + application.getId())
                    .eventType("HIRING_MANAGER_ASSIGNMENT")
                    .timestamp(application.getHiringManagerAssignedAt())
                    .actorName("Hiring Team")
                    .actorRole("HIRING_MANAGER")
                    .summary("Hiring Manager Assigned")
                    .detail("Application assigned to hiring manager #" + application.getAssignedHiringManagerId())
                    .metadata(Map.of("hiringManagerId", application.getAssignedHiringManagerId()))
                    .build());
        }

        // 5. Internal Collaboration Comments
        List<ApplicationCollaborationComment> comments = commentRepository.findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(application.getCompanyId(), applicationId);
        for (ApplicationCollaborationComment comment : comments) {
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("comm-" + comment.getId())
                    .eventType("COMMENT")
                    .timestamp(comment.getCreatedAt())
                    .actorName(comment.getAuthorName())
                    .actorRole(comment.getAuthorRole())
                    .summary("Internal Comment Added")
                    .detail(comment.getCommentText())
                    .metadata(Map.of("visibility", comment.getVisibility().name()))
                    .build());
        }

        // 6. Follow-up Tasks
        List<ApplicationFollowupTask> tasks = followupTaskRepository.findByCompanyIdAndApplicationIdOrderByDueAtAsc(application.getCompanyId(), applicationId);
        for (ApplicationFollowupTask task : tasks) {
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("task-" + task.getId())
                    .eventType("TASK")
                    .timestamp(task.getCreatedAt())
                    .actorName(task.getAssignedUserName() != null ? task.getAssignedUserName() : "Team Member")
                    .actorRole(task.getAssignedUserRole() != null ? task.getAssignedUserRole() : "TASK_ASSIGNEE")
                    .summary("Task: " + task.getTitle())
                    .detail("Status: " + task.getStatus() + ", Priority: " + task.getPriority() + (task.getDueAt() != null ? ", Due: " + task.getDueAt() : ""))
                    .metadata(Map.of("taskId", task.getId(), "status", task.getStatus().name()))
                    .build());
        }

        // 7. Interviews
        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        for (Interview interview : interviews) {
            String candName = application.getCandidateNameSnapshot() != null ? application.getCandidateNameSnapshot() : "Candidate";
            String interviewerName = (interview.getInterviewer() != null && interview.getInterviewer().getName() != null)
                    ? interview.getInterviewer().getName()
                    : "Interviewer";
            timeline.add(ApplicationTimelineEventDto.builder()
                    .id("int-" + interview.getId())
                    .eventType("INTERVIEW")
                    .timestamp(interview.getScheduledAt() != null ? interview.getScheduledAt() : LocalDateTime.now())
                    .actorName(interviewerName)
                    .actorRole("INTERVIEWER")
                    .summary("Interview " + (interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED"))
                    .detail("Round " + (interview.getRound() != null ? interview.getRound().name() : "1") + " for " + candName)
                    .metadata(Map.of("interviewId", interview.getId(), "status", interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED"))
                    .build());
        }

        // Sort entire timeline chronologically descending
        timeline.sort(Comparator.comparing(ApplicationTimelineEventDto::getTimestamp).reversed());
        return timeline;
    }

    @Override
    @Transactional
    public AtsBulkOperationResponse executeBulkAssignment(CollaborativeBulkAssignmentRequest request, String userEmail) {
        if (request.getApplicationIds() == null || request.getApplicationIds().isEmpty()) {
            throw new BadRequestException("At least one application ID must be provided");
        }

        JobApplication firstApp = jobApplicationRepository.findById(request.getApplicationIds().get(0))
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", request.getApplicationIds().get(0)));
        Long companyId = firstApp.getCompanyId();

        // Enforce subscription entitlements
        enforceFeatureAccess(companyId, "recruiter.pipeline.bulk_operations", "Bulk Candidate Pipeline Operations");
        enforceBulkBatchLimit(companyId, request.getApplicationIds().size());

        User actor = resolveUser(userEmail);
        User assignee = userRepository.findById(request.getAssigneeUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssigneeUserId()));
        validateCompanyMember(companyId, assignee.getId());

        boolean isHiringManager = "HIRING_MANAGER".equalsIgnoreCase(request.getAssigneeRole());
        List<AtsBulkItemResult> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long appId : request.getApplicationIds()) {
            try {
                JobApplication app = jobApplicationRepository.findById(appId)
                        .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", appId));

                if (!Objects.equals(app.getCompanyId(), companyId)) {
                    results.add(AtsBulkItemResult.builder()
                            .applicationId(appId)
                            .success(false)
                            .errorMessage("Application belongs to different company")
                            .build());
                    failureCount++;
                    continue;
                }

                if (isHiringManager) {
                    app.setAssignedHiringManagerId(assignee.getId());
                    app.setHiringManagerAssignedAt(LocalDateTime.now());
                    app.setHiringManagerAssignedById(actor.getId());
                } else {
                    app.setAssignedRecruiterId(assignee.getId());
                    app.setAssignedAt(LocalDateTime.now());
                    app.setAssignedByUserId(actor.getId());
                }

                jobApplicationRepository.save(app);
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(true)
                        .assignedRecruiterId(isHiringManager ? null : assignee.getId())
                        .status(app.getStatus())
                        .build());
                successCount++;
            } catch (Exception ex) {
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .build());
                failureCount++;
            }
        }

        log.info("Bulk assignment executed by {}: {} succeeded, {} failed", userEmail, successCount, failureCount);
        return AtsBulkOperationResponse.builder()
                .totalRequested(request.getApplicationIds().size())
                .successCount(successCount)
                .failureCount(failureCount)
                .results(results)
                .build();
    }

    @Override
    @Transactional
    public AtsBulkOperationResponse executeBulkTags(CollaborativeBulkTagsRequest request, String userEmail) {
        if (request.getApplicationIds() == null || request.getApplicationIds().isEmpty()) {
            throw new BadRequestException("At least one application ID must be provided");
        }

        JobApplication firstApp = jobApplicationRepository.findById(request.getApplicationIds().get(0))
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", request.getApplicationIds().get(0)));
        Long companyId = firstApp.getCompanyId();

        enforceFeatureAccess(companyId, "recruiter.pipeline.bulk_operations", "Bulk Candidate Pipeline Operations");
        enforceBulkBatchLimit(companyId, request.getApplicationIds().size());

        List<AtsBulkItemResult> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;
        String action = request.getAction() != null ? request.getAction().toUpperCase() : "ADD";

        for (Long appId : request.getApplicationIds()) {
            try {
                JobApplication app = jobApplicationRepository.findById(appId)
                        .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", appId));

                if (!Objects.equals(app.getCompanyId(), companyId)) {
                    results.add(AtsBulkItemResult.builder()
                            .applicationId(appId)
                            .success(false)
                            .errorMessage("Application belongs to different company")
                            .build());
                    failureCount++;
                    continue;
                }

                Set<String> existingTags = new LinkedHashSet<>();
                if (app.getCandidateTags() != null && !app.getCandidateTags().isBlank()) {
                    for (String t : app.getCandidateTags().split(",")) {
                        if (!t.trim().isBlank()) existingTags.add(t.trim());
                    }
                }

                if ("SET".equals(action)) {
                    existingTags.clear();
                    existingTags.addAll(request.getTags().stream().map(String::trim).filter(s -> !s.isBlank()).toList());
                } else if ("REMOVE".equals(action)) {
                    existingTags.removeAll(request.getTags().stream().map(String::trim).toList());
                } else { // ADD
                    existingTags.addAll(request.getTags().stream().map(String::trim).filter(s -> !s.isBlank()).toList());
                }

                app.setCandidateTags(existingTags.isEmpty() ? null : String.join(",", existingTags));
                jobApplicationRepository.save(app);
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(true)
                        .status(app.getStatus())
                        .build());
                successCount++;
            } catch (Exception ex) {
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .build());
                failureCount++;
            }
        }

        log.info("Bulk tags executed by {}: {} succeeded, {} failed", userEmail, successCount, failureCount);
        return AtsBulkOperationResponse.builder()
                .totalRequested(request.getApplicationIds().size())
                .successCount(successCount)
                .failureCount(failureCount)
                .results(results)
                .build();
    }

    @Override
    @Transactional
    public AtsBulkOperationResponse executeBulkTasks(CollaborativeBulkTaskRequest request, String userEmail) {
        if (request.getApplicationIds() == null || request.getApplicationIds().isEmpty()) {
            throw new BadRequestException("At least one application ID must be provided");
        }

        JobApplication firstApp = jobApplicationRepository.findById(request.getApplicationIds().get(0))
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", request.getApplicationIds().get(0)));
        Long companyId = firstApp.getCompanyId();

        enforceFeatureAccess(companyId, "recruiter.pipeline.bulk_operations", "Bulk Candidate Pipeline Operations");
        enforceFeatureAccess(companyId, "recruiter.pipeline.followup_tasks", "Candidate Follow-up Tasks & Deadlines");
        enforceBulkBatchLimit(companyId, request.getApplicationIds().size());

        User creator = resolveUser(userEmail);
        User assignee = userRepository.findById(request.getAssignedUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssignedUserId()));
        validateCompanyMember(companyId, assignee.getId());
        String assigneeRole = resolveUserRole(companyId, assignee.getId());

        List<AtsBulkItemResult> results = new ArrayList<>();
        int successCount = 0;
        int failureCount = 0;

        for (Long appId : request.getApplicationIds()) {
            try {
                JobApplication app = jobApplicationRepository.findById(appId)
                        .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", appId));

                if (!Objects.equals(app.getCompanyId(), companyId)) {
                    results.add(AtsBulkItemResult.builder()
                            .applicationId(appId)
                            .success(false)
                            .errorMessage("Application belongs to different company")
                            .build());
                    failureCount++;
                    continue;
                }

                ApplicationFollowupTask task = ApplicationFollowupTask.builder()
                        .applicationId(app.getId())
                        .companyId(companyId)
                        .jobId(app.getJobId() != null ? app.getJobId() : 0L)
                        .title(request.getTitle().trim())
                        .description(request.getDescription())
                        .assignedUserId(assignee.getId())
                        .assignedUserName(assignee.getName() != null && !assignee.getName().isBlank() ? assignee.getName() : assignee.getEmail())
                        .assignedUserRole(assigneeRole)
                        .priority(request.getPriority() != null ? request.getPriority() : TaskPriority.MEDIUM)
                        .status(FollowupTaskStatus.PENDING)
                        .dueAt(request.getDueAt())
                        .createdByUserId(creator.getId())
                        .build();

                followupTaskRepository.save(task);
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(true)
                        .status(app.getStatus())
                        .build());
                successCount++;
            } catch (Exception ex) {
                results.add(AtsBulkItemResult.builder()
                        .applicationId(appId)
                        .success(false)
                        .errorMessage(ex.getMessage())
                        .build());
                failureCount++;
            }
        }

        log.info("Bulk tasks created by {}: {} succeeded, {} failed", userEmail, successCount, failureCount);
        return AtsBulkOperationResponse.builder()
                .totalRequested(request.getApplicationIds().size())
                .successCount(successCount)
                .failureCount(failureCount)
                .results(results)
                .build();
    }

    // --- Helper Validation & Mapping Methods ---

    private JobApplication getAndAuthorizeApplication(Long applicationId, String userEmail, String operation) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", applicationId));
        applicationRecruiterAuthorization.authorizeApplication(application, userEmail, operation);
        return application;
    }

    private User resolveUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private void validateCompanyMember(Long companyId, Long userId) {
        if (!companyMemberRepository.existsByCompanyIdAndUserId(companyId, userId)) {
            throw new BadRequestException("User ID " + userId + " is not an active member of company ID " + companyId);
        }
    }

    private void validateCompanyMemberRole(Long companyId, Long userId, List<String> allowedRoles) {
        validateCompanyMember(companyId, userId);
        String role = resolveUserRole(companyId, userId);
        if (!allowedRoles.contains(role)) {
            throw new BadRequestException("User role '" + role + "' is not authorized for this assignment");
        }
    }

    private String resolveUserRole(Long companyId, Long userId) {
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, userId)
                .map(cm -> cm.getRole() != null ? cm.getRole().name() : "RECRUITER")
                .orElse("RECRUITER");
    }

    private boolean isCompanyAdminOrOwner(Long companyId, Long userId) {
        String role = resolveUserRole(companyId, userId);
        return "COMPANY_ADMIN".equalsIgnoreCase(role) || "COMPANY_OWNER".equalsIgnoreCase(role);
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            if (!entitlementEvaluationService.hasCapability(billingAccountId, featureCode)) {
                throw new FeatureNotEntitledException(featureCode, billingAccountId,
                        "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
            }
        }
    }

    private void enforceBulkBatchLimit(Long companyId, int requestedSize) {
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            long limit = entitlementEvaluationService.getNumericLimit(billingAccountId, "recruiter.pipeline.bulk_batch_limit");
            if (limit > 0 && requestedSize > limit) {
                throw new QuotaExceededException("company.pipeline.bulk_operations_executed",
                        java.math.BigDecimal.valueOf(requestedSize),
                        java.math.BigDecimal.valueOf(limit),
                        java.math.BigDecimal.valueOf(requestedSize));
            }
        }
    }

    private ApplicationCommentDto mapToCommentDto(ApplicationCollaborationComment c) {
        return ApplicationCommentDto.builder()
                .id(c.getId())
                .applicationId(c.getApplicationId())
                .companyId(c.getCompanyId())
                .authorUserId(c.getAuthorUserId())
                .authorName(c.getAuthorName())
                .authorRole(c.getAuthorRole())
                .commentText(c.getCommentText())
                .visibility(c.getVisibility())
                .isEdited(c.getIsEdited())
                .editedAt(c.getEditedAt())
                .createdAt(c.getCreatedAt())
                .build();
    }

    private ApplicationFollowupTaskDto mapToTaskDto(ApplicationFollowupTask t) {
        boolean isOverdue = t.getDueAt() != null && t.getDueAt().isBefore(LocalDateTime.now())
                && t.getStatus() != FollowupTaskStatus.COMPLETED && t.getStatus() != FollowupTaskStatus.CANCELLED;

        return ApplicationFollowupTaskDto.builder()
                .id(t.getId())
                .applicationId(t.getApplicationId())
                .companyId(t.getCompanyId())
                .jobId(t.getJobId())
                .title(t.getTitle())
                .description(t.getDescription())
                .assignedUserId(t.getAssignedUserId())
                .assignedUserName(t.getAssignedUserName())
                .assignedUserRole(t.getAssignedUserRole())
                .priority(t.getPriority())
                .status(t.getStatus())
                .dueAt(t.getDueAt())
                .completedAt(t.getCompletedAt())
                .completedByUserId(t.getCompletedByUserId())
                .createdByUserId(t.getCreatedByUserId())
                .createdAt(t.getCreatedAt())
                .isOverdue(isOverdue)
                .build();
    }
}
