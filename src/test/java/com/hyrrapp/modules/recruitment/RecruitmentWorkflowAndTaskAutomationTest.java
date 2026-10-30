package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningAssessment;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.RecruitmentTaskAssignment;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.EvaluationOutcome;
import com.hyrrapp.modules.recruitment.enums.RecruitmentTaskType;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import com.hyrrapp.modules.recruitment.repository.ApplicationScreeningAssessmentRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.repository.RecruitmentTaskAssignmentRepository;
import com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentTaskServiceImpl;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentWorkflowAutomationServiceImpl;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 18 — Recruitment Workflow, Task Assignment & Automation Engine Tests")
class RecruitmentWorkflowAndTaskAutomationTest {

    @Mock
    private RecruitmentTaskAssignmentRepository taskRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationScreeningAssessmentRepository screeningAssessmentRepository;

    @Mock
    private HiringDecisionRepository hiringDecisionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private ObjectProvider<NotificationService> notificationServiceProvider;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    @Mock
    private CandidateScreeningRulesEngine screeningRulesEngine;

    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    private RecruitmentTaskServiceImpl taskService;
    private RecruitmentWorkflowAutomationServiceImpl workflowService;

    private User recruiter;
    private User reviewer;
    private JobApplication application;

    @BeforeEach
    void setUp() {
        lenient().when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);
        lenient().when(auditLogRepositoryProvider.getIfAvailable()).thenReturn(auditLogRepository);

        taskService = new RecruitmentTaskServiceImpl(
                taskRepository,
                jobApplicationRepository,
                screeningAssessmentRepository,
                hiringDecisionRepository,
                userRepository,
                companyAccessPolicyService,
                notificationServiceProvider,
                auditLogRepositoryProvider
        );

        workflowService = new RecruitmentWorkflowAutomationServiceImpl(
                jobApplicationRepository,
                screeningRulesEngine,
                applicationLifecycleEngine,
                taskService,
                userRepository,
                companyAccessPolicyService,
                auditLogRepositoryProvider
        );

        recruiter = User.builder()
                .id(101L)
                .email("recruiter@company.com")
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .build();

        reviewer = User.builder()
                .id(102L)
                .email("reviewer@company.com")
                .name("Bob Reviewer")
                .role(Role.HIRING_MANAGER)
                .build();

        application = JobApplication.builder()
                .id(501L)
                .jobId(201L)
                .companyId(10L)
                .userId(301L)
                .status(ApplicationStatus.APPLIED)
                .version(1L)
                .build();

