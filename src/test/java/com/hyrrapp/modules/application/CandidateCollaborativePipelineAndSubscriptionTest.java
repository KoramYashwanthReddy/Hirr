package com.hyrrapp.modules.application;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.entity.ApplicationCollaborationComment;
import com.hyrrapp.modules.application.entity.ApplicationFollowupTask;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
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
import com.hyrrapp.modules.application.service.impl.CandidateCollaborationServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 62 — Collaborative Hiring Pipeline & Subscription Entitlements Test Suite")
public class CandidateCollaborativePipelineAndSubscriptionTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationCollaborationCommentRepository commentRepository;

    @Mock
    private ApplicationFollowupTaskRepository followupTaskRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Mock
    private BillingAccountRepository billingAccountRepository;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @InjectMocks
    private CandidateCollaborationServiceImpl collaborationService;

    private User recruiterUser;
    private User hiringManagerUser;
    private User otherCompanyUser;
    private JobApplication sampleApplication;
    private BillingAccountEntity companyBillingAccount;

    private static final Long COMPANY_ID = 100L;
    private static final Long BILLING_ACCOUNT_ID = 200L;
    private static final Long APP_ID = 500L;
    private static final String RECRUITER_EMAIL = "recruiter@acme.com";

    @BeforeEach
    void setUp() {
        recruiterUser = User.builder()
                .id(10L)
                .email(RECRUITER_EMAIL)
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .build();

        hiringManagerUser = User.builder()
                .id(20L)
                .email("hm@acme.com")
                .name("Bob HiringManager")
                .role(Role.HIRING_MANAGER)
                .build();

        otherCompanyUser = User.builder()
                .id(99L)
                .email("outsider@other.com")
                .name("Outsider")
                .role(Role.USER)
                .build();

        sampleApplication = JobApplication.builder()
                .id(APP_ID)
                .companyId(COMPANY_ID)
                .jobId(1001L)
                .jobTitle("Principal Backend Engineer")
                .status(ApplicationStatus.APPLIED)
                .candidateNameSnapshot("John Doe")
                .candidateEmailSnapshot("john.doe@example.com")
                .version(1L)
                .build();

        companyBillingAccount = BillingAccountEntity.builder()
                .id(BILLING_ACCOUNT_ID)
                .companyId(COMPANY_ID)
                .build();

        when(userRepository.findByEmail(RECRUITER_EMAIL)).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(10L)).thenReturn(Optional.of(recruiterUser));
        when(userRepository.findById(20L)).thenReturn(Optional.of(hiringManagerUser));
        when(userRepository.findById(99L)).thenReturn(Optional.of(otherCompanyUser));

        when(billingAccountRepository.findByCompanyId(COMPANY_ID)).thenReturn(Optional.of(companyBillingAccount));
        when(jobApplicationRepository.findById(APP_ID)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        // Default Company Member relationships
        when(companyMemberRepository.existsByCompanyIdAndUserId(COMPANY_ID, 10L)).thenReturn(true);
        when(companyMemberRepository.existsByCompanyIdAndUserId(COMPANY_ID, 20L)).thenReturn(true);
        when(companyMemberRepository.existsByCompanyIdAndUserId(COMPANY_ID, 99L)).thenReturn(false);

        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_ID, 10L))
                .thenReturn(Optional.of(CompanyMember.builder().companyId(COMPANY_ID).userId(10L).role(CompanyRole.RECRUITER).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(COMPANY_ID, 20L))
                .thenReturn(Optional.of(CompanyMember.builder().companyId(COMPANY_ID).userId(20L).role(CompanyRole.HIRING_MANAGER).build()));

        // Default all feature entitlements to true unless overridden
        when(entitlementEvaluationService.hasCapability(anyLong(), anyString())).thenReturn(true);
        when(entitlementEvaluationService.getNumericLimit(anyLong(), eq("recruiter.pipeline.bulk_batch_limit"))).thenReturn(50L);
    }

    // --- 1. Hiring Manager Assignment Tests ---

    @Test
    @DisplayName("Assign Hiring Manager — Success")
    void testAssignHiringManager_Success() {
        HiringManagerAssignmentRequest request = HiringManagerAssignmentRequest.builder()
                .hiringManagerUserId(20L)
                .notes("Assigned for initial screening review")
                .build();

        JobApplicationResponse response = collaborationService.assignHiringManager(APP_ID, request, RECRUITER_EMAIL);

        assertThat(response).isNotNull();
        assertThat(response.getAssignedHiringManagerId()).isEqualTo(20L);
        assertThat(sampleApplication.getAssignedHiringManagerId()).isEqualTo(20L);
        assertThat(sampleApplication.getHiringManagerAssignedById()).isEqualTo(10L);
        assertThat(sampleApplication.getHiringManagerAssignedAt()).isNotNull();
    }

    @Test
    @DisplayName("Assign Hiring Manager — Unauthorized User Role Throws Exception")
    void testAssignHiringManager_UnauthorizedRole_ThrowsBadRequest() {
        HiringManagerAssignmentRequest request = HiringManagerAssignmentRequest.builder()
                .hiringManagerUserId(99L)
                .build();

        assertThatThrownBy(() -> collaborationService.assignHiringManager(APP_ID, request, RECRUITER_EMAIL))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not an active member of company");
    }

    @Test
    @DisplayName("Unassign Hiring Manager — Success")
    void testUnassignHiringManager_Success() {
        sampleApplication.setAssignedHiringManagerId(20L);
        sampleApplication.setHiringManagerAssignedAt(LocalDateTime.now());

        JobApplicationResponse response = collaborationService.unassignHiringManager(APP_ID, "Reassigning team", RECRUITER_EMAIL);

        assertThat(response).isNotNull();
        assertThat(sampleApplication.getAssignedHiringManagerId()).isNull();
        assertThat(sampleApplication.getHiringManagerAssignedAt()).isNull();
    }

    // --- 2. Internal Collaboration Comments Tests ---

    @Test
    @DisplayName("Add Comment — Entitled — Success")
    void testAddInternalComment_Entitled_Success() {
        CreateApplicationCommentRequest request = CreateApplicationCommentRequest.builder()
                .commentText("Strong system design portfolio, recommended for immediate technical round")
                .visibility(CommentVisibility.TEAM)
                .build();

        when(commentRepository.save(any(ApplicationCollaborationComment.class))).thenAnswer(inv -> {
            ApplicationCollaborationComment c = inv.getArgument(0);
            c.setId(1001L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });

        ApplicationCommentDto result = collaborationService.addComment(APP_ID, request, RECRUITER_EMAIL);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1001L);
        assertThat(result.getCommentText()).contains("Strong system design portfolio");
        assertThat(result.getAuthorName()).isEqualTo("Alice Recruiter");
        assertThat(result.getAuthorRole()).isEqualTo("RECRUITER");
    }

    @Test
    @DisplayName("Add Comment — Subscription Disabled — Throws FeatureNotEntitledException")
    void testAddInternalComment_Disabled_ThrowsFeatureNotEntitledException() {
        when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "recruiter.pipeline.internal_comments"))
                .thenReturn(false);

        CreateApplicationCommentRequest request = CreateApplicationCommentRequest.builder()
                .commentText("Confidential note")
                .build();

        assertThatThrownBy(() -> collaborationService.addComment(APP_ID, request, RECRUITER_EMAIL))
                .isInstanceOf(FeatureNotEntitledException.class)
                .hasMessageContaining("recruiter.pipeline.internal_comments");
    }

    @Test
    @DisplayName("Get Comments — Returns Chronological List")
    void testGetComments_ReturnsChronologicalList() {
        ApplicationCollaborationComment c1 = ApplicationCollaborationComment.builder()
                .id(1L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .commentText("Note 1")
                .authorName("Alice")
                .createdAt(LocalDateTime.now().minusHours(2))
                .build();

        ApplicationCollaborationComment c2 = ApplicationCollaborationComment.builder()
                .id(2L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .commentText("Note 2")
                .authorName("Bob")
                .createdAt(LocalDateTime.now().minusHours(1))
                .build();

        when(commentRepository.findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(COMPANY_ID, APP_ID))
                .thenReturn(List.of(c2, c1));

        List<ApplicationCommentDto> comments = collaborationService.getComments(APP_ID, RECRUITER_EMAIL);

        assertThat(comments).hasSize(2);
        assertThat(comments.get(0).getCommentText()).isEqualTo("Note 2");
        assertThat(comments.get(1).getCommentText()).isEqualTo("Note 1");
    }

    @Test
    @DisplayName("Delete Comment — Author Can Delete")
    void testDeleteComment_AuthorCanDelete() {
        ApplicationCollaborationComment comment = ApplicationCollaborationComment.builder()
                .id(999L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .authorUserId(10L) // Alice Recruiter
                .build();

        when(commentRepository.findById(999L)).thenReturn(Optional.of(comment));

        collaborationService.deleteComment(APP_ID, 999L, RECRUITER_EMAIL);
        verify(commentRepository, times(1)).delete(comment);
    }

    @Test
    @DisplayName("Delete Comment — Non-Author Non-Admin Throws AccessDeniedException")
    void testDeleteComment_NonAuthorNonAdmin_ThrowsAccessDenied() {
        ApplicationCollaborationComment comment = ApplicationCollaborationComment.builder()
                .id(999L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .authorUserId(55L) // Someone else
                .build();

        when(commentRepository.findById(999L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> collaborationService.deleteComment(APP_ID, 999L, RECRUITER_EMAIL))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only the comment author or company administrators");
    }

    // --- 3. Follow-up Tasks & Deadlines Tests ---

    @Test
    @DisplayName("Create Follow-up Task — Entitled — Success")
    void testCreateTask_Entitled_Success() {
        CreateFollowupTaskRequest request = CreateFollowupTaskRequest.builder()
                .title("Verify Educational Credentials")
                .description("Verify degree verification documents on file")
                .assignedUserId(20L) // Bob HM
                .priority(TaskPriority.HIGH)
                .dueAt(LocalDateTime.now().plusDays(3))
                .build();

        when(followupTaskRepository.save(any(ApplicationFollowupTask.class))).thenAnswer(inv -> {
            ApplicationFollowupTask t = inv.getArgument(0);
            t.setId(301L);
            t.setCreatedAt(LocalDateTime.now());
            return t;
        });

        ApplicationFollowupTaskDto taskDto = collaborationService.createTask(APP_ID, request, RECRUITER_EMAIL);

        assertThat(taskDto).isNotNull();
        assertThat(taskDto.getId()).isEqualTo(301L);
        assertThat(taskDto.getTitle()).isEqualTo("Verify Educational Credentials");
        assertThat(taskDto.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(taskDto.getStatus()).isEqualTo(FollowupTaskStatus.PENDING);
        assertThat(taskDto.getAssignedUserName()).isEqualTo("Bob HiringManager");
    }

    @Test
    @DisplayName("Create Follow-up Task — Disabled — Throws FeatureNotEntitledException")
    void testCreateTask_Disabled_ThrowsFeatureNotEntitledException() {
        when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "recruiter.pipeline.followup_tasks"))
                .thenReturn(false);

        CreateFollowupTaskRequest request = CreateFollowupTaskRequest.builder()
                .title("Follow up")
                .assignedUserId(20L)
                .build();

        assertThatThrownBy(() -> collaborationService.createTask(APP_ID, request, RECRUITER_EMAIL))
                .isInstanceOf(FeatureNotEntitledException.class)
                .hasMessageContaining("recruiter.pipeline.followup_tasks");
    }

    @Test
    @DisplayName("Complete Follow-up Task — Sets Status Completed and Timestamp")
    void testCompleteTask_SetsStatusCompletedAndTimestamp() {
        ApplicationFollowupTask task = ApplicationFollowupTask.builder()
                .id(401L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .title("Conduct Reference Check")
                .status(FollowupTaskStatus.PENDING)
                .assignedUserId(10L)
                .build();

        when(followupTaskRepository.findById(401L)).thenReturn(Optional.of(task));
        when(followupTaskRepository.save(any(ApplicationFollowupTask.class))).thenAnswer(inv -> inv.getArgument(0));

        ApplicationFollowupTaskDto completed = collaborationService.completeTask(APP_ID, 401L, RECRUITER_EMAIL);

        assertThat(completed.getStatus()).isEqualTo(FollowupTaskStatus.COMPLETED);
        assertThat(task.getCompletedAt()).isNotNull();
        assertThat(task.getCompletedByUserId()).isEqualTo(10L);
    }

    // --- 4. Tags & Next Action Tests ---

    @Test
    @DisplayName("Update Tags and Next Action — Success")
    void testUpdateTagsAndNextAction_Success() {
        CandidateTagsUpdateRequest tagReq = CandidateTagsUpdateRequest.builder()
                .tags(List.of("Senior", "FullStack", "ImmediateJoiner"))
                .build();

        JobApplicationResponse tagResp = collaborationService.updateTags(APP_ID, tagReq, RECRUITER_EMAIL);
        assertThat(tagResp.getCandidateTags()).isEqualTo("Senior,FullStack,ImmediateJoiner");

        LocalDateTime deadline = LocalDateTime.now().plusDays(2);
        NextActionUpdateRequest naReq = NextActionUpdateRequest.builder()
                .nextAction("Schedule Executive Review")
                .dueAt(deadline)
                .build();

        JobApplicationResponse naResp = collaborationService.updateNextAction(APP_ID, naReq, RECRUITER_EMAIL);
        assertThat(naResp.getNextAction()).isEqualTo("Schedule Executive Review");
        assertThat(naResp.getNextActionDueAt()).isEqualTo(deadline);
    }

    // --- 5. Activity Timeline Tests ---

    @Test
    @DisplayName("Get Timeline — Aggregates All Events In Chronological Order")
    void testGetTimeline_AggregatesAllEventsInChronologicalOrder() {
        sampleApplication.setCreatedAt(LocalDateTime.now().minusDays(5));
        sampleApplication.setAssignedRecruiterId(10L);
        sampleApplication.setAssignedAt(LocalDateTime.now().minusDays(4));
        sampleApplication.setAssignedHiringManagerId(20L);
        sampleApplication.setHiringManagerAssignedAt(LocalDateTime.now().minusDays(3));

        ApplicationStatusHistory hist = ApplicationStatusHistory.builder()
                .id(1L)
                .application(sampleApplication)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedAt(LocalDateTime.now().minusDays(2))
                .changedBy(recruiterUser)
                .reason("Passed resume screen")
                .actorRole("RECRUITER")
                .build();
        when(statusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(APP_ID)).thenReturn(List.of(hist));

        ApplicationCollaborationComment comment = ApplicationCollaborationComment.builder()
                .id(10L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .authorName("Alice Recruiter")
                .authorRole("RECRUITER")
                .commentText("Strong technical feedback")
                .visibility(CommentVisibility.TEAM)
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();
        when(commentRepository.findByCompanyIdAndApplicationIdOrderByCreatedAtDesc(COMPANY_ID, APP_ID)).thenReturn(List.of(comment));

        ApplicationFollowupTask task = ApplicationFollowupTask.builder()
                .id(20L)
                .applicationId(APP_ID)
                .companyId(COMPANY_ID)
                .title("Background Check")
                .status(FollowupTaskStatus.PENDING)
                .priority(TaskPriority.MEDIUM)
                .assignedUserName("Bob HM")
                .assignedUserRole("HIRING_MANAGER")
                .createdAt(LocalDateTime.now().minusHours(12))
                .build();
        when(followupTaskRepository.findByCompanyIdAndApplicationIdOrderByDueAtAsc(COMPANY_ID, APP_ID)).thenReturn(List.of(task));

        Interview interview = Interview.builder()
                .id(30L)
                .application(sampleApplication)
                .companyId(COMPANY_ID)
                .round(InterviewRound.TECHNICAL)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .interviewer(recruiterUser)
                .build();
        when(interviewRepository.findByApplicationIdOrderByScheduledAtAsc(APP_ID)).thenReturn(List.of(interview));

        List<ApplicationTimelineEventDto> timeline = collaborationService.getTimeline(APP_ID, RECRUITER_EMAIL);

        assertThat(timeline).isNotEmpty();
        // Event types must include SUBMISSION, STAGE_TRANSITION, RECRUITER_ASSIGNMENT, HIRING_MANAGER_ASSIGNMENT, COMMENT, TASK, INTERVIEW
        Set<String> types = new HashSet<>();
        timeline.forEach(e -> types.add(e.getEventType()));

        assertThat(types).contains("SUBMISSION", "STAGE_TRANSITION", "RECRUITER_ASSIGNMENT", "HIRING_MANAGER_ASSIGNMENT", "COMMENT", "TASK", "INTERVIEW");
    }

    // --- 6. Bulk Operations & Quota Enforcement Tests ---

    @Test
    @DisplayName("Bulk Assignment — Success")
    void testBulkAssignment_Success() {
        JobApplication app2 = JobApplication.builder()
                .id(501L)
                .companyId(COMPANY_ID)
                .jobId(1001L)
                .status(ApplicationStatus.APPLIED)
                .build();
        when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(app2));

        CollaborativeBulkAssignmentRequest request = CollaborativeBulkAssignmentRequest.builder()
                .applicationIds(List.of(APP_ID, 501L))
                .assigneeUserId(20L)
                .assigneeRole("HIRING_MANAGER")
                .build();

        AtsBulkOperationResponse response = collaborationService.executeBulkAssignment(request, RECRUITER_EMAIL);

        assertThat(response).isNotNull();
        assertThat(response.getSuccessCount()).isEqualTo(2);
        assertThat(response.getFailureCount()).isEqualTo(0);
        assertThat(sampleApplication.getAssignedHiringManagerId()).isEqualTo(20L);
        assertThat(app2.getAssignedHiringManagerId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("Bulk Assignment — Exceeds Subscription Batch Limit — Throws QuotaExceededException")
    void testBulkAssignment_ExceedsBatchLimit_ThrowsQuotaExceededException() {
        when(entitlementEvaluationService.getNumericLimit(BILLING_ACCOUNT_ID, "recruiter.pipeline.bulk_batch_limit"))
                .thenReturn(2L); // Limit is 2

        CollaborativeBulkAssignmentRequest request = CollaborativeBulkAssignmentRequest.builder()
                .applicationIds(List.of(1L, 2L, 3L)) // 3 requested
                .assigneeUserId(10L)
                .assigneeRole("RECRUITER")
                .build();

        JobApplication dummy = JobApplication.builder().id(1L).companyId(COMPANY_ID).build();
        when(jobApplicationRepository.findById(1L)).thenReturn(Optional.of(dummy));

        assertThatThrownBy(() -> collaborationService.executeBulkAssignment(request, RECRUITER_EMAIL))
                .isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("Quota exceeded for metric 'company.pipeline.bulk_operations_executed'");
    }

    @Test
    @DisplayName("Bulk Tags — Add, Set, Remove Actions")
    void testBulkTags_AddSetRemove_Success() {
        sampleApplication.setCandidateTags("Java");

        // Action ADD
        CollaborativeBulkTagsRequest addReq = CollaborativeBulkTagsRequest.builder()
                .applicationIds(List.of(APP_ID))
                .tags(List.of("Spring", "Docker"))
                .action("ADD")
                .build();

        AtsBulkOperationResponse addResp = collaborationService.executeBulkTags(addReq, RECRUITER_EMAIL);
        assertThat(addResp.getSuccessCount()).isEqualTo(1);
        assertThat(sampleApplication.getCandidateTags()).contains("Java", "Spring", "Docker");

        // Action REMOVE
        CollaborativeBulkTagsRequest rmReq = CollaborativeBulkTagsRequest.builder()
                .applicationIds(List.of(APP_ID))
                .tags(List.of("Java"))
                .action("REMOVE")
                .build();

        collaborationService.executeBulkTags(rmReq, RECRUITER_EMAIL);
        assertThat(sampleApplication.getCandidateTags()).doesNotContain("Java");
        assertThat(sampleApplication.getCandidateTags()).contains("Spring", "Docker");
    }

    @Test
    @DisplayName("Bulk Operations — Tenant Mismatch Records Failure")
    void testBulkOperations_TenantMismatch_RecordsFailure() {
        JobApplication foreignApp = JobApplication.builder()
                .id(999L)
                .companyId(9999L) // Different company
                .build();
        when(jobApplicationRepository.findById(999L)).thenReturn(Optional.of(foreignApp));

        CollaborativeBulkAssignmentRequest request = CollaborativeBulkAssignmentRequest.builder()
                .applicationIds(List.of(APP_ID, 999L))
                .assigneeUserId(10L)
                .assigneeRole("RECRUITER")
                .build();

        AtsBulkOperationResponse response = collaborationService.executeBulkAssignment(request, RECRUITER_EMAIL);

        assertThat(response.getSuccessCount()).isEqualTo(1);
        assertThat(response.getFailureCount()).isEqualTo(1);
        assertThat(response.getResults().get(1).getErrorMessage()).contains("Application belongs to different company");
    }
}
