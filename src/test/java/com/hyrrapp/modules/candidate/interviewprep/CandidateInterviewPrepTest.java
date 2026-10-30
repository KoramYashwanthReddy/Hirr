package com.hyrrapp.modules.candidate.interviewprep;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.candidate.interviewprep.dto.*;
import com.hyrrapp.modules.candidate.interviewprep.entity.*;
import com.hyrrapp.modules.candidate.interviewprep.repository.*;
import com.hyrrapp.modules.candidate.interviewprep.service.impl.CandidateInterviewPrepServiceImpl;
import com.hyrrapp.modules.candidate.planner.entity.ApplicationPriorityLevel;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 52: Candidate Interview Preparation, Resource Library & Practice Tracker Tests")
class CandidateInterviewPrepTest {

    @Mock
    private CandidateInterviewPrepPlanRepository planRepository;

    @Mock
    private CandidateInterviewPrepChecklistItemRepository checklistItemRepository;

    @Mock
    private InterviewPrepResourceRepository resourceRepository;

    @Mock
    private CandidatePrepResourceBookmarkRepository bookmarkRepository;

    @Mock
    private CandidateInterviewPrivateNoteRepository privateNoteRepository;

    @Mock
    private CandidateInterviewPracticeSessionRepository practiceSessionRepository;

    @Mock
    private CandidateInterviewPrepTemplateRepository templateRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private FeatureEntitlementMatrixService entitlementMatrixService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private CandidateInterviewPrepServiceImpl prepService;

    private User candidateUser;
    private User otherCandidateUser;
    private JobApplication candidateApplication;
    private JobApplication otherApplication;
    private Interview candidateInterview;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder().id(101L).email("candidate@example.com").build();
        otherCandidateUser = User.builder().id(999L).email("other@example.com").build();

        candidateApplication = JobApplication.builder()
                .id(201L)
                .user(candidateUser)
                .companyName("Acme Corp")
                .jobTitle("Senior Backend Engineer")
                .build();

        otherApplication = JobApplication.builder()
                .id(202L)
                .user(otherCandidateUser)
                .companyName("Other Corp")
                .jobTitle("Frontend Dev")
                .build();

