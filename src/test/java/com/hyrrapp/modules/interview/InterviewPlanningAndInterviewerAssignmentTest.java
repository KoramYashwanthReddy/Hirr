package com.hyrrapp.modules.interview;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.enums.*;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewPlanRepository;
import com.hyrrapp.modules.interview.repository.InterviewPlanRoundRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.service.impl.InterviewPlanServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 20 — Interview Planning, Interview Rounds & Interviewer Assignment Tests")
class InterviewPlanningAndInterviewerAssignmentTest {

    @Mock
    private InterviewPlanRepository interviewPlanRepository;
    @Mock
    private InterviewPlanRoundRepository interviewPlanRoundRepository;
    @Mock
    private InterviewAssignmentRepository interviewAssignmentRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    private InterviewPlanServiceImpl service;

    private final Long COMPANY_ID = 100L;
    private final Long OTHER_COMPANY_ID = 200L;
    private final Long USER_ID = 50L;
    private final Long JOB_ID = 10L;

    @BeforeEach
    void setUp() {
        service = new InterviewPlanServiceImpl(
                interviewPlanRepository,
                interviewPlanRoundRepository,
                interviewAssignmentRepository,
                interviewRepository,
                jobApplicationRepository,
                jobPostingRepository,
                userRepository,
                companyMemberRepository,
                applicationLifecycleEngine
        );
    }

    @Nested
    @DisplayName("1. Interview Plan Creation & Lifecycle Tests")
    class PlanLifecycleTests {

        @Test
        @DisplayName("createPlan: successfully creates draft plan without job binding")
        void createPlan_Success_CompanyTemplate() {
            CreateInterviewPlanRequest req = CreateInterviewPlanRequest.builder()
                    .name("Engineering Standard Plan")
                    .description("Standard 3-round engineering hiring loop")
                    .build();

            when(interviewPlanRepository.save(any(InterviewPlan.class))).thenAnswer(inv -> {
                InterviewPlan p = inv.getArgument(0);
                p.setId(1L);
                p.setCreatedAt(LocalDateTime.now());
                p.setUpdatedAt(LocalDateTime.now());
                return p;
            });

            InterviewPlanDto result = service.createPlan(COMPANY_ID, req, USER_ID);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(1L);
            assertThat(result.getName()).isEqualTo("Engineering Standard Plan");
            assertThat(result.getStatus()).isEqualTo(InterviewPlanStatus.DRAFT);
            assertThat(result.getCompanyId()).isEqualTo(COMPANY_ID);
        }

        @Test
        @DisplayName("createPlan: fails if job does not belong to company")
        void createPlan_Fails_CrossCompanyJob() {
            CreateInterviewPlanRequest req = CreateInterviewPlanRequest.builder()
                    .jobId(999L)
                    .name("Job Specific Plan")
                    .build();

            when(jobPostingRepository.findByIdAndCompanyId(999L, COMPANY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.createPlan(COMPANY_ID, req, USER_ID))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job posting not found");
        }

        @Test
        @DisplayName("activatePlan: fails if plan has 0 rounds")
        void activatePlan_Fails_ZeroRounds() {
            InterviewPlan plan = InterviewPlan.builder()
                    .id(1L)
                    .companyId(COMPANY_ID)
                    .name("Empty Plan")
                    .status(InterviewPlanStatus.DRAFT)
                    .rounds(new ArrayList<>())
                    .build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));

            assertThatThrownBy(() -> service.activatePlan(COMPANY_ID, 1L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot activate interview plan with zero rounds");
        }

        @Test
        @DisplayName("activatePlan: succeeds when plan has rounds")
        void activatePlan_Success() {
            InterviewPlan plan = InterviewPlan.builder()
                    .id(1L)
                    .companyId(COMPANY_ID)
                    .name("Valid Plan")
                    .status(InterviewPlanStatus.DRAFT)
                    .rounds(new ArrayList<>(List.of(
                            InterviewPlanRound.builder().id(10L).roundName("Screen").roundType(InterviewRoundType.RECRUITER_SCREEN).build()
                    )))
                    .build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));
            when(interviewPlanRepository.save(any(InterviewPlan.class))).thenAnswer(inv -> inv.getArgument(0));

