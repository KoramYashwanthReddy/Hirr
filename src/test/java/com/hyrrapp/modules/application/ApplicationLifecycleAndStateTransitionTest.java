package com.hyrrapp.modules.application;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InvalidApplicationStatusTransitionException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngineImpl;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 14 — Application Lifecycle & State Transition Engine Tests")
class ApplicationLifecycleAndStateTransitionTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ObjectProvider<CompanyMemberRepository> companyMemberRepositoryProvider;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    @Mock
    private ObjectProvider<CacheManager> cacheManagerProvider;

    private ApplicationLifecycleEngine lifecycleEngine;

    private User candidateUser;
    private User otherCandidate;
    private User recruiterUser;
    private User hiringManagerUser;
    private User companyAdminUser;
    private User interviewerUser;
    private User systemAdminUser;
    private Company company;
    private JobApplication application;

    @BeforeEach
    void setUp() {
        lenient().when(companyMemberRepositoryProvider.getIfAvailable()).thenReturn(companyMemberRepository);
        lenient().when(outboxServiceProvider.getIfAvailable()).thenReturn(null);
        lenient().when(cacheManagerProvider.getIfAvailable()).thenReturn(null);

        lifecycleEngine = new ApplicationLifecycleEngineImpl(
                jobApplicationRepository,
                statusHistoryRepository,
                userRepository,
                applicationRecruiterAuthorization,
                notificationService,
                companyMemberRepositoryProvider,
                outboxServiceProvider,
                cacheManagerProvider
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        otherCandidate = User.builder()
                .id(102L)
                .email("intruder@example.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        hiringManagerUser = User.builder()
                .id(202L)
                .email("hiringmanager@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        companyAdminUser = User.builder()
                .id(203L)
                .email("admin@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        interviewerUser = User.builder()
                .id(204L)
                .email("interviewer@acme.com")
                .role(Role.USER)
                .enabled(true)
                .build();

        systemAdminUser = User.builder()
                .id(301L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        company = Company.builder()
                .id(50L)
                .name("Acme Corp")
                .build();

        application = JobApplication.builder()
                .id(1001L)
                .user(candidateUser)
                .jobId(77L)
                .companyId(50L)
                .companyName("Acme Corp")
                .jobTitle("Principal Java Engineer")
                .status(ApplicationStatus.APPLIED)
                .version(1L)
                .build();

        lenient().when(userRepository.findByEmail(candidateUser.getEmail())).thenReturn(Optional.of(candidateUser));
        lenient().when(userRepository.findByEmail(otherCandidate.getEmail())).thenReturn(Optional.of(otherCandidate));
        lenient().when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        lenient().when(userRepository.findByEmail(hiringManagerUser.getEmail())).thenReturn(Optional.of(hiringManagerUser));
        lenient().when(userRepository.findByEmail(companyAdminUser.getEmail())).thenReturn(Optional.of(companyAdminUser));
        lenient().when(userRepository.findByEmail(interviewerUser.getEmail())).thenReturn(Optional.of(interviewerUser));
        lenient().when(userRepository.findByEmail(systemAdminUser.getEmail())).thenReturn(Optional.of(systemAdminUser));

        lenient().when(jobApplicationRepository.findById(1001L)).thenReturn(Optional.of(application));
        lenient().when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Company memberships
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(50L, recruiterUser.getId())).thenReturn(Optional.of(
                CompanyMember.builder().company(company).user(recruiterUser).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()
        ));
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(50L, hiringManagerUser.getId())).thenReturn(Optional.of(
                CompanyMember.builder().company(company).user(hiringManagerUser).role(CompanyRole.HIRING_MANAGER).status(CompanyMemberStatus.ACTIVE).build()
        ));
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(50L, companyAdminUser.getId())).thenReturn(Optional.of(
                CompanyMember.builder().company(company).user(companyAdminUser).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()
        ));
        lenient().when(companyMemberRepository.findByCompanyIdAndUserId(50L, interviewerUser.getId())).thenReturn(Optional.of(
                CompanyMember.builder().company(company).user(interviewerUser).role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build()
        ));
    }

    @Nested
    @DisplayName("1. Canonical State Model & Matrix Invariants")
    class CanonicalStateModelTests {

        @Test
        @DisplayName("All 8 canonical application states exist and report correct terminal flags")
        void testCanonicalStatesAndTerminalFlags() {
            assertThat(ApplicationStatus.values()).containsExactlyInAnyOrder(
                    ApplicationStatus.APPLIED,
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.HIRED,
                    ApplicationStatus.REJECTED,
                    ApplicationStatus.WITHDRAWN
            );

            assertThat(ApplicationStatus.HIRED.isTerminal()).isTrue();
            assertThat(ApplicationStatus.REJECTED.isTerminal()).isTrue();
            assertThat(ApplicationStatus.WITHDRAWN.isTerminal()).isTrue();

            assertThat(ApplicationStatus.APPLIED.isTerminal()).isFalse();
            assertThat(ApplicationStatus.SCREENING.isTerminal()).isFalse();
            assertThat(ApplicationStatus.SHORTLISTED.isTerminal()).isFalse();
            assertThat(ApplicationStatus.INTERVIEW.isTerminal()).isFalse();
            assertThat(ApplicationStatus.OFFER.isTerminal()).isFalse();

            assertThat(ApplicationStatus.APPLIED.isActive()).isTrue();
            assertThat(ApplicationStatus.HIRED.isActive()).isFalse();
        }

        @Test
        @DisplayName("Terminal states have empty allowed transitions across all roles")
        void testTerminalStatesHaveNoOutgoingTransitions() {
            for (ApplicationStatus terminal : Set.of(ApplicationStatus.HIRED, ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN)) {
                assertThat(lifecycleEngine.getAllowedNextStatuses(terminal, "RECRUITER")).isEmpty();
                assertThat(lifecycleEngine.getAllowedNextStatuses(terminal, "COMPANY_ADMIN")).isEmpty();
                assertThat(lifecycleEngine.getAllowedNextStatuses(terminal, "CANDIDATE")).isEmpty();
                assertThat(lifecycleEngine.getAllowedNextStatuses(terminal, "ADMIN")).isEmpty();
            }
        }
    }

    @Nested
    @DisplayName("2. Forward Lifecycle Progression")
    class ForwardLifecycleProgressionTests {

        @Test
        @DisplayName("APPLIED -> SCREENING transition by recruiter succeeds")
        void testAppliedToScreening() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .reason("Resume matches technical requirements")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
            verify(jobApplicationRepository).save(application);

            ArgumentCaptor<ApplicationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
            verify(statusHistoryRepository).save(historyCaptor.capture());

            ApplicationStatusHistory history = historyCaptor.getValue();
            assertThat(history.getPreviousStatus()).isEqualTo(ApplicationStatus.APPLIED);
            assertThat(history.getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
            assertThat(history.getActorRole()).isEqualTo("RECRUITER");
            assertThat(history.getReason()).contains("Resume matches technical requirements");
        }

        @Test
        @DisplayName("SCREENING -> SHORTLISTED transition by hiring manager succeeds")
        void testScreeningToShortlisted() {
            application.setStatus(ApplicationStatus.SCREENING);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SHORTLISTED)
                    .reason("Candidate shortlisted for technical panel interview")
                    .actorEmail(hiringManagerUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
            verify(jobApplicationRepository).save(application);
        }

        @Test
        @DisplayName("SHORTLISTED -> INTERVIEW transition succeeds")
        void testShortlistedToInterview() {
            application.setStatus(ApplicationStatus.SHORTLISTED);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.INTERVIEW)
                    .reason("Interview scheduled")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        }

        @Test
        @DisplayName("INTERVIEW -> OFFER transition succeeds")
        void testInterviewToOffer() {
            application.setStatus(ApplicationStatus.INTERVIEW);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.OFFER)
                    .reason("All interview loops cleared with strong positive consensus")
                    .actorEmail(hiringManagerUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.OFFER);
        }

        @Test
        @DisplayName("OFFER -> HIRED transition by Company Admin succeeds")
        void testOfferToHiredByCompanyAdmin() {
            application.setStatus(ApplicationStatus.OFFER);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.HIRED)
                    .reason("Offer signed and background verification verified")
                    .actorEmail(companyAdminUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.HIRED);
        }
    }

    @Nested
    @DisplayName("3. Rollback & Alternative Valid Transitions")
    class RollbackTransitionTests {

        @Test
        @DisplayName("SCREENING -> APPLIED rollback succeeds")
        void testScreeningToAppliedRollback() {
            application.setStatus(ApplicationStatus.SCREENING);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.APPLIED)
                    .reason("Re-evaluating pool criteria")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        }

        @Test
        @DisplayName("SHORTLISTED -> SCREENING rollback succeeds")
        void testShortlistedToScreeningRollback() {
            application.setStatus(ApplicationStatus.SHORTLISTED);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .reason("Returning to screening for recruiter clarification")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
        }

        @Test
        @DisplayName("INTERVIEW -> SHORTLISTED return to talent pool succeeds")
        void testInterviewToShortlisted() {
            application.setStatus(ApplicationStatus.INTERVIEW);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SHORTLISTED)
                    .reason("Waiting for additional requisitions")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        }

        @Test
        @DisplayName("OFFER -> INTERVIEW renegotiation succeeds")
        void testOfferToInterview() {
            application.setStatus(ApplicationStatus.OFFER);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.INTERVIEW)
                    .reason("Counter-offer requires technical scope clarification")
                    .actorEmail(hiringManagerUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        }
    }

    @Nested
    @DisplayName("4. Rejection Policy & Preconditions")
    class RejectionPolicyTests {

        @Test
        @DisplayName("Rejection from APPLIED requires a non-blank reason")
        void testRejectionRequiresMandatoryReason() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.REJECTED)
                    .reason("   ") // blank reason
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("rejection reason must be provided");
        }

        @Test
        @DisplayName("Rejection from INTERVIEW with valid reason sets rejectedAt and persists reason")
        void testRejectionFromInterviewWithValidReason() {
            application.setStatus(ApplicationStatus.INTERVIEW);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.REJECTED)
                    .reason("Failed system design round due to distributed consensus gaps")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(application.getRejectedAt()).isNotNull();
            assertThat(application.getRejectionReason()).isEqualTo("Failed system design round due to distributed consensus gaps");

            ArgumentCaptor<ApplicationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
            verify(statusHistoryRepository).save(historyCaptor.capture());
            assertThat(historyCaptor.getValue().getNewStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(historyCaptor.getValue().getReason()).contains("Failed system design round");
        }
    }

    @Nested
    @DisplayName("5. Candidate Self-Service Withdrawal")
    class CandidateWithdrawalTests {

        @Test
        @DisplayName("Candidate can withdraw their own application from APPLIED")
        void testCandidateWithdrawOwnApplication() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.WITHDRAWN)
                    .reason("Accepted an offer from another company")
                    .actorEmail(candidateUser.getEmail())
                    .candidateInitiated(true)
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
            assertThat(application.getWithdrawnAt()).isNotNull();

            ArgumentCaptor<ApplicationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
            verify(statusHistoryRepository).save(historyCaptor.capture());
            assertThat(historyCaptor.getValue().getActorRole()).isEqualTo("CANDIDATE");
        }

        @Test
        @DisplayName("Candidate cannot withdraw another candidate's application")
        void testCandidateCannotWithdrawOthersApplication() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.WITHDRAWN)
                    .reason("Unauthorized attempt")
                    .actorEmail(otherCandidate.getEmail())
                    .candidateInitiated(true)
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("own applications");
        }

        @Test
        @DisplayName("Candidate cannot promote their own application to SCREENING or OFFER")
        void testCandidateCannotPromoteSelf() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .actorEmail(candidateUser.getEmail())
                    .candidateInitiated(true)
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Candidates may only withdraw");
        }

        @Test
        @DisplayName("Recruiter cannot transition an application to WITHDRAWN")
        void testRecruiterCannotSetWithdrawn() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.WITHDRAWN)
                    .reason("Recruiter forced withdrawal")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Recruiters cannot transition an application to WITHDRAWN");
        }
    }

    @Nested
    @DisplayName("6. Terminal State Immutability")
    class TerminalStateImmutabilityTests {

        @Test
        @DisplayName("HIRED application is strictly immutable and cannot transition to REJECTED or any other state")
        void testHiredStateIsImmutable() {
            application.setStatus(ApplicationStatus.HIRED);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.REJECTED)
                    .reason("Rescinding hire after acceptance")
                    .actorEmail(companyAdminUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state HIRED");
        }

        @Test
        @DisplayName("REJECTED application cannot transition to SCREENING or APPLIED (no in-place reopen)")
        void testRejectedStateIsImmutable() {
            application.setStatus(ApplicationStatus.REJECTED);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.APPLIED)
                    .reason("Attempting reopen")
                    .actorEmail(candidateUser.getEmail())
                    .candidateInitiated(true)
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state REJECTED");
        }

        @Test
        @DisplayName("WITHDRAWN application cannot transition to APPLIED or any other state")
        void testWithdrawnStateIsImmutable() {
            application.setStatus(ApplicationStatus.WITHDRAWN);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.APPLIED)
                    .reason("Attempting reactivation")
                    .actorEmail(candidateUser.getEmail())
                    .candidateInitiated(true)
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("terminal state WITHDRAWN");
        }
    }

    @Nested
    @DisplayName("7. Role Authorization & Invariant Enforcement")
    class RoleAuthorizationTests {

        @Test
        @DisplayName("Standard Recruiter cannot confirm hire (OFFER -> HIRED requires Admin/Owner)")
        void testStandardRecruiterCannotConfirmHire() {
            application.setStatus(ApplicationStatus.OFFER);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.HIRED)
                    .reason("Recruiter attempting to confirm hire")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Only company owners or administrators can confirm hire");
        }

        @Test
        @DisplayName("Interviewer role cannot perform application status transitions")
        void testInterviewerCannotTransitionStatus() {
            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SHORTLISTED)
                    .reason("Interviewer trying to move stage")
                    .actorEmail(interviewerUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Interviewers are not authorized");
        }

        @Test
        @DisplayName("Invalid matrix skips (e.g. APPLIED -> HIRED or APPLIED -> OFFER) are rejected")
        void testInvalidMatrixSkipsAreRejected() {
            ApplicationTransitionCommand cmdAppliedToHired = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.HIRED)
                    .actorEmail(companyAdminUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmdAppliedToHired))
                    .isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("Cannot move application from APPLIED to HIRED");

            ApplicationTransitionCommand cmdAppliedToOffer = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.OFFER)
                    .actorEmail(companyAdminUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmdAppliedToOffer))
                    .isInstanceOf(InvalidApplicationStatusTransitionException.class)
                    .hasMessageContaining("Cannot move application from APPLIED to OFFER");
        }
    }

    @Nested
    @DisplayName("8. Optimistic Concurrency & Idempotency")
    class ConcurrencyAndIdempotencyTests {

        @Test
        @DisplayName("Stale expectedVersion triggers OptimisticLockingFailureException")
        void testOptimisticLockingPrecheck() {
            application.setVersion(5L);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .expectedVersion(4L) // Stale version
                    .reason("Moving with stale version")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            assertThatThrownBy(() -> lifecycleEngine.executeTransition(cmd))
                    .isInstanceOf(OptimisticLockingFailureException.class)
                    .hasMessageContaining("version mismatch: expected 4, current 5");
        }

        @Test
        @DisplayName("Matching expectedVersion succeeds without conflict")
        void testMatchingVersionSucceeds() {
            application.setVersion(3L);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .expectedVersion(3L)
                    .reason("Moving with matching version")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);
            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
        }

        @Test
        @DisplayName("Transition to existing status returns idempotently without extra audit entries")
        void testIdempotentStatusTransition() {
            application.setStatus(ApplicationStatus.SCREENING);

            ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
                    .applicationId(1001L)
                    .targetStatus(ApplicationStatus.SCREENING)
                    .reason("Duplicate call")
                    .actorEmail(recruiterUser.getEmail())
                    .build();

            JobApplicationResponse response = lifecycleEngine.executeTransition(cmd);

            assertThat(response.getStatus()).isEqualTo(ApplicationStatus.SCREENING);
            verify(jobApplicationRepository, never()).save(any());
            verify(statusHistoryRepository, never()).save(any());
        }
    }
}