        candidateInterview = Interview.builder()
                .id(301L)
                .application(candidateApplication)
                .round(InterviewRound.TECHNICAL)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .status(InterviewStatus.SCHEDULED)
                .build();
    }

    @Nested
    @DisplayName("1. Prep Plan Management Tests")
    class PrepPlanManagementTests {

        @Test
        @DisplayName("Should create prep plan successfully with initial checklist items")
        void shouldCreatePrepPlanSuccessfully() {
            when(entitlementMatrixService.evaluateAccess(any(), any(), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
            when(planRepository.countActivePlans(101L)).thenReturn(2L);
            when(jobApplicationRepository.findById(201L)).thenReturn(Optional.of(candidateApplication));
            when(interviewRepository.findById(301L)).thenReturn(Optional.of(candidateInterview));

            CandidateInterviewPrepPlan savedMock = CandidateInterviewPrepPlan.builder()
                    .id(1L)
                    .candidateUser(candidateUser)
                    .jobApplication(candidateApplication)
                    .interview(candidateInterview)
                    .title("Tech Architecture Prep")
                    .priority(ApplicationPriorityLevel.HIGH)
                    .status(PrepPlanStatus.IN_PROGRESS)
                    .build();

            when(planRepository.save(any(CandidateInterviewPrepPlan.class))).thenReturn(savedMock);

            CreatePrepPlanRequest req = CreatePrepPlanRequest.builder()
                    .title("Tech Architecture Prep")
                    .priority(ApplicationPriorityLevel.HIGH)
                    .applicationId(201L)
                    .interviewId(301L)
                    .initialItems(List.of(
                            CreateChecklistItemRequest.builder().title("Review CAP Theorem").category(PrepChecklistCategory.TECHNICAL).build()
                    ))
                    .build();

            PrepPlanDto result = prepService.createPlan(candidateUser, req);

            assertNotNull(result);
            assertEquals("Tech Architecture Prep", result.getTitle());
            assertEquals("Acme Corp", result.getCompanyName());
            assertEquals(1L, result.getId());
            verify(planRepository).save(any(CandidateInterviewPrepPlan.class));
            verify(checklistItemRepository).save(any(CandidateInterviewPrepChecklistItem.class));
        }

        @Test
        @DisplayName("Should reject creating plan for foreign application with AccessDeniedException")
        void shouldRejectCreatingPlanForForeignApplication() {
            when(entitlementMatrixService.evaluateAccess(any(), any(), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
            when(planRepository.countActivePlans(101L)).thenReturn(1L);
            when(jobApplicationRepository.findById(202L)).thenReturn(Optional.of(otherApplication));

            CreatePrepPlanRequest req = CreatePrepPlanRequest.builder()
                    .title("Unauthorized Plan")
                    .applicationId(202L)
                    .build();

            assertThrows(AccessDeniedException.class, () -> prepService.createPlan(candidateUser, req));
        }

        @Test
        @DisplayName("Should duplicate plan with all checklist items")
        void shouldDuplicatePlanWithChecklistItems() {
            CandidateInterviewPrepPlan original = CandidateInterviewPrepPlan.builder()
                    .id(10L)
                    .candidateUser(candidateUser)
                    .title("System Design Plan")
                    .priority(ApplicationPriorityLevel.URGENT)
                    .build();

            CandidateInterviewPrepChecklistItem item1 = CandidateInterviewPrepChecklistItem.builder()
                    .id(101L)
                    .title("Sharding strategies")
                    .category(PrepChecklistCategory.TECHNICAL)
                    .build();

            when(planRepository.findByIdAndCandidateUserId(10L, 101L)).thenReturn(Optional.of(original));
            when(planRepository.save(any(CandidateInterviewPrepPlan.class))).thenAnswer(i -> {
                CandidateInterviewPrepPlan p = i.getArgument(0);
                p.setId(20L);
                return p;
            });
            when(checklistItemRepository.findByPlanIdOrderByDisplayOrderAscIdAsc(10L)).thenReturn(List.of(item1));

            PrepPlanDto dup = prepService.duplicatePlan(candidateUser, 10L);

            assertNotNull(dup);
            assertEquals("Copy of System Design Plan", dup.getTitle());
            verify(planRepository).save(any(CandidateInterviewPrepPlan.class));
            verify(checklistItemRepository).save(any(CandidateInterviewPrepChecklistItem.class));
        }

        @Test
        @DisplayName("Should delete plan cleanly")
        void shouldDeletePlanCleanly() {
            CandidateInterviewPrepPlan plan = CandidateInterviewPrepPlan.builder()
                    .id(5L)
                    .candidateUser(candidateUser)
                    .build();

            when(planRepository.findByIdAndCandidateUserId(5L, 101L)).thenReturn(Optional.of(plan));

            prepService.deletePlan(candidateUser, 5L);

            verify(planRepository).delete(plan);
        }
    }

    @Nested
    @DisplayName("2. Checklist Management Tests")
    class ChecklistManagementTests {

        @Test
        @DisplayName("Should add checklist item and return DTO")
        void shouldAddChecklistItem() {
            CandidateInterviewPrepPlan plan = CandidateInterviewPrepPlan.builder()
                    .id(1L)
                    .candidateUser(candidateUser)
                    .build();

            when(planRepository.findByIdAndCandidateUserId(1L, 101L)).thenReturn(Optional.of(plan));
            when(checklistItemRepository.save(any(CandidateInterviewPrepChecklistItem.class))).thenAnswer(i -> {
                CandidateInterviewPrepChecklistItem item = i.getArgument(0);
                item.setId(50L);
                return item;
            });

            CreateChecklistItemRequest req = CreateChecklistItemRequest.builder()
                    .title("Prepare questions for Director")
                    .category(PrepChecklistCategory.QUESTIONS_FOR_INTERVIEWER)
                    .build();

            PrepChecklistItemDto item = prepService.addChecklistItem(candidateUser, 1L, req);

            assertNotNull(item);
            assertEquals("Prepare questions for Director", item.getTitle());
            assertEquals(50L, item.getId());
            assertFalse(item.isCompleted());
        }

        @Test
        @DisplayName("Should toggle checklist item completion and set timestamp")
        void shouldToggleChecklistItemCompletion() {
            CandidateInterviewPrepChecklistItem item = CandidateInterviewPrepChecklistItem.builder()
                    .id(77L)
                    .plan(CandidateInterviewPrepPlan.builder().id(1L).build())
                    .candidateUser(candidateUser)
                    .title("Review Docker / K8s notes")
                    .completed(false)
                    .build();

            when(checklistItemRepository.findByIdAndCandidateUserId(77L, 101L)).thenReturn(Optional.of(item));
            when(checklistItemRepository.save(any(CandidateInterviewPrepChecklistItem.class))).thenAnswer(i -> i.getArgument(0));

            PrepChecklistItemDto updated = prepService.updateChecklistItem(
                    candidateUser, 77L, UpdateChecklistItemRequest.builder().completed(true).build()
            );

            assertTrue(updated.isCompleted());
            assertNotNull(updated.getCompletedAt());
        }

        @Test
        @DisplayName("Should reject updating checklist item owned by another candidate")
        void shouldRejectUpdatingForeignChecklistItem() {
            when(checklistItemRepository.findByIdAndCandidateUserId(99L, 101L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    prepService.updateChecklistItem(candidateUser, 99L, UpdateChecklistItemRequest.builder().completed(true).build())
            );
        }
    }

    @Nested
    @DisplayName("3. Practice Tracker Tests")
    class PracticeTrackerTests {

        @Test
        @DisplayName("Should log practice session and aggregate summary accurately")
        void shouldLogPracticeSessionAndAggregateSummary() {
            when(practiceSessionRepository.save(any(CandidateInterviewPracticeSession.class))).thenAnswer(i -> {
                CandidateInterviewPracticeSession s = i.getArgument(0);
                s.setId(10L);
                return s;
            });

            LogPracticeSessionRequest req = LogPracticeSessionRequest.builder()
                    .title("Tree Traversals Mock Drill")
                    .practiceCategory(PracticeCategory.CODING_PRACTICE)
                    .durationMinutes(45)
                    .topicsPracticed("Binary search tree, LCA, Morris traversal")
                    .personalReflection("Clean code, need to improve speed")
                    .selfReportedConfidence("HIGH")
                    .build();

            PracticeSessionDto session = prepService.logPracticeSession(candidateUser, req);

            assertNotNull(session);
            assertEquals("Tree Traversals Mock Drill", session.getTitle());
            assertEquals(45, session.getDurationMinutes());
            assertEquals(PracticeCategory.CODING_PRACTICE, session.getPracticeCategory());

            // Summary verification
            when(practiceSessionRepository.countSessionsByCandidate(101L)).thenReturn(1L);
            when(practiceSessionRepository.sumPracticeDurationMinutesByCandidate(101L)).thenReturn(45L);
            List<Object[]> aggList = Collections.singletonList(new Object[]{PracticeCategory.CODING_PRACTICE, 1L, 45L});
            when(practiceSessionRepository.aggregateSessionsByCategory(101L)).thenReturn(aggList);

            PracticeHistorySummaryDto summary = prepService.getPracticeHistorySummary(candidateUser);
            assertEquals(1L, summary.getTotalSessions());
            assertEquals(45L, summary.getTotalMinutes());
            assertEquals(0.8, summary.getTotalHours());
            assertEquals(1L, summary.getCategoryCountMap().get("CODING_PRACTICE"));
        }
    }

    @Nested
    @DisplayName("4. Confidential Notes Tests")
    class ConfidentialNotesTests {

        @Test
        @DisplayName("Should create and retrieve private note strictly scoped to candidate")
        void shouldCreateAndRetrievePrivateNote() {
            when(privateNoteRepository.save(any(CandidateInterviewPrivateNote.class))).thenAnswer(i -> {
                CandidateInterviewPrivateNote n = i.getArgument(0);
                n.setId(5L);
                return n;
            });

            CreatePrivateNoteRequest req = CreatePrivateNoteRequest.builder()
                    .title("Salary Expectations & Comp Notes")
                    .content("Target range $180k-$200k base. Mention equity expectations during offer discussion.")
                    .build();

            PrivateNoteDto note = prepService.createNote(candidateUser, req);

            assertNotNull(note);
            assertEquals("Salary Expectations & Comp Notes", note.getTitle());
            assertEquals(5L, note.getId());

            // Retrieval scoping
            when(privateNoteRepository.findByCandidateUserIdOrderByUpdatedAtDesc(101L)).thenReturn(List.of(
                    CandidateInterviewPrivateNote.builder().id(5L).title(note.getTitle()).content(note.getContent()).build()
            ));

            List<PrivateNoteDto> notes = prepService.listNotes(candidateUser, null, null, null);
            assertEquals(1, notes.size());
            assertEquals("Salary Expectations & Comp Notes", notes.get(0).getTitle());
        }

        @Test
        @DisplayName("Should reject modifying or deleting note of another candidate")
        void shouldRejectModifyingForeignNote() {
            when(privateNoteRepository.findByIdAndCandidateUserId(99L, 101L)).thenReturn(Optional.empty());

            assertThrows(ResourceNotFoundException.class, () ->
                    prepService.deleteNote(candidateUser, 99L)
            );
        }
    }

    @Nested
    @DisplayName("5. Templates and Entitlements Tests")
    class TemplatesAndEntitlementsTests {

        @Test
        @DisplayName("Should apply template and instantiate prep plan with all JSON items")
        void shouldApplyTemplateToCreateNewPlan() {
            when(entitlementMatrixService.evaluateAccess(any(), any(), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
            when(planRepository.countActivePlans(101L)).thenReturn(1L);

            String templateJson = "[{\"title\":\"Review System Design Blueprint\",\"category\":\"TECHNICAL\",\"description\":\"4-step framework\"}," +
                    "{\"title\":\"Test Webcam and Audio\",\"category\":\"LOGISTICS_EQUIPMENT\",\"description\":\"Zoom test\"}]";

            CandidateInterviewPrepTemplate template = CandidateInterviewPrepTemplate.builder()
                    .id(1L)
                    .title("Master System Design")
                    .description("Distributed systems architecture blueprint")
                    .templateItemsJson(templateJson)
                    .build();

            when(templateRepository.findById(1L)).thenReturn(Optional.of(template));
            when(planRepository.save(any(CandidateInterviewPrepPlan.class))).thenAnswer(i -> {
                CandidateInterviewPrepPlan p = i.getArgument(0);
                p.setId(88L);
                return p;
            });

            ApplyTemplateRequest req = ApplyTemplateRequest.builder()
                    .templateId(1L)
                    .customTitle("My System Design Plan")
                    .build();

            PrepPlanDto plan = prepService.applyTemplate(candidateUser, req);

            assertNotNull(plan);
            assertEquals("My System Design Plan", plan.getTitle());
            assertEquals(88L, plan.getId());
            verify(checklistItemRepository, times(2)).save(any(CandidateInterviewPrepChecklistItem.class));
        }

        @Test
        @DisplayName("Should enforce Free tier plan quota limit of 10 active plans")
        void shouldEnforceFreeTierMaxPlanLimit() {
            when(entitlementMatrixService.evaluateAccess(any(), eq("CANDIDATE_INTERVIEW_PREP_ADVANCED"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());
            when(entitlementMatrixService.evaluateAccess(any(), eq("CANDIDATE_INTERVIEW_PREP"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
            when(planRepository.countActivePlans(101L)).thenReturn(10L);

            CreatePrepPlanRequest req = CreatePrepPlanRequest.builder().title("Plan 11").build();

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    prepService.createPlan(candidateUser, req)
            );
            assertTrue(ex.getMessage().contains("maximum of 10 active preparation plans"));
        }

        @Test
        @DisplayName("Should reject resource bookmarking on Free subscription tier")
        void shouldRejectBookmarkingOnFreeTier() {
            when(entitlementMatrixService.evaluateAccess(any(), eq("CANDIDATE_INTERVIEW_PREP_ADVANCED"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(false).build());
            when(entitlementMatrixService.evaluateAccess(any(), eq("CANDIDATE_INTERVIEW_PREP"), any(), any(), any()))
                    .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());

            BadRequestException ex = assertThrows(BadRequestException.class, () ->
                    prepService.bookmarkResource(candidateUser, 1L, true)
            );
            assertTrue(ex.getMessage().contains("Pro and Premium"));
        }
    }
}
