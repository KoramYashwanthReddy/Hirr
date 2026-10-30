package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.EvaluationOutcome;
import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine;
import com.hyrrapp.modules.recruitment.service.RecruitmentTaskService;
import com.hyrrapp.modules.recruitment.service.RecruitmentWorkflowAutomationService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentWorkflowAutomationServiceImpl implements RecruitmentWorkflowAutomationService {

    private final JobApplicationRepository jobApplicationRepository;
    private final CandidateScreeningRulesEngine screeningRulesEngine;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;
    private final RecruitmentTaskService recruitmentTaskService;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentWorkflowRuleDto> getWorkflowRules(Long companyId) {
        return List.of(
                RecruitmentWorkflowRuleDto.builder()
                        .ruleKey("RULE_AUTO_SCREEN_ON_APPLY")
                        .name("Auto-Transition to Screening on Submission")
                        .triggerEvent("APPLICATION_SUBMITTED")
                        .conditionSummary("When candidate submits application and status is APPLIED")
                        .actions(List.of("Transition status to SCREENING via Lifecycle Engine", "Create initial screening task for recruiter"))
                        .active(true)
                        .build(),
                RecruitmentWorkflowRuleDto.builder()
                        .ruleKey("RULE_AUTO_ADVANCE_QUALIFIED")
                        .name("Auto-Advance Qualified Screening Candidates")
                        .triggerEvent("SCREENING_EVALUATED")
                        .conditionSummary("When screening overallResult is PASS and totalScore >= passingScore")
                        .actions(List.of("Transition status to SHORTLISTED via Lifecycle Engine", "Create interview evaluation task"))
                        .active(true)
                        .build(),
                RecruitmentWorkflowRuleDto.builder()
                        .ruleKey("RULE_AUTO_REJECT_DISQUALIFIED")
                        .name("Auto-Reject Disqualified Screening Candidates")
                        .triggerEvent("SCREENING_EVALUATED")
                        .conditionSummary("When screening overallResult is FAIL or critical knockout criteria failed")
                        .actions(List.of("Transition status to REJECTED via Lifecycle Engine", "Record audit outcome"))
                        .active(true)
                        .build(),
                RecruitmentWorkflowRuleDto.builder()
                        .ruleKey("RULE_ESCALATE_NEEDS_REVIEW")
                        .name("Create Second Opinion Task on Ambiguous Screening")
                        .triggerEvent("SCREENING_EVALUATED")
                        .conditionSummary("When screening overallResult is NEEDS_REVIEW or score within tolerance band")
                        .actions(List.of("Create SECOND_OPINION task for hiring manager", "Hold application in current stage"))
                        .active(true)
                        .build()
        );
    }

    @Override
    @Transactional
    public RecruitmentWorkflowExecutionResultDto executeWorkflowAction(Long companyId, RecruitmentWorkflowActionRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        String event = request.getTriggerEvent() != null ? request.getTriggerEvent().trim().toUpperCase() : "SCREENING_EVALUATED";
        RecruitmentWorkflowExecutionResultDto result = RecruitmentWorkflowExecutionResultDto.builder()
                .applicationId(application.getId())
                .companyId(companyId)
                .triggerEvent(event)
                .timestamp(LocalDateTime.now())
                .build();

        if ("APPLICATION_SUBMITTED".equals(event)) {
            handleApplicationSubmitted(application, request, user, result);
        } else {
            handleScreeningEvaluated(application, request, user, result);
        }

        recordAuditLog("EXECUTE_WORKFLOW_ACTION", companyId, "APPLICATION", application.getId(), user,
                "Executed workflow action: event=" + event + ", resultingStatus=" + result.getResultingStatus() +
                        ", createdTaskId=" + result.getCreatedTaskId());

        return result;
    }

    private void handleApplicationSubmitted(JobApplication application, RecruitmentWorkflowActionRequest request,
                                            User actor, RecruitmentWorkflowExecutionResultDto result) {
        if (application.getStatus() == ApplicationStatus.APPLIED) {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(application.getId())
                    .targetStatus(ApplicationStatus.SCREENING)
                    .reason("Automated workflow: application submitted and routed to initial screening")
                    .notes(request.getOverrideNotes())
                    .expectedVersion(application.getVersion())
                    .actorEmail(actor.getEmail())
                    .actorRole("RECRUITER")
                    .candidateInitiated(false)
                    .build();

            applicationLifecycleEngine.executeTransition(cmd);
            result.setActionExecuted(true);
            result.setResultingStatus(ApplicationStatus.SCREENING);
            result.setExecutionMessage("Application transitioned from APPLIED to SCREENING via Lifecycle Engine.");
        } else {
            result.setActionExecuted(false);
            result.setResultingStatus(application.getStatus());
            result.setExecutionMessage("Application already in status " + application.getStatus() + "; no status transition executed.");
        }

        if (request.getDefaultAssigneeId() != null) {
            AssignTaskRequest taskReq = AssignTaskRequest.builder()
                    .applicationId(application.getId())
                    .jobId(application.getJobId())
                    .assigneeId(request.getDefaultAssigneeId())
                    .assigneeRole(request.getDefaultAssigneeRole() != null ? request.getDefaultAssigneeRole() : "RECRUITER")
                    .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                    .dueAt(LocalDateTime.now().plusHours(48))
                    .notes("Automated screening assignment on application submission.")
                    .build();

            RecruitmentTaskAssignmentDto createdTask = recruitmentTaskService.assignTask(
                    application.getCompanyId(), taskReq, actor.getEmail());
            result.setCreatedTaskId(createdTask.getId());
            result.setCreatedTaskType(createdTask.getTaskType().name());
        }
    }

    private void handleScreeningEvaluated(JobApplication application, RecruitmentWorkflowActionRequest request,
                                          User actor, RecruitmentWorkflowExecutionResultDto result) {
        CandidateScreeningEvaluationResultDto evaluation = screeningRulesEngine.evaluateApplication(
                application.getId());

        EvaluationOutcome outcome = evaluation.getOverallResult();

        if (outcome == EvaluationOutcome.PASS && Boolean.TRUE.equals(evaluation.getIsQualified())) {
            // Qualified: advance to SHORTLISTED via Lifecycle Engine
            if (application.getStatus() == ApplicationStatus.SCREENING || application.getStatus() == ApplicationStatus.APPLIED) {
                ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                        .applicationId(application.getId())
                        .targetStatus(ApplicationStatus.SHORTLISTED)
                        .reason("Automated workflow: candidate qualified through screening rules engine (score: "
                                + evaluation.getTotalScore() + "/" + evaluation.getPassingScore() + ")")
                        .notes(request.getOverrideNotes())
                        .expectedVersion(application.getVersion())
                        .actorEmail(actor.getEmail())
                        .actorRole("RECRUITER")
                        .candidateInitiated(false)
                        .build();

                applicationLifecycleEngine.executeTransition(cmd);
                result.setResultingStatus(ApplicationStatus.SHORTLISTED);
            } else {
                result.setResultingStatus(application.getStatus());
            }

            result.setActionExecuted(true);
            result.setExecutionMessage("Candidate passed screening criteria and was advanced to SHORTLISTED.");

            if (request.getDefaultAssigneeId() != null) {
                AssignTaskRequest taskReq = AssignTaskRequest.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .assigneeId(request.getDefaultAssigneeId())
                        .assigneeRole(request.getDefaultAssigneeRole() != null ? request.getDefaultAssigneeRole() : "INTERVIEWER")
                        .taskType(RecruitmentTaskType.INTERVIEW_EVALUATION)
                        .dueAt(LocalDateTime.now().plusDays(3))
                        .notes("Automated interview evaluation task for shortlisted candidate.")
                        .build();

                RecruitmentTaskAssignmentDto task = recruitmentTaskService.assignTask(
                        application.getCompanyId(), taskReq, actor.getEmail());
                result.setCreatedTaskId(task.getId());
                result.setCreatedTaskType(task.getTaskType().name());
            }
        } else if (outcome == EvaluationOutcome.FAIL) {
            // Disqualified: reject application via Lifecycle Engine
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(application.getId())
                    .targetStatus(ApplicationStatus.REJECTED)
                    .reason("Automated workflow: candidate failed deterministic screening criteria: " + evaluation.getSummary())
                    .notes(request.getOverrideNotes())
                    .expectedVersion(application.getVersion())
                    .actorEmail(actor.getEmail())
                    .actorRole("RECRUITER")
                    .candidateInitiated(false)
                    .build();

            applicationLifecycleEngine.executeTransition(cmd);
            result.setActionExecuted(true);
            result.setResultingStatus(ApplicationStatus.REJECTED);
            result.setExecutionMessage("Candidate disqualified by screening rules; transitioned to REJECTED.");
        } else {
            // Needs review or incomplete: assign second opinion review task
            result.setActionExecuted(true);
            result.setResultingStatus(application.getStatus());
            result.setExecutionMessage("Screening outcome is " + outcome + "; created second review task.");

            if (request.getDefaultAssigneeId() != null) {
                AssignTaskRequest taskReq = AssignTaskRequest.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .assigneeId(request.getDefaultAssigneeId())
                        .assigneeRole(request.getDefaultAssigneeRole() != null ? request.getDefaultAssigneeRole() : "HIRING_MANAGER")
                        .taskType(RecruitmentTaskType.SECOND_OPINION)
                        .dueAt(LocalDateTime.now().plusHours(24))
                        .notes("Automated second opinion task for screening review: " + evaluation.getSummary())
                        .build();

                RecruitmentTaskAssignmentDto task = recruitmentTaskService.assignTask(
                        application.getCompanyId(), taskReq, actor.getEmail());
                result.setCreatedTaskId(task.getId());
                result.setCreatedTaskType(task.getTaskType().name());
            }
        }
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
                log.warn("Failed to persist recruitment workflow audit log: {}", e.getMessage());
            }
        }
    }
}