            InterviewPlanDto result = service.activatePlan(COMPANY_ID, 1L);

            assertThat(result.getStatus()).isEqualTo(InterviewPlanStatus.ACTIVE);
        }

        @Test
        @DisplayName("archivePlan: succeeds")
        void archivePlan_Success() {
            InterviewPlan plan = InterviewPlan.builder()
                    .id(1L)
                    .companyId(COMPANY_ID)
                    .status(InterviewPlanStatus.ACTIVE)
                    .build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));
            when(interviewPlanRepository.save(any(InterviewPlan.class))).thenAnswer(inv -> inv.getArgument(0));

            InterviewPlanDto result = service.archivePlan(COMPANY_ID, 1L);

            assertThat(result.getStatus()).isEqualTo(InterviewPlanStatus.ARCHIVED);
        }
    }

    @Nested
    @DisplayName("2. Interview Plan Rounds & Reordering Tests")
    class RoundManagementTests {

        @Test
        @DisplayName("addRound: adds round with proper sequencing")
        void addRound_Success() {
            InterviewPlan plan = InterviewPlan.builder()
                    .id(1L)
                    .companyId(COMPANY_ID)
                    .status(InterviewPlanStatus.DRAFT)
                    .rounds(new ArrayList<>())
                    .build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));
            when(interviewPlanRoundRepository.save(any(InterviewPlanRound.class))).thenAnswer(inv -> {
                InterviewPlanRound r = inv.getArgument(0);
                r.setId(101L);
                return r;
            });

            CreateRoundRequest req = CreateRoundRequest.builder()
                    .roundName("System Design")
                    .roundType(InterviewRoundType.SYSTEM_DESIGN)
                    .sequenceOrder(1)
                    .expectedDurationMinutes(60)
                    .objective("Evaluate architecture and scalability principles")
                    .build();

            InterviewPlanRoundDto result = service.addRound(COMPANY_ID, 1L, req);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(101L);
            assertThat(result.getRoundName()).isEqualTo("System Design");
            assertThat(result.getRoundType()).isEqualTo(InterviewRoundType.SYSTEM_DESIGN);
            assertThat(result.getSequenceOrder()).isEqualTo(1);
        }

        @Test
        @DisplayName("addRound: fails on ARCHIVED plan")
        void addRound_Fails_ArchivedPlan() {
            InterviewPlan plan = InterviewPlan.builder()
                    .id(1L)
                    .companyId(COMPANY_ID)
                    .status(InterviewPlanStatus.ARCHIVED)
                    .build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));

            CreateRoundRequest req = CreateRoundRequest.builder()
                    .roundName("HR Screen")
                    .roundType(InterviewRoundType.RECRUITER_SCREEN)
                    .sequenceOrder(1)
                    .expectedDurationMinutes(30)
                    .build();

            assertThatThrownBy(() -> service.addRound(COMPANY_ID, 1L, req))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot add rounds to an ARCHIVED");
        }

        @Test
        @DisplayName("reorderRounds: updates sequence order 1..N")
        void reorderRounds_Success() {
            InterviewPlan plan = InterviewPlan.builder().id(1L).companyId(COMPANY_ID).build();
            InterviewPlanRound r1 = InterviewPlanRound.builder().id(10L).sequenceOrder(1).build();
            InterviewPlanRound r2 = InterviewPlanRound.builder().id(20L).sequenceOrder(2).build();
            InterviewPlanRound r3 = InterviewPlanRound.builder().id(30L).sequenceOrder(3).build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));
            when(interviewPlanRoundRepository.findByPlanIdOrderBySequenceOrderAsc(1L)).thenReturn(List.of(r1, r2, r3));
            when(interviewPlanRoundRepository.save(any(InterviewPlanRound.class))).thenAnswer(inv -> inv.getArgument(0));

            // Reorder to 30, 10, 20
            ReorderRoundsRequest req = ReorderRoundsRequest.builder().roundIds(List.of(30L, 10L, 20L)).build();
            List<InterviewPlanRoundDto> result = service.reorderRounds(COMPANY_ID, 1L, req);

            assertThat(result).hasSize(3);
            assertThat(result.get(0).getId()).isEqualTo(30L);
            assertThat(result.get(0).getSequenceOrder()).isEqualTo(1);
            assertThat(result.get(1).getId()).isEqualTo(10L);
            assertThat(result.get(1).getSequenceOrder()).isEqualTo(2);
            assertThat(result.get(2).getId()).isEqualTo(20L);
            assertThat(result.get(2).getSequenceOrder()).isEqualTo(3);
        }

        @Test
        @DisplayName("reorderRounds: rejects mismatched round IDs")
        void reorderRounds_Fails_MismatchedIds() {
            InterviewPlan plan = InterviewPlan.builder().id(1L).companyId(COMPANY_ID).build();
            InterviewPlanRound r1 = InterviewPlanRound.builder().id(10L).build();
            InterviewPlanRound r2 = InterviewPlanRound.builder().id(20L).build();

            when(interviewPlanRepository.findByIdAndCompanyId(1L, COMPANY_ID)).thenReturn(Optional.of(plan));
            when(interviewPlanRoundRepository.findByPlanIdOrderBySequenceOrderAsc(1L)).thenReturn(List.of(r1, r2));

            // Passing 999 instead of 20
            ReorderRoundsRequest req = ReorderRoundsRequest.builder().roundIds(List.of(10L, 999L)).build();

            assertThatThrownBy(() -> service.reorderRounds(COMPANY_ID, 1L, req))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Reorder list must contain exactly all current round IDs");
        }
    }

    @Nested
    @DisplayName("3. Application Interview Planning & Lifecycle Integration Tests")
    class ApplicationInterviewPlanningTests {

        @Test
        @DisplayName("planInterviewForApplication: successfully creates interview and transitions from SCREENING to INTERVIEW")
        void planInterview_Success_ScreeningStage() {
            JobApplication app = JobApplication.builder()
                    .id(500L)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.SCREENING)
                    .build();

            InterviewPlan plan = InterviewPlan.builder().id(1L).companyId(COMPANY_ID).build();
            InterviewPlanRound round = InterviewPlanRound.builder()
                    .id(10L)
                    .plan(plan)
                    .roundName("Technical Interview")
                    .roundType(InterviewRoundType.TECHNICAL)
                    .expectedDurationMinutes(45)
                    .objective("Data structures & algorithms")
                    .build();

            when(jobApplicationRepository.findById(500L)).thenReturn(Optional.of(app));
            when(interviewPlanRoundRepository.findById(10L)).thenReturn(Optional.of(round));
            when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> {
                Interview i = inv.getArgument(0);
                i.setId(700L);
                return i;
            });

            PlanInterviewForApplicationRequest req = PlanInterviewForApplicationRequest.builder()
                    .planRoundId(10L)
                    .scheduledAt(LocalDateTime.now().plusDays(2))
                    .meetingPlatform("Google Meet")
                    .meetingLink("https://meet.google.com/abc-defg-hij")
                    .notes("Candidate requested morning slot")
                    .build();

            InterviewResponse resp = service.planInterviewForApplication(COMPANY_ID, 500L, req, USER_ID);

            assertThat(resp).isNotNull();
            assertThat(resp.getId()).isEqualTo(700L);
            assertThat(resp.getRound()).isEqualTo(InterviewRound.TECHNICAL);
            assertThat(resp.getDurationMinutes()).isEqualTo(45);
            verify(applicationLifecycleEngine, times(1)).executeTransition(any());
        }

        @Test
        @DisplayName("planInterviewForApplication: rejects terminal state application")
        void planInterview_Fails_TerminalState() {
            JobApplication app = JobApplication.builder()
                    .id(500L)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.REJECTED)
                    .build();

            when(jobApplicationRepository.findById(500L)).thenReturn(Optional.of(app));

            PlanInterviewForApplicationRequest req = PlanInterviewForApplicationRequest.builder()
                    .planRoundId(10L)
                    .scheduledAt(LocalDateTime.now().plusDays(1))
                    .build();

            assertThatThrownBy(() -> service.planInterviewForApplication(COMPANY_ID, 500L, req, USER_ID))
                    .isInstanceOf(ApplicationNotInInterviewStageException.class)
                    .hasMessageContaining("Cannot plan interview: application is in terminal state");
        }

        @Test
        @DisplayName("planInterviewForApplication: rejects unscreened APPLIED state")
        void planInterview_Fails_AppliedState() {
            JobApplication app = JobApplication.builder()
                    .id(500L)
                    .companyId(COMPANY_ID)
                    .status(ApplicationStatus.APPLIED)
                    .build();

            when(jobApplicationRepository.findById(500L)).thenReturn(Optional.of(app));

            PlanInterviewForApplicationRequest req = PlanInterviewForApplicationRequest.builder()
                    .planRoundId(10L)
                    .scheduledAt(LocalDateTime.now().plusDays(1))
                    .build();

            assertThatThrownBy(() -> service.planInterviewForApplication(COMPANY_ID, 500L, req, USER_ID))
                    .isInstanceOf(ApplicationNotInInterviewStageException.class)
                    .hasMessageContaining("must be screened or shortlisted first");
        }

        @Test
        @DisplayName("planInterviewForApplication: denies cross-tenant application access")
        void planInterview_Fails_CrossTenant() {
            JobApplication app = JobApplication.builder()
                    .id(500L)
                    .companyId(OTHER_COMPANY_ID)
                    .status(ApplicationStatus.SHORTLISTED)
                    .build();

            when(jobApplicationRepository.findById(500L)).thenReturn(Optional.of(app));

            PlanInterviewForApplicationRequest req = PlanInterviewForApplicationRequest.builder()
                    .planRoundId(10L)
                    .scheduledAt(LocalDateTime.now().plusDays(1))
                    .build();

            assertThatThrownBy(() -> service.planInterviewForApplication(COMPANY_ID, 500L, req, USER_ID))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Job application not found within company scope");
        }
    }

    @Nested
    @DisplayName("4. Interviewer Assignment & Eligibility Tests")
    class InterviewerAssignmentTests {

        @Test
        @DisplayName("assignInterviewer: successfully assigns active company interviewer and syncs LEAD to primary")
        void assignInterviewer_Success() {
            Interview interview = Interview.builder()
                    .id(700L)
                    .companyId(COMPANY_ID)
                    .build();

            User interviewer = User.builder()
                    .id(88L)
                    .firstName("Sarah")
                    .lastName("Engineer")
                    .email("sarah@company.com")
                    .active(true)
                    .deleted(false)
                    .build();

            CompanyMember membership = CompanyMember.builder()
                    .user(interviewer)
                    .company(Company.builder().id(COMPANY_ID).build())
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(userRepository.findById(88L)).thenReturn(Optional.of(interviewer));
            when(companyMemberRepository.findByUserIdAndCompanyId(88L, COMPANY_ID)).thenReturn(Optional.of(membership));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(700L, 88L)).thenReturn(false);
            when(interviewAssignmentRepository.save(any(InterviewAssignment.class))).thenAnswer(inv -> {
                InterviewAssignment a = inv.getArgument(0);
                a.setId(1001L);
                return a;
            });

            AssignInterviewerRequest req = AssignInterviewerRequest.builder()
                    .interviewerId(88L)
                    .role(InterviewerAssignmentRole.LEAD)
                    .notes("Lead technical interviewer")
                    .build();

            InterviewAssignmentDto result = service.assignInterviewer(COMPANY_ID, 700L, req, USER_ID);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(1001L);
            assertThat(result.getInterviewerId()).isEqualTo(88L);
            assertThat(result.getRole()).isEqualTo(InterviewerAssignmentRole.LEAD);
            assertThat(result.getStatus()).isEqualTo(AssignmentStatus.ASSIGNED);
            assertThat(interview.getInterviewer()).isEqualTo(interviewer);
            assertThat(interview.getInterviewerEmail()).isEqualTo("sarah@company.com");
        }

        @Test
        @DisplayName("assignInterviewer: duplicate assignment is prevented")
        void assignInterviewer_Fails_Duplicate() {
            Interview interview = Interview.builder().id(700L).companyId(COMPANY_ID).build();
            User interviewer = User.builder().id(88L).active(true).deleted(false).build();
            CompanyMember membership = CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(userRepository.findById(88L)).thenReturn(Optional.of(interviewer));
            when(companyMemberRepository.findByUserIdAndCompanyId(88L, COMPANY_ID)).thenReturn(Optional.of(membership));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(700L, 88L)).thenReturn(true);

            AssignInterviewerRequest req = AssignInterviewerRequest.builder().interviewerId(88L).build();

            assertThatThrownBy(() -> service.assignInterviewer(COMPANY_ID, 700L, req, USER_ID))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("Interviewer is already assigned");
        }

        @Test
        @DisplayName("assignInterviewer: rejects inactive user")
        void assignInterviewer_Fails_InactiveUser() {
            Interview interview = Interview.builder().id(700L).companyId(COMPANY_ID).build();
            User interviewer = User.builder().id(88L).active(false).deleted(false).build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(userRepository.findById(88L)).thenReturn(Optional.of(interviewer));

            AssignInterviewerRequest req = AssignInterviewerRequest.builder().interviewerId(88L).build();

            assertThatThrownBy(() -> service.assignInterviewer(COMPANY_ID, 700L, req, USER_ID))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("account is inactive or deleted");
        }

        @Test
        @DisplayName("assignInterviewer: rejects non-member user")
        void assignInterviewer_Fails_NonMember() {
            Interview interview = Interview.builder().id(700L).companyId(COMPANY_ID).build();
            User interviewer = User.builder().id(88L).active(true).deleted(false).build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(userRepository.findById(88L)).thenReturn(Optional.of(interviewer));
            when(companyMemberRepository.findByUserIdAndCompanyId(88L, COMPANY_ID)).thenReturn(Optional.empty());

            AssignInterviewerRequest req = AssignInterviewerRequest.builder().interviewerId(88L).build();

            assertThatThrownBy(() -> service.assignInterviewer(COMPANY_ID, 700L, req, USER_ID))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("does not belong to the target company");
        }

        @Test
        @DisplayName("reassignInterviewer: successfully reassigns with reason audit")
        void reassignInterviewer_Success() {
            Interview interview = Interview.builder().id(700L).companyId(COMPANY_ID).build();
            User oldInterviewer = User.builder().id(88L).build();
            User newInterviewer = User.builder().id(99L).firstName("Alex").lastName("Dev").active(true).deleted(false).build();

            InterviewAssignment assignment = InterviewAssignment.builder()
                    .id(1001L)
                    .interview(interview)
                    .companyId(COMPANY_ID)
                    .interviewer(oldInterviewer)
                    .role(InterviewerAssignmentRole.TECHNICAL_EVALUATOR)
                    .status(AssignmentStatus.ASSIGNED)
                    .build();

            CompanyMember newMembership = CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(interviewAssignmentRepository.findByIdAndInterviewIdAndCompanyId(1001L, 700L, COMPANY_ID))
                    .thenReturn(Optional.of(assignment));
            when(userRepository.findById(99L)).thenReturn(Optional.of(newInterviewer));
            when(companyMemberRepository.findByUserIdAndCompanyId(99L, COMPANY_ID)).thenReturn(Optional.of(newMembership));
            when(interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(700L, 99L)).thenReturn(false);
            when(interviewAssignmentRepository.save(any(InterviewAssignment.class))).thenAnswer(inv -> inv.getArgument(0));

            ReassignInterviewerRequest req = ReassignInterviewerRequest.builder()
                    .newInterviewerId(99L)
                    .reason("Original interviewer has emergency conflict")
                    .notes("Handover complete")
                    .build();

            InterviewAssignmentDto result = service.reassignInterviewer(COMPANY_ID, 700L, 1001L, req, USER_ID);

            assertThat(result).isNotNull();
            assertThat(result.getInterviewerId()).isEqualTo(99L);
            assertThat(result.getReassignmentReason()).isEqualTo("Original interviewer has emergency conflict");
        }

        @Test
        @DisplayName("reassignInterviewer: rejects reassigning to same interviewer")
        void reassignInterviewer_Fails_SameInterviewer() {
            Interview interview = Interview.builder().id(700L).companyId(COMPANY_ID).build();
            User interviewer = User.builder().id(88L).build();
            InterviewAssignment assignment = InterviewAssignment.builder()
                    .id(1001L)
                    .interview(interview)
                    .companyId(COMPANY_ID)
                    .interviewer(interviewer)
                    .build();

            when(interviewRepository.findById(700L)).thenReturn(Optional.of(interview));
            when(interviewAssignmentRepository.findByIdAndInterviewIdAndCompanyId(1001L, 700L, COMPANY_ID))
                    .thenReturn(Optional.of(assignment));

            ReassignInterviewerRequest req = ReassignInterviewerRequest.builder()
                    .newInterviewerId(88L)
                    .reason("Same")
                    .build();

            assertThatThrownBy(() -> service.reassignInterviewer(COMPANY_ID, 700L, 1001L, req, USER_ID))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot reassign to the currently assigned interviewer");
        }

        @Test
        @DisplayName("removeAssignment: successfully removes assignment")
        void removeAssignment_Success() {
            InterviewAssignment assignment = InterviewAssignment.builder().id(1001L).build();

            when(interviewAssignmentRepository.findByIdAndInterviewIdAndCompanyId(1001L, 700L, COMPANY_ID))
                    .thenReturn(Optional.of(assignment));

            service.removeAssignment(COMPANY_ID, 700L, 1001L, "Cancelled round", USER_ID);

            verify(interviewAssignmentRepository, times(1)).delete(assignment);
        }

        @Test
        @DisplayName("getEligibleInterviewers: returns active company members")
        void getEligibleInterviewers_Success() {
            User u1 = User.builder().id(1L).firstName("Alice").lastName("Smith").email("alice@comp.com").role(Role.INTERVIEWER).active(true).deleted(false).build();
            User u2 = User.builder().id(2L).firstName("Bob").lastName("Jones").email("bob@comp.com").role(Role.HIRING_MANAGER).active(true).deleted(false).build();

            CompanyMember m1 = CompanyMember.builder().user(u1).status(CompanyMemberStatus.ACTIVE).build();
            CompanyMember m2 = CompanyMember.builder().user(u2).status(CompanyMemberStatus.ACTIVE).build();

            when(companyMemberRepository.findByCompanyIdAndStatus(COMPANY_ID, CompanyMemberStatus.ACTIVE)).thenReturn(List.of(m1, m2));

            List<InterviewerCandidateDto> result = service.getEligibleInterviewers(COMPANY_ID);

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getName()).isEqualTo("Alice Smith");
            assertThat(result.get(1).getName()).isEqualTo("Bob Jones");
        }
    }
}

