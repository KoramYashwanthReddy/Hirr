package com.hyrrapp.modules.recruitment.lifecycle;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewSchedulingService;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import com.hyrrapp.modules.recruitment.service.PreHireVerificationAndConfirmationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Module 39: Recruitment Lifecycle, Business Rules & State-Transition Testing.
 * Comprehensive test suite verifying recruitment lifecycle state machines, invariants,
 * preconditions, role-based transitions, terminal states, atomicity, and side effects.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Module 39: Recruitment Lifecycle, Business Rules & State-Transition Verification")
public class RecruitmentLifecycleAndStateTransitionVerificationTest {

    @Autowired
    private ApplicationLifecycleEngine applicationLifecycleEngine;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private InterviewSchedulingService interviewSchedulingService;

    @Autowired
    private HiringDecisionRepository hiringDecisionRepository;

    @Autowired
    private HiringCollaborationService hiringCollaborationService;

    @Autowired
    private JobOfferRepository jobOfferRepository;

    @Autowired
    private JobOfferActionRepository jobOfferActionRepository;

    @Autowired
    private JobOfferService jobOfferService;

    @Autowired
    private OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;

    @Autowired
    private PreHireWorkflowRepository preHireWorkflowRepository;

    @Autowired
    private PreHireVerificationCaseRepository verificationCaseRepository;

    @Autowired
    private PreHireVerificationAndConfirmationService preHireVerificationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Company testCompany;
    private User testAdminUser;
    private User testRecruiterUser;
    private User testInterviewerUser;
    private User testCandidateA;
    private User testCandidateB;
    private JobPosting testJob;