        lenient().when(userRepository.findByEmail("recruiter@company.com")).thenReturn(Optional.of(recruiter));
        lenient().when(userRepository.findById(101L)).thenReturn(Optional.of(recruiter));
        lenient().when(userRepository.findById(102L)).thenReturn(Optional.of(reviewer));
    }

    @Nested
    @DisplayName("1. Task Assignment and Validation Tests")
    class TaskAssignmentTests {

        @Test
        @DisplayName("Should assign task successfully with valid parameters and notify assignee")
        void shouldAssignTaskSuccessfully() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(taskRepository.save(any(RecruitmentTaskAssignment.class))).thenAnswer(i -> {
                RecruitmentTaskAssignment t = i.getArgument(0);
                t.setId(1001L);
                return t;
            });

            AssignTaskRequest request = AssignTaskRequest.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .assigneeId(102L)
                    .assigneeRole("HIRING_MANAGER")
                    .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                    .dueAt(LocalDateTime.now().plusDays(2))
                    .notes("Please review qualifications")
                    .build();

            RecruitmentTaskAssignmentDto dto = taskService.assignTask(10L, request, "recruiter@company.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(1001L);
            assertThat(dto.getAssigneeId()).isEqualTo(102L);
            assertThat(dto.getTaskType()).isEqualTo(RecruitmentTaskType.APPLICATION_SCREENING);
            assertThat(dto.getStatus()).isEqualTo(TaskAssignmentStatus.PENDING);

            verify(companyAccessPolicyService).enforceRecruitmentAccess(10L, "recruiter@company.com", "UPDATE_JOB");
            verify(notificationService).createNotification(any(CreateNotificationCommand.class));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Should compute default 48-hour deadline when dueAt is not supplied")
        void shouldComputeDefaultDeadline() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(taskRepository.save(any(RecruitmentTaskAssignment.class))).thenAnswer(i -> {
                RecruitmentTaskAssignment t = i.getArgument(0);
                t.setId(1002L);
                return t;
            });

            AssignTaskRequest request = AssignTaskRequest.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .assigneeId(102L)
                    .assigneeRole("HIRING_MANAGER")
                    .taskType(RecruitmentTaskType.SECOND_OPINION)
                    .build();

            RecruitmentTaskAssignmentDto dto = taskService.assignTask(10L, request, "recruiter@company.com");

            assertThat(dto.getDueAt()).isNotNull();
            assertThat(dto.getDueAt()).isAfter(LocalDateTime.now().plusHours(47));
            assertThat(dto.getDueAt()).isBefore(LocalDateTime.now().plusHours(49));
        }

        @Test
        @DisplayName("Should reject task assignment if application belongs to another company")
        void shouldRejectCrossCompanyAssignment() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            AssignTaskRequest request = AssignTaskRequest.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .assigneeId(102L)
                    .assigneeRole("HIRING_MANAGER")
                    .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                    .build();

            assertThatThrownBy(() -> taskService.assignTask(999L, request, "recruiter@company.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }
    }

    @Nested
    @DisplayName("2. Task Reassignment and Cancellation Tests")
    class TaskReassignmentAndCancellationTests {

        @Test
        @DisplayName("Should reassign active task to new assignee and update deadline")
        void shouldReassignActiveTask() {
            RecruitmentTaskAssignment existing = RecruitmentTaskAssignment.builder()
                    .id(2001L)
                    .companyId(10L)
                    .applicationId(501L)
                    .jobId(201L)
                    .assigneeId(101L)
                    .assigneeName("Alice Recruiter")
                    .assigneeRole("RECRUITER")
                    .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                    .status(TaskAssignmentStatus.PENDING)
                    .dueAt(LocalDateTime.now().plusHours(12))
                    .build();

            when(taskRepository.findById(2001L)).thenReturn(Optional.of(existing));
            when(taskRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            LocalDateTime newDeadline = LocalDateTime.now().plusDays(4);
            ReassignTaskRequest request = ReassignTaskRequest.builder()
                    .newAssigneeId(102L)
                    .newAssigneeRole("HIRING_MANAGER")
                    .newDueAt(newDeadline)
                    .notes("Reassigning due to schedule conflict")
                    .build();

            RecruitmentTaskAssignmentDto updated = taskService.reassignTask(10L, 2001L, request, "recruiter@company.com");

            assertThat(updated.getAssigneeId()).isEqualTo(102L);
            assertThat(updated.getAssigneeRole()).isEqualTo("HIRING_MANAGER");
            assertThat(updated.getDueAt()).isEqualTo(newDeadline);
            assertThat(updated.getNotes()).contains("[REASSIGNED from Alice Recruiter]");

            verify(notificationService).createNotification(any(CreateNotificationCommand.class));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Should prevent reassignment of completed task")
        void shouldPreventReassigningCompletedTask() {
            RecruitmentTaskAssignment completed = RecruitmentTaskAssignment.builder()
                    .id(2002L)
                    .companyId(10L)
                    .status(TaskAssignmentStatus.COMPLETED)
                    .build();

            when(taskRepository.findById(2002L)).thenReturn(Optional.of(completed));

            ReassignTaskRequest request = ReassignTaskRequest.builder()
                    .newAssigneeId(102L)
                    .build();

            assertThatThrownBy(() -> taskService.reassignTask(10L, 2002L, request, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot reassign a task that is already COMPLETED");
        }

        @Test
        @DisplayName("Should cancel task and record cancellation reason")
        void shouldCancelTaskSuccessfully() {
            RecruitmentTaskAssignment task = RecruitmentTaskAssignment.builder()
                    .id(2003L)
                    .companyId(10L)
                    .status(TaskAssignmentStatus.PENDING)
                    .build();

            when(taskRepository.findById(2003L)).thenReturn(Optional.of(task));
            when(taskRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            CancelTaskRequest request = CancelTaskRequest.builder()
                    .reason("Candidate withdrew before screening completed")
                    .build();

            RecruitmentTaskAssignmentDto cancelled = taskService.cancelTask(10L, 2003L, request, "recruiter@company.com");

            assertThat(cancelled.getStatus()).isEqualTo(TaskAssignmentStatus.CANCELLED);
            assertThat(cancelled.getNotes()).contains("Candidate withdrew");
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Should reject cancelling already completed task")
        void shouldRejectCancellingCompletedTask() {
            RecruitmentTaskAssignment completed = RecruitmentTaskAssignment.builder()
                    .id(2004L)
                    .companyId(10L)
                    .status(TaskAssignmentStatus.COMPLETED)
                    .build();

            when(taskRepository.findById(2004L)).thenReturn(Optional.of(completed));

            CancelTaskRequest request = CancelTaskRequest.builder()
                    .reason("Position closed")
                    .build();

            assertThatThrownBy(() -> taskService.cancelTask(10L, 2004L, request, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot cancel an already completed");
        }
    }

    @Nested
    @DisplayName("3. Overdue Detection and SLA Metrics Tests")
    class OverdueDetectionAndSlaMetricsTests {

        @Test
        @DisplayName("Should scan and mark overdue tasks and notify assignees")
        void shouldScanAndMarkOverdueTasks() {
            RecruitmentTaskAssignment overdueTask1 = RecruitmentTaskAssignment.builder()
                    .id(3001L)
                    .companyId(10L)
                    .applicationId(501L)
                    .assigneeId(101L)
                    .taskType(RecruitmentTaskType.APPLICATION_SCREENING)
                    .status(TaskAssignmentStatus.PENDING)
                    .dueAt(LocalDateTime.now().minusHours(5))
                    .build();

            RecruitmentTaskAssignment overdueTask2 = RecruitmentTaskAssignment.builder()
                    .id(3002L)
                    .companyId(10L)
                    .applicationId(501L)
                    .assigneeId(102L)
                    .taskType(RecruitmentTaskType.HIRING_DECISION)
                    .status(TaskAssignmentStatus.IN_PROGRESS)
                    .dueAt(LocalDateTime.now().minusHours(1))
                    .build();

            when(taskRepository.findByCompanyIdAndStatusInAndDueAtBefore(eq(10L), anyList(), any(LocalDateTime.class)))
                    .thenReturn(List.of(overdueTask1, overdueTask2));

            int count = taskService.scanAndMarkOverdueTasks(10L, "recruiter@company.com");

            assertThat(count).isEqualTo(2);
            assertThat(overdueTask1.getStatus()).isEqualTo(TaskAssignmentStatus.OVERDUE);
            assertThat(overdueTask2.getStatus()).isEqualTo(TaskAssignmentStatus.OVERDUE);

            verify(notificationService, times(2)).createNotification(any(CreateNotificationCommand.class));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Should calculate recruitment SLA metrics accurately")
        void shouldCalculateSlaMetrics() {
            when(screeningAssessmentRepository.findByCompanyId(10L)).thenReturn(List.of());
            when(hiringDecisionRepository.findByCompanyId(10L)).thenReturn(List.of());
            when(taskRepository.findByCompanyIdAndStatus(10L, TaskAssignmentStatus.PENDING)).thenReturn(List.of());
            when(taskRepository.countByCompanyId(10L)).thenReturn(5L);

            RecruitmentSlaMetricsDto metrics = taskService.getSlaMetrics(10L);

            assertThat(metrics).isNotNull();
            assertThat(metrics.getOverdueScreeningCount()).isZero();
            assertThat(metrics.getOverdueDecisionCount()).isZero();
            assertThat(metrics.getSlaCompliancePercentage()).isEqualTo(100.0);
        }

        @Test
        @DisplayName("Should calculate recruitment workflow summary accurately")
        void shouldCalculateWorkflowSummary() {
            when(jobApplicationRepository.countByCompanyId(10L)).thenReturn(25L);
            when(screeningAssessmentRepository.countByCompanyIdAndStatus(10L, ScreeningAssessmentStatus.NOT_STARTED)).thenReturn(5L);
            when(screeningAssessmentRepository.countByCompanyIdAndStatus(10L, ScreeningAssessmentStatus.IN_PROGRESS)).thenReturn(3L);
            when(screeningAssessmentRepository.countByCompanyIdAndStatus(10L, ScreeningAssessmentStatus.COMPLETED)).thenReturn(17L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(10L, ApplicationStatus.INTERVIEW)).thenReturn(8L);
            when(hiringDecisionRepository.countByCompanyIdAndApprovalStatus(10L, ApprovalStatus.PENDING_APPROVAL)).thenReturn(2L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(10L, ApplicationStatus.OFFER)).thenReturn(4L);
            when(jobApplicationRepository.countByCompanyIdAndStatus(10L, ApplicationStatus.REJECTED)).thenReturn(6L);
            when(taskRepository.countByCompanyIdAndStatus(10L, TaskAssignmentStatus.PENDING)).thenReturn(4L);
            when(taskRepository.countByCompanyIdAndStatus(10L, TaskAssignmentStatus.IN_PROGRESS)).thenReturn(2L);
            when(taskRepository.findByCompanyIdAndStatus(10L, TaskAssignmentStatus.PENDING)).thenReturn(List.of());

            RecruitmentWorkflowSummaryDto summary = taskService.getWorkflowSummary(10L);

            assertThat(summary.getTotalApplications()).isEqualTo(25L);
            assertThat(summary.getPendingScreening()).isEqualTo(8L);
            assertThat(summary.getCompletedScreening()).isEqualTo(17L);
            assertThat(summary.getInInterview()).isEqualTo(8L);
            assertThat(summary.getActiveAssignmentsCount()).isEqualTo(6L);
        }
    }

    @Nested
    @DisplayName("4. Recruitment Workflow Automation Engine Tests")
    class WorkflowAutomationEngineTests {

        @Test
        @DisplayName("Should return available recruitment workflow rules definitions")
        void shouldReturnWorkflowRules() {
            List<RecruitmentWorkflowRuleDto> rules = workflowService.getWorkflowRules(10L);

            assertThat(rules).hasSize(4);
            assertThat(rules).anyMatch(r -> "RULE_AUTO_SCREEN_ON_APPLY".equals(r.getRuleKey()));
            assertThat(rules).anyMatch(r -> "RULE_AUTO_ADVANCE_QUALIFIED".equals(r.getRuleKey()));
            assertThat(rules).anyMatch(r -> "RULE_AUTO_REJECT_DISQUALIFIED".equals(r.getRuleKey()));
            assertThat(rules).anyMatch(r -> "RULE_ESCALATE_NEEDS_REVIEW".equals(r.getRuleKey()));
        }

        @Test
        @DisplayName("APPLICATION_SUBMITTED trigger should transition APPLIED application to SCREENING via Lifecycle Engine")
        void shouldHandleApplicationSubmittedWorkflow() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(taskRepository.save(any())).thenAnswer(i -> {
                RecruitmentTaskAssignment t = i.getArgument(0);
                t.setId(4001L);
                return t;
            });

            RecruitmentWorkflowActionRequest request = RecruitmentWorkflowActionRequest.builder()
                    .applicationId(501L)
                    .triggerEvent("APPLICATION_SUBMITTED")
                    .defaultAssigneeId(101L)
                    .defaultAssigneeRole("RECRUITER")
                    .build();

            RecruitmentWorkflowExecutionResultDto result = workflowService.executeWorkflowAction(10L, request, "recruiter@company.com");

            assertThat(result.isActionExecuted()).isTrue();
            assertThat(result.getResultingStatus()).isEqualTo(ApplicationStatus.SCREENING);
            assertThat(result.getCreatedTaskId()).isEqualTo(4001L);

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.SCREENING);
            assertThat(captor.getValue().getApplicationId()).isEqualTo(501L);
        }

        @Test
        @DisplayName("SCREENING_EVALUATED trigger with PASS should advance to SHORTLISTED via Lifecycle Engine and create interview task")
        void shouldHandleQualifiedScreeningEvaluation() {
            application.setStatus(ApplicationStatus.SCREENING);
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            CandidateScreeningEvaluationResultDto evalResult = CandidateScreeningEvaluationResultDto.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .companyId(10L)
                    .overallResult(EvaluationOutcome.PASS)
                    .isQualified(true)
                    .totalScore(new BigDecimal("92.0"))
                    .passingScore(new BigDecimal("70.0"))
                    .build();

            when(screeningRulesEngine.evaluateApplication(501L)).thenReturn(evalResult);
            when(taskRepository.save(any())).thenAnswer(i -> {
                RecruitmentTaskAssignment t = i.getArgument(0);
                t.setId(4002L);
                return t;
            });

            RecruitmentWorkflowActionRequest request = RecruitmentWorkflowActionRequest.builder()
                    .applicationId(501L)
                    .triggerEvent("SCREENING_EVALUATED")
                    .defaultAssigneeId(102L)
                    .defaultAssigneeRole("INTERVIEWER")
                    .build();

            RecruitmentWorkflowExecutionResultDto result = workflowService.executeWorkflowAction(10L, request, "recruiter@company.com");

            assertThat(result.isActionExecuted()).isTrue();
            assertThat(result.getResultingStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
            assertThat(result.getCreatedTaskId()).isEqualTo(4002L);

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        }

        @Test
        @DisplayName("SCREENING_EVALUATED trigger with FAIL should transition to REJECTED via Lifecycle Engine")
        void shouldHandleDisqualifiedScreeningEvaluation() {
            application.setStatus(ApplicationStatus.SCREENING);
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            CandidateScreeningEvaluationResultDto evalResult = CandidateScreeningEvaluationResultDto.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .companyId(10L)
                    .overallResult(EvaluationOutcome.FAIL)
                    .isQualified(false)
                    .totalScore(new BigDecimal("40.0"))
                    .passingScore(new BigDecimal("70.0"))
                    .summary("Failed mandatory degree requirement")
                    .build();

            when(screeningRulesEngine.evaluateApplication(501L)).thenReturn(evalResult);

            RecruitmentWorkflowActionRequest request = RecruitmentWorkflowActionRequest.builder()
                    .applicationId(501L)
                    .triggerEvent("SCREENING_EVALUATED")
                    .build();

            RecruitmentWorkflowExecutionResultDto result = workflowService.executeWorkflowAction(10L, request, "recruiter@company.com");

            assertThat(result.isActionExecuted()).isTrue();
            assertThat(result.getResultingStatus()).isEqualTo(ApplicationStatus.REJECTED);

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.REJECTED);
        }

        @Test
        @DisplayName("SCREENING_EVALUATED trigger with NEEDS_REVIEW should create second opinion task without invalid transition")
        void shouldHandleNeedsReviewScreeningEvaluation() {
            application.setStatus(ApplicationStatus.SCREENING);
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            CandidateScreeningEvaluationResultDto evalResult = CandidateScreeningEvaluationResultDto.builder()
                    .applicationId(501L)
                    .jobId(201L)
                    .companyId(10L)
                    .overallResult(EvaluationOutcome.NEEDS_REVIEW)
                    .isQualified(null)
                    .summary("Score 68/70 falls in review tolerance band")
                    .build();

            when(screeningRulesEngine.evaluateApplication(501L)).thenReturn(evalResult);
            when(taskRepository.save(any())).thenAnswer(i -> {
                RecruitmentTaskAssignment t = i.getArgument(0);
                t.setId(4003L);
                return t;
            });

            RecruitmentWorkflowActionRequest request = RecruitmentWorkflowActionRequest.builder()
                    .applicationId(501L)
                    .triggerEvent("SCREENING_EVALUATED")
                    .defaultAssigneeId(102L)
                    .defaultAssigneeRole("HIRING_MANAGER")
                    .build();

            RecruitmentWorkflowExecutionResultDto result = workflowService.executeWorkflowAction(10L, request, "recruiter@company.com");

            assertThat(result.isActionExecuted()).isTrue();
            assertThat(result.getResultingStatus()).isEqualTo(ApplicationStatus.SCREENING);
            assertThat(result.getCreatedTaskId()).isEqualTo(4003L);

            // Lifecycle engine shouldn't be asked to execute an arbitrary jump
            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }
    }

    @Nested
    @DisplayName("5. Tenant Isolation and Security Tests")
    class TenantIsolationTests {

        @Test
        @DisplayName("Should prevent cross-tenant workflow execution")
        void shouldPreventCrossTenantWorkflowExecution() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            RecruitmentWorkflowActionRequest request = RecruitmentWorkflowActionRequest.builder()
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> workflowService.executeWorkflowAction(999L, request, "recruiter@company.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }

        @Test
        @DisplayName("Should prevent cross-tenant task status update")
        void shouldPreventCrossTenantTaskUpdate() {
            RecruitmentTaskAssignment task = RecruitmentTaskAssignment.builder()
                    .id(5001L)
                    .companyId(10L)
                    .status(TaskAssignmentStatus.PENDING)
                    .build();

            when(taskRepository.findById(5001L)).thenReturn(Optional.of(task));

            assertThatThrownBy(() -> taskService.updateTaskStatus(999L, 5001L, TaskAssignmentStatus.COMPLETED, "note", "recruiter@company.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }
    }
}

