package com.hyrrapp.modules.candidate.planner;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.planner.dto.*;
import com.hyrrapp.modules.candidate.planner.entity.*;
import com.hyrrapp.modules.candidate.planner.repository.CandidateApplicationPriorityRepository;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerReminderRepository;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerTaskRepository;
import com.hyrrapp.modules.candidate.planner.scheduler.CandidatePlannerReminderScheduler;
import com.hyrrapp.modules.candidate.planner.service.impl.CandidatePlannerServiceImpl;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 51: Candidate Application Priority, Follow-Up & Deadline Planner Tests")
class CandidateApplicationPlannerTest {

    @Mock
    private CandidateApplicationPriorityRepository priorityRepository;

    @Mock
    private CandidatePlannerTaskRepository taskRepository;

    @Mock
    private CandidatePlannerReminderRepository reminderRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FeatureEntitlementMatrixService matrixService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CandidatePlannerServiceImpl plannerService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal foreignPrincipal;
    private User candidateUser;
    private JobApplication candidateApp;
    private Interview candidateInterview;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        candidatePrincipal = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        foreignPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("foreign@example.com")
                .role(Role.USER)
                .build();

        candidateApp = JobApplication.builder()
                .id(501L)
                .userId(101L)
                .companyName("Acme Corp")
                .jobTitle("Senior Java Engineer")
                .status(ApplicationStatus.APPLIED)
                .appliedDate(LocalDate.now().minusDays(3))
                .build();