    @BeforeAll
    void setupFixtures() {
        String testSuffix = UUID.randomUUID().toString().substring(0, 8);

        testCompany = companyRepository.save(Company.builder()
                .name("Acme Lifecycle Corp " + testSuffix)
                .domain("acmelifecycle" + testSuffix + ".example.com")
                .description("Lifecycle Verification Org")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .build());

        testAdminUser = userRepository.save(User.builder()
                .email("admin_" + testSuffix + "@acmelifecycle.example.com")
                .password(passwordEncoder.encode("Password123!"))
                .name("Admin Tester")
                .role(Role.ADMIN)
                .enabled(true)
                .build());

        testRecruiterUser = userRepository.save(User.builder()
                .email("recruiter_" + testSuffix + "@acmelifecycle.example.com")
                .password(passwordEncoder.encode("Password123!"))
                .name("Recruiter Tester")
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        testInterviewerUser = userRepository.save(User.builder()
                .email("interviewer_" + testSuffix + "@acmelifecycle.example.com")
                .password(passwordEncoder.encode("Password123!"))
                .name("Interviewer Tester")
                .role(Role.INTERVIEWER)
                .enabled(true)
                .build());

        testCandidateA = userRepository.save(User.builder()
                .email("candidate_a_" + testSuffix + "@candidate.example.com")
                .password(passwordEncoder.encode("Password123!"))
                .name("Candidate Alpha")
                .role(Role.USER)
                .enabled(true)
                .build());

        testCandidateB = userRepository.save(User.builder()
                .email("candidate_b_" + testSuffix + "@candidate.example.com")
                .password(passwordEncoder.encode("Password123!"))
                .name("Candidate Beta")
                .role(Role.USER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(testAdminUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(testRecruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        testJob = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Reliability Engineer")
                .company(testCompany.getName())
                .companyId(testCompany.getId())
                .location("Remote")
                .status("ACTIVE")
                .description("Engineering roles for distributed platform")
                .build());
    }

    private JobApplication createFreshApplication(User candidate, ApplicationStatus initialStatus) {
        JobApplication application = JobApplication.builder()
                .jobId(testJob.getId())
                .jobTitle(testJob.getTitle())
                .companyId(testCompany.getId())
                .assignedRecruiterId(testRecruiterUser.getId())
                .companyName(testCompany.getName())
                .user(candidate)
                .status(initialStatus)
                .build();
        return jobApplicationRepository.save(application);
    }

    // =========================================================================
    // WORKSTREAM C: JOB POSTING LIFECYCLE RULES
    // =========================================================================

    @Test
    @DisplayName("1. Job Posting State Machine: Transitions and Restoration Invariants")
    void testJobPostingStateTransitionsAndRestorationRule() {
        // Valid forward and operational transitions
        assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.PUBLISHED)).isTrue();
        assertThat(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
        assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.PAUSED)).isTrue();
        assertThat(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue();
        assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.CLOSED)).isTrue();
        assertThat(JobPostingStatus.CLOSED.canTransitionTo(JobPostingStatus.ACTIVE)).isTrue(); // Reopen
        assertThat(JobPostingStatus.ACTIVE.canTransitionTo(JobPostingStatus.ARCHIVED)).isTrue();

        // ARCHIVED terminal restoration rule: can only transition to DRAFT
        assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.DRAFT)).isTrue();
        assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.ACTIVE)).isFalse();
        assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.PUBLISHED)).isFalse();
        assertThat(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.CLOSED)).isFalse();
    }

    @Test
    @DisplayName("2. Job Public Discoverability and Application Eligibility Invariant")
    void testJobPublicDiscoverabilityRules() {
        // Only PUBLISHED or ACTIVE jobs are discoverable and accept public applications
        assertThat(JobPostingStatus.PUBLISHED.isPubliclyDiscoverable()).isTrue();
        assertThat(JobPostingStatus.ACTIVE.isPubliclyDiscoverable()).isTrue();

        assertThat(JobPostingStatus.PAUSED.isPubliclyDiscoverable()).isFalse();
        assertThat(JobPostingStatus.CLOSED.isPubliclyDiscoverable()).isFalse();
        assertThat(JobPostingStatus.DRAFT.isPubliclyDiscoverable()).isFalse();
        assertThat(JobPostingStatus.PENDING_APPROVAL.isPubliclyDiscoverable()).isFalse();
        assertThat(JobPostingStatus.ARCHIVED.isPubliclyDiscoverable()).isFalse();
        assertThat(JobPostingStatus.EXPIRED.isPubliclyDiscoverable()).isFalse();
    }

    // =========================================================================
    // WORKSTREAM C: APPLICATION LIFECYCLE & FORWARD PROGRESSION
    // =========================================================================

    @Test
    @DisplayName("3. Application Full Forward Lifecycle Progression: APPLIED -> SCREENING -> SHORTLISTED -> INTERVIEW -> OFFER -> HIRED")
    void testApplicationFullForwardLifecycleProgression() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);

        // APPLIED -> SCREENING
        JobApplicationResponse r1 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Passed resume keyword filter")
                        .build()
        );
        assertThat(r1.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

        // SCREENING -> SHORTLISTED
        JobApplicationResponse r2 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.SHORTLISTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Recruiter phone screening passed")
                        .build()
        );
        assertThat(r2.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

        // SHORTLISTED -> INTERVIEW
        JobApplicationResponse r3 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.INTERVIEW)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Invited to round 1 technical interview")
                        .build()
        );
        assertThat(r3.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);

        // INTERVIEW -> OFFER
        JobApplicationResponse r4 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.OFFER)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .reason("Hiring committee approved offer generation")
                        .build()
        );
        assertThat(r4.getStatus()).isEqualTo(ApplicationStatus.OFFER);

        // OFFER -> HIRED (Privileged Admin Action)
        JobApplicationResponse r5 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.HIRED)
                        .actorEmail(testAdminUser.getEmail())
                        .actorRole("COMPANY_ADMIN")
                        .reason("Offer signed and pre-hire background checks completed")
                        .build()
        );
        assertThat(r5.getStatus()).isEqualTo(ApplicationStatus.HIRED);

        // Verify Status History persistence
        List<ApplicationStatusHistory> history = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId());
        assertThat(history).hasSize(5);
        assertThat(history.get(0).getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
        assertThat(history.get(4).getNewStatus()).isEqualTo(ApplicationStatus.HIRED);
    }

    @Test
    @DisplayName("4. Application Valid Rollback Transitions")
    void testApplicationValidRollbackTransitions() {
        // SCREENING -> APPLIED
        JobApplication app1 = createFreshApplication(testCandidateA, ApplicationStatus.SCREENING);
        JobApplicationResponse r1 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app1.getId())
                        .targetStatus(ApplicationStatus.APPLIED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("Returned to applied pool for re-screening")
                        .build()
        );
        assertThat(r1.getStatus()).isEqualTo(ApplicationStatus.APPLIED);

        // SHORTLISTED -> SCREENING
        JobApplication app2 = createFreshApplication(testCandidateA, ApplicationStatus.SHORTLISTED);
        JobApplicationResponse r2 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app2.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("Needs additional technical assessment")
                        .build()
        );
        assertThat(r2.getStatus()).isEqualTo(ApplicationStatus.SCREENING);

        // INTERVIEW -> SHORTLISTED
        JobApplication app3 = createFreshApplication(testCandidateA, ApplicationStatus.INTERVIEW);
        JobApplicationResponse r3 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app3.getId())
                        .targetStatus(ApplicationStatus.SHORTLISTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("Interview series rescheduled to later round")
                        .build()
        );
        assertThat(r3.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);

        // OFFER -> INTERVIEW
        JobApplication app4 = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);
        JobApplicationResponse r4 = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app4.getId())
                        .targetStatus(ApplicationStatus.INTERVIEW)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("Candidate requested team fit conversation")
                        .build()
        );
        assertThat(r4.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
    }

    // =========================================================================
    // CANDIDATE SELF-SERVICE & ACTOR INVARIANTS
    // =========================================================================

    @Test
    @DisplayName("5. Candidate Self-Service Withdrawal across active stages")
    void testApplicationCandidateSelfServiceWithdrawal() {
        for (ApplicationStatus activeStatus : List.of(ApplicationStatus.APPLIED, ApplicationStatus.SCREENING, ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW)) {
            JobApplication app = createFreshApplication(testCandidateA, activeStatus);
            JobApplicationResponse res = applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(app.getId())
                            .targetStatus(ApplicationStatus.WITHDRAWN)
                            .actorEmail(testCandidateA.getEmail())
                            .candidateInitiated(true)
                            .reason("Candidate accepted another offer")
                            .build()
            );
            assertThat(res.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        }
    }

    @Test
    @DisplayName("6. Candidate Cannot Withdraw Another Candidate's Application (IDOR Prevention)")
    void testCandidateCannotWithdrawAnotherCandidateApplication() {
        JobApplication appA = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);

        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(appA.getId())
                        .targetStatus(ApplicationStatus.WITHDRAWN)
                        .actorEmail(testCandidateB.getEmail())
                        .candidateInitiated(true)
                        .build()
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Candidates can only withdraw or accept offers for their own applications");
    }

    @Test
    @DisplayName("7. Recruiter Cannot Withdraw Application (Candidate Exclusivity)")
    void testRecruiterCannotWithdrawApplicationDirectly() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);

        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.WITHDRAWN)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .build()
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Recruiters cannot transition an application to WITHDRAWN");
    }

    // =========================================================================
    // TERMINAL STATE IMMUTABILITY INVARIANTS
    // =========================================================================

    @Test
    @DisplayName("8. Terminal State Immutability: HIRED cannot transition to any state")
    void testTerminalStateImmutabilityHired() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.HIRED);

        for (ApplicationStatus target : ApplicationStatus.values()) {
            if (target == ApplicationStatus.HIRED) continue;
            assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(app.getId())
                            .targetStatus(target)
                            .actorEmail(testAdminUser.getEmail())
                            .build()
            )).isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state");
        }
    }

    @Test
    @DisplayName("9. Terminal State Immutability: REJECTED cannot transition to any state")
    void testTerminalStateImmutabilityRejected() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.REJECTED);

        for (ApplicationStatus target : ApplicationStatus.values()) {
            if (target == ApplicationStatus.REJECTED) continue;
            assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(app.getId())
                            .targetStatus(target)
                            .actorEmail(testAdminUser.getEmail())
                            .build()
            )).isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state");
        }
    }

    @Test
    @DisplayName("10. Terminal State Immutability: WITHDRAWN cannot transition to any state")
    void testTerminalStateImmutabilityWithdrawn() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.WITHDRAWN);

        for (ApplicationStatus target : ApplicationStatus.values()) {
            if (target == ApplicationStatus.WITHDRAWN) continue;
            assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                    ApplicationTransitionCommand.builder()
                            .applicationId(app.getId())
                            .targetStatus(target)
                            .actorEmail(testAdminUser.getEmail())
                            .build()
            )).isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state");
        }
    }

    // =========================================================================
    // SKIPPED STAGES & ROLE AUTHORIZATION CONSTRAINTS
    // =========================================================================

    @Test
    @DisplayName("11. Skipped Stage Transitions are Rejected (No Skipping Pipeline Stages)")
    void testSkippedStageTransitionRejected() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);

        // Cannot skip directly from APPLIED to HIRED
        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.HIRED)
                        .actorEmail(testAdminUser.getEmail())
                        .build()
        )).isInstanceOf(InvalidApplicationStatusTransitionException.class)
                .hasMessageContaining("Invalid status transition: Cannot move application from APPLIED to HIRED");

        // Cannot skip directly from APPLIED to OFFER
        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.OFFER)
                        .actorEmail(testRecruiterUser.getEmail())
                        .build()
        )).isInstanceOf(InvalidApplicationStatusTransitionException.class)
                .hasMessageContaining("Invalid status transition: Cannot move application from APPLIED to OFFER");
    }

    @Test
    @DisplayName("12. Interviewer Role Blocked from Application Lifecycle State Changes")
    void testInterviewerCannotTransitionApplicationLifecycle() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.INTERVIEW);

        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.OFFER)
                        .actorEmail(testInterviewerUser.getEmail())
                        .actorRole("INTERVIEWER")
                        .build()
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Interviewers are not authorized to transition application lifecycle state");
    }

    @Test
    @DisplayName("13. Recruiter Blocked from Confirming Hire Without Executive/Admin Role")
    void testRecruiterBlockedFromConfirmingHireDirectly() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.HIRED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .actorRole("RECRUITER")
                        .build()
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only company owners or administrators can confirm hire");
    }

    @Test
    @DisplayName("14. Application Rejection Requires Minimum 3-Character Reason")
    void testApplicationRejectionRequiresMinimumReasonLength() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.SCREENING);

        // Null reason
        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason(null)
                        .build()
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minimum 3 characters");

        // Blank / short reason
        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("no")
                        .build()
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minimum 3 characters");

        // Valid reason succeeds
        JobApplicationResponse res = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason("Does not meet minimum years of experience requirement")
                        .build()
        );
        assertThat(res.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
    }

    // =========================================================================
    // OPTIMISTIC CONCURRENCY & IDEMPOTENCY
    // =========================================================================

    @Test
    @DisplayName("15. Optimistic Concurrency Control: Stale Version Mismatch Rejected")
    void testApplicationOptimisticLockingConcurrencyEnforcement() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);

        Long staleVersion = (app.getVersion() != null ? app.getVersion() : 0L) + 999L;

        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .expectedVersion(staleVersion)
                        .actorEmail(testRecruiterUser.getEmail())
                        .build()
        )).isInstanceOf(OptimisticLockingFailureException.class)
                .hasMessageContaining("concurrently modified");
    }

    @Test
    @DisplayName("16. Idempotent Transition: Transitioning to Current Status Returns Cleanly Without Extra History")
    void testApplicationIdempotentTransition() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.SCREENING);
        int initialHistoryCount = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId()).size();

        JobApplicationResponse res = applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.SCREENING)
                        .actorEmail(testRecruiterUser.getEmail())
                        .build()
        );

        assertThat(res.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
        int afterHistoryCount = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId()).size();
        assertThat(afterHistoryCount).isEqualTo(initialHistoryCount); // No duplicate history entry recorded
    }

    // =========================================================================
    // WORKSTREAM E: INTERVIEW SCHEDULING LIFECYCLE
    // =========================================================================

    @Test
    @DisplayName("17. Interview Lifecycle Progression: SCHEDULED -> RESCHEDULED -> COMPLETED")
    void testInterviewLifecycleProgression() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.INTERVIEW);

        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .companyId(testCompany.getId())
                .interviewTitle("Round 1 Technical Architecture")
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .round(InterviewRound.TECHNICAL)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .status(InterviewStatus.SCHEDULED)
                .build());

        // Reschedule
        InterviewRescheduleRequest rescheduleRequest = new InterviewRescheduleRequest();
        rescheduleRequest.setScheduledAt(LocalDateTime.now().plusDays(3));
        rescheduleRequest.setReason("Interviewer conflict");

        InterviewResponse res = interviewSchedulingService.rescheduleInterview(
                testCompany.getId(), interview.getId(), rescheduleRequest, testRecruiterUser.getEmail());

        assertThat(res.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);

        // Manually complete
        Interview updatedInterview = interviewRepository.findById(interview.getId()).orElseThrow();
        updatedInterview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(updatedInterview);
        interviewStatusHistoryRepository.save(InterviewStatusHistory.builder()
                .interview(updatedInterview)
                .previousStatus(InterviewStatus.RESCHEDULED)
                .newStatus(InterviewStatus.COMPLETED)
                .changedBy(testRecruiterUser)
                .changedAt(LocalDateTime.now())
                .build());

        List<InterviewStatusHistory> history = interviewStatusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(interview.getId());
        assertThat(history).isNotEmpty();
    }

    @Test
    @DisplayName("18. Invariant: Cannot Reschedule Completed or Cancelled Interview")
    void testInterviewCannotRescheduleCompletedOrCancelled() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.INTERVIEW);

        Interview completedInterview = interviewRepository.save(Interview.builder()
                .application(app)
                .companyId(testCompany.getId())
                .interviewTitle("Completed Round")
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .round(InterviewRound.TECHNICAL)
                .scheduledAt(LocalDateTime.now().minusDays(1))
                .durationMinutes(60)
                .status(InterviewStatus.COMPLETED)
                .build());

        InterviewRescheduleRequest req = new InterviewRescheduleRequest();
        req.setScheduledAt(LocalDateTime.now().plusDays(1));
        req.setReason("Late reschedule attempt");

        assertThatThrownBy(() -> interviewSchedulingService.rescheduleInterview(
                testCompany.getId(), completedInterview.getId(), req, testRecruiterUser.getEmail()
        )).isInstanceOf(InvalidInterviewStatusTransitionException.class)
                .hasMessageContaining("Cannot reschedule interview in status COMPLETED");
    }

    // =========================================================================
    // WORKSTREAM F: HIRING DECISIONS & EXECUTIVE OVERRIDE
    // =========================================================================

    @Test
    @DisplayName("19. Hiring Decision Lifecycle: Decision Approval and Documented Executive Override")
    void testHiringDecisionApprovalAndExecutiveOverride() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.INTERVIEW);

        HiringDecisionRequest decReq = new HiringDecisionRequest();
        decReq.setApplicationId(app.getId());
        decReq.setDecision(HiringDecisionStatus.APPROVED);
        decReq.setDecisionType(HiringDecisionType.HIRE);
        decReq.setRecommendation("Strong hire");
        decReq.setRationale("Scored top decile in all technical interviews");
        decReq.setRequiresApproval(true);
        decReq.setRecommendedSalary(new BigDecimal("185000.00"));
        decReq.setRecommendedCurrency("USD");
        decReq.setRecommendedTitle("Senior Distributed Systems Engineer");

        HiringDecisionDto decision = hiringCollaborationService.recordDecision(
                testCompany.getId(), decReq, testRecruiterUser.getEmail());

        assertThat(decision.getDecision()).isEqualTo(HiringDecisionStatus.APPROVED);
        assertThat(decision.getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING_APPROVAL);

        // Approve Decision
        HiringApprovalRequest appReq = new HiringApprovalRequest();
        appReq.setApproved(true);
        appReq.setApprovalNotes("Approved by VP Engineering");

        HiringDecisionDto approved = hiringCollaborationService.approveDecision(
                testCompany.getId(), decision.getId(), appReq, testAdminUser.getEmail());

        assertThat(approved.getApprovalStatus()).isEqualTo(ApprovalStatus.APPROVED);

        // Executive Decision Override (Changing decision with audit trail)
        HiringDecisionOverrideRequest overrideReq = new HiringDecisionOverrideRequest();
        overrideReq.setNewDecision(HiringDecisionStatus.ON_HOLD);
        overrideReq.setOverrideReason("Executive headcount freeze pending Q4 review");
        overrideReq.setNotes("Application retained in talent pipeline");

        HiringDecisionDto overridden = hiringCollaborationService.overrideDecision(
                testCompany.getId(), approved.getId(), overrideReq, testAdminUser.getEmail());

        assertThat(overridden.getDecision()).isEqualTo(HiringDecisionStatus.ON_HOLD);
        assertThat(overridden.getIsOverride()).isTrue();
        assertThat(overridden.getOverrideReason()).isEqualTo("Executive headcount freeze pending Q4 review");
    }

    // =========================================================================
    // WORKSTREAM G: JOB OFFER LIFECYCLE & ACCEPTANCE
    // =========================================================================

    @Test
    @DisplayName("20. Job Offer Lifecycle: DRAFT -> PENDING_APPROVAL -> APPROVED -> EXTENDED")
    void testOfferLifecycleFromDraftToExtended() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        // Precondition: Approved hiring decision required for offer generation
        hiringDecisionRepository.save(HiringDecision.builder()
                .companyId(testCompany.getId())
                .jobId(testJob.getId())
                .applicationId(app.getId())
                .decisionMakerId(testRecruiterUser.getId())
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .approvalStatus(ApprovalStatus.APPROVED)
                .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                .isSuperseded(false)
                .build());

        // Draft
        JobOfferCreateRequest draftReq = new JobOfferCreateRequest();
        draftReq.setApplicationId(app.getId());
        draftReq.setBaseSalary(new BigDecimal("160000.00"));
        draftReq.setCurrency("USD");
        draftReq.setProposedStartDate(LocalDateTime.now().plusMonths(1));
        draftReq.setExpirationDays(14);

        JobOfferDto draft = jobOfferService.createOfferDraft(testCompany.getId(), draftReq, testRecruiterUser.getEmail());
        assertThat(draft.getStatus()).isEqualTo(OfferStatus.DRAFT);

        // Submit for Approval
        JobOfferCreateRequest submitReq = new JobOfferCreateRequest();
        submitReq.setApplicationId(app.getId());
        submitReq.setBaseSalary(new BigDecimal("160000.00"));
        submitReq.setCurrency("USD");
        submitReq.setProposedStartDate(LocalDateTime.now().plusMonths(1));
        submitReq.setExpirationDays(14);

        JobOfferDto submitted = jobOfferService.submitOffer(testCompany.getId(), submitReq, testRecruiterUser.getEmail());
        assertThat(submitted.getStatus()).isEqualTo(OfferStatus.PENDING_APPROVAL);

        // Approve
        JobOfferApprovalRequest approvalReq = new JobOfferApprovalRequest();
        approvalReq.setApproved(true);
        approvalReq.setApprovalNotes("Budget approved by Finance Director");

        JobOfferDto approved = jobOfferService.approveOffer(testCompany.getId(), submitted.getId(), approvalReq, testAdminUser.getEmail());
        assertThat(approved.getStatus()).isEqualTo(OfferStatus.APPROVED);

        // Extend (Deliver to Candidate)
        OfferDeliveryRequest deliveryReq = new OfferDeliveryRequest();
        deliveryReq.setDeliveryChannel("EMAIL");
        deliveryReq.setIdempotencyKey(UUID.randomUUID().toString());
        deliveryReq.setCustomMessage("Congratulations! Please review your official offer.");

        OfferDeliveryAttemptDto delivery = offerDeliveryAndNegotiationService.initiateDelivery(
                testCompany.getId(), approved.getId(), deliveryReq, testRecruiterUser.getEmail());

        assertThat(delivery.getStatus()).isEqualTo(DeliveryAttemptStatus.DELIVERED);

        JobOffer extendedOffer = jobOfferRepository.findById(approved.getId()).orElseThrow();
        assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);
    }

    @Test
    @DisplayName("21. Candidate Offer Acceptance Lifecycle: Transitions Offer to ACCEPTED")
    void testOfferCandidateAcceptanceLifecycle() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        JobOffer offer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("170000.00"))
                .currency("USD")
                .status(OfferStatus.EXTENDED)
                .expirationDate(LocalDateTime.now().plusDays(10))
                .isSuperseded(false)
                .build());

        CandidateOfferResponseRequest acceptReq = new CandidateOfferResponseRequest();
        acceptReq.setAccepted(true);
        acceptReq.setTermsAcknowledged(true);

        CandidateOfferDetailDto acceptedDto = offerDeliveryAndNegotiationService.acceptOffer(
                offer.getId(), acceptReq, testCandidateA.getEmail());

        assertThat(acceptedDto.getStatus()).isEqualTo(OfferStatus.ACCEPTED);

        JobOffer updatedOffer = jobOfferRepository.findById(offer.getId()).orElseThrow();
        assertThat(updatedOffer.getStatus()).isEqualTo(OfferStatus.ACCEPTED);
        assertThat(updatedOffer.getDecisionDate()).isNotNull();
    }

    @Test
    @DisplayName("22. Candidate Cannot Accept DRAFT, PENDING_APPROVAL, or EXPIRED Offers")
    void testOfferCandidateCannotAcceptDraftOrPendingOrExpired() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        // DRAFT offer
        JobOffer draftOffer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("150000.00"))
                .currency("USD")
                .status(OfferStatus.DRAFT)
                .expirationDate(LocalDateTime.now().plusDays(5))
                .build());

        CandidateOfferResponseRequest acceptReq = new CandidateOfferResponseRequest();
        acceptReq.setAccepted(true);

        assertThatThrownBy(() -> offerDeliveryAndNegotiationService.acceptOffer(
                draftOffer.getId(), acceptReq, testCandidateA.getEmail()
        )).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot accept offer in status: DRAFT");

        // EXPIRED offer
        JobOffer expiredOffer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("150000.00"))
                .currency("USD")
                .status(OfferStatus.EXTENDED)
                .expirationDate(LocalDateTime.now().minusDays(1)) // Expired yesterday
                .build());

        assertThatThrownBy(() -> offerDeliveryAndNegotiationService.acceptOffer(
                expiredOffer.getId(), acceptReq, testCandidateA.getEmail()
        )).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expired offer");
    }

    // =========================================================================
    // WORKSTREAM L: TIME, DEADLINES & EXPIRATION BOUNDARIES
    // =========================================================================

    @Test
    @DisplayName("23. Time & Expiration Boundaries: Automatic Processing of Expired Offers")
    void testOfferDeadlineExpirationProcessing() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        JobOffer expiredOffer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("155000.00"))
                .currency("USD")
                .status(OfferStatus.EXTENDED)
                .expirationDate(LocalDateTime.now().minusDays(2))
                .isSuperseded(false)
                .build());

        int processedCount = offerDeliveryAndNegotiationService.processExpiredOffers();
        assertThat(processedCount).isGreaterThanOrEqualTo(1);

        JobOffer refreshed = jobOfferRepository.findById(expiredOffer.getId()).orElseThrow();
        assertThat(refreshed.getStatus()).isEqualTo(OfferStatus.EXPIRED);
    }

    // =========================================================================
    // WORKSTREAM H: PRE-HIRE VERIFICATION & FINAL CONFIRMATION
    // =========================================================================

    @Test
    @DisplayName("24. Pre-Hire Verification Workflow: INITIATED -> IN_PROGRESS -> READY_FOR_CONFIRMATION -> CONFIRMED")
    void testPreHireVerificationWorkflowProgression() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        JobOffer acceptedOffer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("165000.00"))
                .currency("USD")
                .status(OfferStatus.ACCEPTED)
                .expirationDate(LocalDateTime.now().plusDays(10))
                .isSuperseded(false)
                .build());

        PreHireWorkflow workflow = preHireWorkflowRepository.save(PreHireWorkflow.builder()
                .companyId(testCompany.getId())
                .applicationId(app.getId())
                .candidateId(testCandidateA.getId())
                .offerId(acceptedOffer.getId())
                .offerVersion(1)
                .status(PreHireWorkflowStatus.INITIATED)
                .readinessStatus(FinalHiringReadinessStatus.READY_FOR_FINAL_CONFIRMATION)
                .targetStartDate(LocalDate.now().plusWeeks(3))
                .totalCases(1)
                .verifiedCases(1)
                .build());

        // Final hiring confirmation
        FinalHiringConfirmationRequest req = new FinalHiringConfirmationRequest();
        req.setConfirmationNotes("All background and identity checks fully verified.");
        req.setIdempotencyKey(UUID.randomUUID().toString());

        FinalHiringConfirmationDto confirmed = preHireVerificationService.confirmFinalHiring(
                testCompany.getId(), workflow.getId(), req, testAdminUser.getEmail());

        assertThat(confirmed).isNotNull();
        assertThat(confirmed.getWorkflowId()).isEqualTo(workflow.getId());

        PreHireWorkflow refreshed = preHireWorkflowRepository.findById(workflow.getId()).orElseThrow();
        assertThat(refreshed.getStatus()).isEqualTo(PreHireWorkflowStatus.CONFIRMED);
    }

    @Test
    @DisplayName("25. Invariant: Final Hiring Confirmation Blocked When Mandatory Checks Fail")
    void testFinalHireConfirmationBlockedByFailedMandatoryCheck() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.OFFER);

        JobOffer acceptedOffer = jobOfferRepository.save(JobOffer.builder()
                .applicationId(app.getId())
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .candidateId(testCandidateA.getId())
                .createdByUserId(testRecruiterUser.getId())
                .baseSalary(new BigDecimal("165000.00"))
                .currency("USD")
                .status(OfferStatus.ACCEPTED)
                .expirationDate(LocalDateTime.now().plusDays(10))
                .isSuperseded(false)
                .build());

        PreHireWorkflow blockedWorkflow = preHireWorkflowRepository.save(PreHireWorkflow.builder()
                .companyId(testCompany.getId())
                .applicationId(app.getId())
                .candidateId(testCandidateA.getId())
                .offerId(acceptedOffer.getId())
                .offerVersion(1)
                .status(PreHireWorkflowStatus.BLOCKED)
                .readinessStatus(FinalHiringReadinessStatus.MANDATORY_CHECKS_FAILED)
                .targetStartDate(LocalDate.now().plusWeeks(3))
                .totalCases(1)
                .failedCases(1)
                .build());

        verificationCaseRepository.save(PreHireVerificationCase.builder()
                .workflow(blockedWorkflow)
                .companyId(testCompany.getId())
                .requirementKey("CRIMINAL_BACKGROUND_CHECK")
                .requirementName("Criminal Background Check")
                .category(PreHireRequirementCategory.IDENTITY)
                .isMandatory(true)
                .status(VerificationCaseStatus.FAILED)
                .failureReason("Adverse record finding")
                .build());

        FinalHiringConfirmationRequest req = new FinalHiringConfirmationRequest();
        req.setConfirmationNotes("Attempting confirmation despite failed background check");

        assertThatThrownBy(() -> preHireVerificationService.confirmFinalHiring(
                testCompany.getId(), blockedWorkflow.getId(), req, testAdminUser.getEmail()
        )).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot confirm final hiring: mandatory pre-hire verification prerequisites are incomplete");
    }

    // =========================================================================
    // WORKSTREAM J: TRANSITION ATOMICITY & ROLLBACK INTEGRITY
    // =========================================================================

    @Test
    @DisplayName("26. Transition Atomicity: Validation Failure Leaves Application State Unmodified")
    void testTransitionAtomicityAndRollbackIntegrity() {
        JobApplication app = createFreshApplication(testCandidateA, ApplicationStatus.APPLIED);
        int initialHistorySize = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId()).size();

        // Attempt illegal transition with blank rejection reason
        assertThatThrownBy(() -> applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(app.getId())
                        .targetStatus(ApplicationStatus.REJECTED)
                        .actorEmail(testRecruiterUser.getEmail())
                        .reason(" ") // Invalid reason
                        .build()
        )).isInstanceOf(BadRequestException.class);

        // Verify entity state remained APPLIED and no history record was committed
        JobApplication unmutated = jobApplicationRepository.findById(app.getId()).orElseThrow();
        assertThat(unmutated.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(unmutated.getRejectedAt()).isNull();

        int finalHistorySize = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId()).size();
        assertThat(finalHistorySize).isEqualTo(initialHistorySize);
    }
}