        candidateInterview = Interview.builder()
                .id(701L)
                .application(candidateApp)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .build();
    }

    @Nested
    @DisplayName("1. Application Priority Management Tests")
    class ApplicationPriorityTests {

        @Test
        @DisplayName("Candidate successfully sets personal priority on owned application")
        void testSetApplicationPriority_Success() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(candidateApp));
            when(priorityRepository.findByUserIdAndApplicationId(101L, 501L)).thenReturn(Optional.empty());

            CandidateApplicationPriority saved = CandidateApplicationPriority.builder()
                    .id(1L)
                    .userId(101L)
                    .applicationId(501L)
                    .priority(ApplicationPriorityLevel.HIGH)
                    .notes("Top choice company")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(priorityRepository.save(any(CandidateApplicationPriority.class))).thenReturn(saved);
            when(taskRepository.findByUserIdAndApplicationIdOrderByCreatedAtDesc(101L, 501L))
                    .thenReturn(Collections.emptyList());

            UpdateApplicationPriorityRequest request = UpdateApplicationPriorityRequest.builder()
                    .priority(ApplicationPriorityLevel.HIGH)
                    .notes("Top choice company")
                    .build();

            CandidateApplicationPriorityDto result = plannerService.setApplicationPriority(candidatePrincipal, 501L, request);

            assertThat(result).isNotNull();
            assertThat(result.getPriority()).isEqualTo(ApplicationPriorityLevel.HIGH);
            assertThat(result.getNotes()).isEqualTo("Top choice company");
            assertThat(result.getCompanyName()).isEqualTo("Acme Corp");
        }

        @Test
        @DisplayName("Candidate cannot set priority on an application belonging to another candidate")
        void testSetApplicationPriority_ForeignApplication_Forbidden() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(candidateApp));

            UpdateApplicationPriorityRequest request = UpdateApplicationPriorityRequest.builder()
                    .priority(ApplicationPriorityLevel.URGENT)
                    .notes("Intrusion attempt")
                    .build();

            assertThatThrownBy(() -> plannerService.setApplicationPriority(foreignPrincipal, 501L, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Cannot modify priority on an application belonging to another candidate");

            verify(priorityRepository, never()).save(any());
        }

        @Test
        @DisplayName("Remove priority resets personal priority for application")
        void testRemoveApplicationPriority_Success() {
            plannerService.removeApplicationPriority(candidatePrincipal, 501L);
            verify(priorityRepository).deleteByUserIdAndApplicationId(101L, 501L);
        }
    }

    @Nested
    @DisplayName("2. Follow-Up Task & Deadline Management Tests")
    class TaskManagementTests {

        @Test
        @DisplayName("Candidate creates personal follow-up task with valid due date and reminder")
        void testCreateTask_Success() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(candidateApp));

            LocalDateTime due = LocalDateTime.now().plusDays(3);
            CandidatePlannerTask savedTask = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .applicationId(501L)
                    .title("Send thank you note")
                    .category(PlannerTaskCategory.FOLLOW_UP)
                    .priority(ApplicationPriorityLevel.HIGH)
                    .dueDate(due)
                    .isCompleted(false)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(taskRepository.save(any(CandidatePlannerTask.class))).thenReturn(savedTask);
            when(reminderRepository.save(any(CandidatePlannerReminder.class))).thenAnswer(i -> i.getArgument(0));
            when(reminderRepository.findByTaskIdOrderByRemindAtAsc(201L)).thenReturn(Collections.emptyList());

            CreatePlannerTaskRequest request = CreatePlannerTaskRequest.builder()
                    .title("Send thank you note")
                    .applicationId(501L)
                    .category(PlannerTaskCategory.FOLLOW_UP)
                    .priority(ApplicationPriorityLevel.HIGH)
                    .dueDate(due)
                    .reminderType(ReminderType.ONE_DAY_BEFORE)
                    .build();

            CandidatePlannerTaskDto result = plannerService.createTask(candidatePrincipal, request);

            assertThat(result).isNotNull();
            assertThat(result.getTitle()).isEqualTo("Send thank you note");
            assertThat(result.getCategory()).isEqualTo(PlannerTaskCategory.FOLLOW_UP);
            assertThat(result.isCompleted()).isFalse();

            verify(taskRepository).save(any(CandidatePlannerTask.class));
            verify(reminderRepository).save(argThat(r ->
                    r.getTaskId().equals(201L) &&
                    r.getReminderType() == ReminderType.ONE_DAY_BEFORE &&
                    r.getStatus() == ReminderStatus.PENDING
            ));
        }

        @Test
        @DisplayName("Candidate cannot attach task to another candidate's application")
        void testCreateTask_ForeignApplication_Forbidden() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(candidateApp));

            CreatePlannerTaskRequest request = CreatePlannerTaskRequest.builder()
                    .title("Sneak task")
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> plannerService.createTask(foreignPrincipal, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Cannot attach task to an application that does not belong to you");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Candidate cannot attach task to another candidate's interview")
        void testCreateTask_ForeignInterview_Forbidden() {
            when(interviewRepository.findById(701L)).thenReturn(Optional.of(candidateInterview));

            CreatePlannerTaskRequest request = CreatePlannerTaskRequest.builder()
                    .title("Sneak prep task")
                    .interviewId(701L)
                    .build();

            assertThatThrownBy(() -> plannerService.createTask(foreignPrincipal, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Cannot attach task to an interview that does not belong to you");

            verify(taskRepository, never()).save(any());
        }

        @Test
        @DisplayName("Marking task completed automatically cancels pending reminders")
        void testToggleTaskCompletion_CancelsPendingReminders() {
            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Review offer letter")
                    .isCompleted(false)
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));
            when(taskRepository.save(any(CandidatePlannerTask.class))).thenAnswer(i -> i.getArgument(0));

            CandidatePlannerReminder pendingReminder = CandidatePlannerReminder.builder()
                    .id(301L)
                    .taskId(201L)
                    .userId(101L)
                    .status(ReminderStatus.PENDING)
                    .build();

            when(reminderRepository.findByTaskIdAndStatus(201L, ReminderStatus.PENDING))
                    .thenReturn(List.of(pendingReminder));

            CandidatePlannerTaskDto result = plannerService.toggleTaskCompletion(candidatePrincipal, 201L, true);

            assertThat(result.isCompleted()).isTrue();
            assertThat(result.getCompletedAt()).isNotNull();

            verify(reminderRepository).saveAll(argThat(list -> {
                CandidatePlannerReminder r = ((List<CandidatePlannerReminder>) list).get(0);
                return r.getStatus() == ReminderStatus.CANCELLED;
            }));
        }

        @Test
        @DisplayName("Reopening task clears completion timestamp")
        void testToggleTaskCompletion_ReopeningClearsCompletedAt() {
            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Re-evaluated task")
                    .isCompleted(true)
                    .completedAt(LocalDateTime.now().minusHours(2))
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));
            when(taskRepository.save(any(CandidatePlannerTask.class))).thenAnswer(i -> i.getArgument(0));

            CandidatePlannerTaskDto result = plannerService.toggleTaskCompletion(candidatePrincipal, 201L, false);

            assertThat(result.isCompleted()).isFalse();
            assertThat(result.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("Deleting task deletes associated reminders and the task")
        void testDeleteTask_CascadeReminders() {
            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("To be deleted")
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));

            plannerService.deleteTask(candidatePrincipal, 201L);

            verify(reminderRepository).deleteByTaskId(201L);
            verify(taskRepository).delete(task);
        }
    }

    @Nested
    @DisplayName("3. Subscription Entitlement & Reminder Quota Tests")
    class SubscriptionEntitlementTests {

        @Test
        @DisplayName("Free tier user cannot exceed max active reminders quota")
        void testAddReminder_FreeTierQuotaExceeded() {
            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(matrixService.evaluateAccess(any(), eq("CANDIDATE_PLANNER_ADVANCED"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());

            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Active task")
                    .isCompleted(false)
                    .dueDate(LocalDateTime.now().plusDays(2))
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));
            when(reminderRepository.countByUserIdAndStatus(101L, ReminderStatus.PENDING)).thenReturn(10L);

            CreatePlannerReminderRequest request = CreatePlannerReminderRequest.builder()
                    .reminderType(ReminderType.ONE_HOUR_BEFORE)
                    .build();

            assertThatThrownBy(() -> plannerService.addReminder(candidatePrincipal, 201L, request))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("You have reached the maximum active reminders limit");

            verify(reminderRepository, never()).save(any());
        }

        @Test
        @DisplayName("Custom reminder times require Pro/Premium entitlement")
        void testAddReminder_CustomReminderRequiresPro() {
            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(matrixService.evaluateAccess(any(), eq("CANDIDATE_PLANNER_ADVANCED"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());

            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Active task")
                    .isCompleted(false)
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));
            when(reminderRepository.countByUserIdAndStatus(101L, ReminderStatus.PENDING)).thenReturn(2L);

            CreatePlannerReminderRequest request = CreatePlannerReminderRequest.builder()
                    .reminderType(ReminderType.CUSTOM)
                    .customRemindAt(LocalDateTime.now().plusDays(1))
                    .build();

            assertThatThrownBy(() -> plannerService.addReminder(candidatePrincipal, 201L, request))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Custom reminder times are available exclusively on Pro and Premium plans");
        }

        @Test
        @DisplayName("Pro tier user can schedule custom reminders")
        void testAddReminder_ProTierAllowed() {
            when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
            when(matrixService.evaluateAccess(any(), eq("CANDIDATE_PLANNER_ADVANCED"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Active task")
                    .isCompleted(false)
                    .build();

            when(taskRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(task));
            when(reminderRepository.save(any(CandidatePlannerReminder.class))).thenAnswer(i -> i.getArgument(0));

            LocalDateTime customTime = LocalDateTime.now().plusDays(1);
            CreatePlannerReminderRequest request = CreatePlannerReminderRequest.builder()
                    .reminderType(ReminderType.CUSTOM)
                    .customRemindAt(customTime)
                    .build();

            CandidatePlannerReminderDto result = plannerService.addReminder(candidatePrincipal, 201L, request);

            assertThat(result).isNotNull();
            assertThat(result.getReminderType()).isEqualTo(ReminderType.CUSTOM);
            assertThat(result.getRemindAt()).isEqualTo(customTime);
            verify(reminderRepository).save(any(CandidatePlannerReminder.class));
        }
    }

    @Nested
    @DisplayName("4. Application Lifecycle Resilience Tests")
    class LifecycleResilienceTests {

        @Test
        @DisplayName("Rejected or withdrawn applications retain candidate personal tasks and notes")
        void testApplicationLifecycleResilience_RejectedApplication() {
            JobApplication rejectedApp = JobApplication.builder()
                    .id(502L)
                    .userId(101L)
                    .companyName("Globex Corp")
                    .jobTitle("Backend Architect")
                    .status(ApplicationStatus.REJECTED)
                    .rejectedAt(LocalDateTime.now().minusDays(1))
                    .rejectionReason("Position filled internally")
                    .build();

            when(jobApplicationRepository.findById(502L)).thenReturn(Optional.of(rejectedApp));

            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(202L)
                    .userId(101L)
                    .applicationId(502L)
                    .title("Request constructive feedback from recruiter")
                    .category(PlannerTaskCategory.FOLLOW_UP)
                    .priority(ApplicationPriorityLevel.NORMAL)
                    .isCompleted(false)
                    .build();

            when(taskRepository.findByIdAndUserId(202L, 101L)).thenReturn(Optional.of(task));

            CandidatePlannerTaskDto result = plannerService.getTaskById(candidatePrincipal, 202L);

            assertThat(result).isNotNull();
            assertThat(result.getApplicationStatus()).isEqualTo("REJECTED");
            assertThat(result.getCompanyName()).isEqualTo("Globex Corp");
            assertThat(result.getTitle()).isEqualTo("Request constructive feedback from recruiter");
        }
    }

    @Nested
    @DisplayName("5. Background Reminder Dispatch Scheduler Tests")
    class ReminderSchedulerTests {

        @Test
        @DisplayName("Scheduler dispatches due reminders and prevents duplicates via idempotency key")
        void testScheduler_DispatchesDueReminders() {
            CandidatePlannerReminderScheduler scheduler = new CandidatePlannerReminderScheduler(
                    reminderRepository, taskRepository, notificationService
            );

            CandidatePlannerReminder dueReminder = CandidatePlannerReminder.builder()
                    .id(401L)
                    .taskId(201L)
                    .userId(101L)
                    .remindAt(LocalDateTime.now().minusMinutes(1))
                    .reminderType(ReminderType.ONE_HOUR_BEFORE)
                    .status(ReminderStatus.PENDING)
                    .idempotencyKey("planner-rem-201-sample")
                    .build();

            CandidatePlannerTask task = CandidatePlannerTask.builder()
                    .id(201L)
                    .userId(101L)
                    .title("Review interview system design notes")
                    .dueDate(LocalDateTime.now().plusHours(1))
                    .category(PlannerTaskCategory.PREPARATION)
                    .isCompleted(false)
                    .build();

            when(reminderRepository.findByStatusAndRemindAtBefore(eq(ReminderStatus.PROCESSING), any()))
                    .thenReturn(Collections.emptyList());
            when(reminderRepository.findByStatusAndRemindAtBefore(eq(ReminderStatus.PENDING), any()))
                    .thenReturn(List.of(dueReminder));
            when(taskRepository.findById(201L)).thenReturn(Optional.of(task));

            scheduler.sweepAndDispatchReminders();

            ArgumentCaptor<CreateNotificationCommand> cmdCaptor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
            verify(notificationService).createNotification(cmdCaptor.capture());

            CreateNotificationCommand sentCmd = cmdCaptor.getValue();
            assertThat(sentCmd.getUserId()).isEqualTo(101L);
            assertThat(sentCmd.getTitle()).contains("Review interview system design notes");
            assertThat(sentCmd.getIdempotencyKey()).isEqualTo("planner-rem-201-sample");

            assertThat(dueReminder.getStatus()).isEqualTo(ReminderStatus.SENT);
            assertThat(dueReminder.getSentAt()).isNotNull();
        }

        @Test
        @DisplayName("Scheduler recovers reminders stuck in PROCESSING state for more than 5 minutes")
        void testScheduler_RecoversStaleProcessingReminders() {
            CandidatePlannerReminderScheduler scheduler = new CandidatePlannerReminderScheduler(
                    reminderRepository, taskRepository, notificationService
            );

            CandidatePlannerReminder stuckReminder = CandidatePlannerReminder.builder()
                    .id(402L)
                    .taskId(201L)
                    .userId(101L)
                    .status(ReminderStatus.PROCESSING)
                    .remindAt(LocalDateTime.now().minusMinutes(10))
                    .build();

            when(reminderRepository.findByStatusAndRemindAtBefore(eq(ReminderStatus.PROCESSING), any()))
                    .thenReturn(List.of(stuckReminder));
            when(reminderRepository.findByStatusAndRemindAtBefore(eq(ReminderStatus.PENDING), any()))
                    .thenReturn(Collections.emptyList());

            scheduler.sweepAndDispatchReminders();

            assertThat(stuckReminder.getStatus()).isEqualTo(ReminderStatus.PENDING);
            verify(reminderRepository).saveAll(List.of(stuckReminder));
        }
    }
}

