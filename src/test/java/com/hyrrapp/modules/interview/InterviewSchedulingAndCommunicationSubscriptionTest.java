package com.hyrrapp.modules.interview;

import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.calendar.repository.UserAvailabilityExceptionRepository;
import com.hyrrapp.modules.calendar.repository.UserWorkingHoursRepository;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewerAssignmentRole;
import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewRescheduledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewConflictDetectionService;
import com.hyrrapp.modules.interview.service.InterviewTimezoneService;
import com.hyrrapp.modules.interview.service.impl.InterviewSchedulingServiceImpl;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.recruitment.dto.RecruitmentCommunicationDto;
import com.hyrrapp.modules.recruitment.dto.SendRecruitmentCommunicationRequest;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunication;
import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunicationTemplate;
import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.listener.RecruitmentCommunicationEventListener;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationDeliveryAttemptRepository;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationRepository;
import com.hyrrapp.modules.recruitment.repository.RecruitmentCommunicationTemplateRepository;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import com.hyrrapp.modules.recruitment.service.RecruitmentTemplateEngine;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentCommunicationServiceImpl;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentTemplateEngineImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 64 — Advanced Interview Scheduling, Candidate Communication & Subscription Entitlements")
public class InterviewSchedulingAndCommunicationSubscriptionTest {

    // Repositories & services
    @Mock private InterviewRepository interviewRepository;
    @Mock private InterviewAssignmentRepository interviewAssignmentRepository;
    @Mock private InterviewStatusHistoryRepository interviewStatusHistoryRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyMemberRepository companyMemberRepository;
    @Mock private UserWorkingHoursRepository userWorkingHoursRepository;
    @Mock private UserAvailabilityExceptionRepository userAvailabilityExceptionRepository;
    @Mock private CalendarAvailabilityService calendarAvailabilityService;
    @Mock private ApplicationEventPublisher applicationEventPublisher;

    @Mock private BillingAccountRepository billingAccountRepository;
    @Mock private EntitlementEvaluationService entitlementEvaluationService;
    @Mock private UsageMeteringService usageMeteringService;

    @Mock private ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    @Mock private ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    @Mock private ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;

    @Mock private RecruitmentCommunicationRepository communicationRepository;
    @Mock private RecruitmentCommunicationDeliveryAttemptRepository deliveryAttemptRepository;
    @Mock private RecruitmentCommunicationTemplateRepository templateRepository;
    @Mock private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private ObjectProvider<NotificationService> notificationServiceProvider;
    @Mock private ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;

    private InterviewTimezoneService timezoneService;
    private InterviewConflictDetectionService conflictDetectionService;
    private InterviewSchedulingServiceImpl schedulingService;

    private RecruitmentTemplateEngine templateEngine;
    private RecruitmentCommunicationServiceImpl communicationService;
    private RecruitmentCommunicationEventListener communicationEventListener;

    private final Long COMPANY_ID = 500L;
    private final Long BILLING_ACCOUNT_ID = 900L;
    private final String RECRUITER_EMAIL = "lead.recruiter@enterprise.com";
    private final Long RECRUITER_ID = 10L;
    private final Long CANDIDATE_USER_ID = 20L;
    private final Long INTERVIEWER_1_ID = 30L;
    private final Long INTERVIEWER_2_ID = 31L;
    private final Long INTERVIEW_ID = 100L;

    private User recruiter;
    private User candidate;
    private User interviewer1;
    private User interviewer2;
    private JobApplication application;
    private Interview interview;
    private BillingAccountEntity billingAccount;

    @BeforeEach
    void setUp() {
        timezoneService = new InterviewTimezoneService();
        conflictDetectionService = new InterviewConflictDetectionService(
                interviewRepository,
                interviewAssignmentRepository,
                jobApplicationRepository,
                userWorkingHoursRepository,
                userAvailabilityExceptionRepository
        );

        when(billingAccountRepositoryProvider.getIfAvailable()).thenReturn(billingAccountRepository);
        when(entitlementEvaluationServiceProvider.getIfAvailable()).thenReturn(entitlementEvaluationService);
        when(usageMeteringServiceProvider.getIfAvailable()).thenReturn(usageMeteringService);

        schedulingService = new InterviewSchedulingServiceImpl(
                interviewRepository,
                interviewAssignmentRepository,
                interviewStatusHistoryRepository,
                jobApplicationRepository,
                userRepository,
                companyMemberRepository,
                timezoneService,
                conflictDetectionService,
                calendarAvailabilityService,
                userAvailabilityExceptionRepository,
                billingAccountRepositoryProvider,
                entitlementEvaluationServiceProvider,
                usageMeteringServiceProvider
        );

        // Inject application event publisher via reflection/field setter
        org.springframework.test.util.ReflectionTestUtils.setField(schedulingService, "applicationEventPublisher", applicationEventPublisher);

        templateEngine = new RecruitmentTemplateEngineImpl(templateRepository);
        communicationService = new RecruitmentCommunicationServiceImpl(
                communicationRepository,
                deliveryAttemptRepository,
                templateRepository,
                jobApplicationRepository,
                interviewRepository,
                userRepository,
                notificationPreferenceRepository,
                companyAccessPolicyService,
                templateEngine,
                notificationServiceProvider,
                emailCommunicationServiceProvider,
                billingAccountRepositoryProvider,
                entitlementEvaluationServiceProvider
        );

        communicationEventListener = new RecruitmentCommunicationEventListener(communicationService);

        recruiter = User.builder().id(RECRUITER_ID).email(RECRUITER_EMAIL).name("Lead Recruiter").role(Role.RECRUITER).build();
        candidate = User.builder().id(CANDIDATE_USER_ID).email("candidate@email.com").name("Jane Doe").role(Role.USER).build();
        interviewer1 = User.builder().id(INTERVIEWER_1_ID).email("eng.lead@enterprise.com").name("Alex Tech").role(Role.INTERVIEWER).build();
        interviewer2 = User.builder().id(INTERVIEWER_2_ID).email("staff.eng@enterprise.com").name("Morgan Arch").role(Role.INTERVIEWER).build();

        application = JobApplication.builder()
                .id(200L)
                .companyId(COMPANY_ID)
                .companyName("Enterprise Cloud Corp")
                .jobTitle("Principal Architect")
                .user(candidate)
                .build();

        interview = Interview.builder()
                .id(INTERVIEW_ID)
                .companyId(COMPANY_ID)
                .application(application)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(3).withHour(14).withMinute(0))
                .durationMinutes(60)
                .timezone("UTC")
                .interviewer(interviewer1)
                .notes("Confidential internal notes regarding salary expectations and rubric focus")
                .rescheduleCount(0)
                .build();

        billingAccount = BillingAccountEntity.builder()
                .id(BILLING_ACCOUNT_ID)
                .companyId(COMPANY_ID)
                .billingName("Enterprise Account")
                .status(com.hyrrapp.modules.billing.entity.BillingAccountStatus.ACTIVE)
                .build();

        when(billingAccountRepository.findByCompanyId(COMPANY_ID)).thenReturn(Optional.of(billingAccount));
        when(userRepository.findByEmail(RECRUITER_EMAIL)).thenReturn(Optional.of(recruiter));
        when(userRepository.findById(RECRUITER_ID)).thenReturn(Optional.of(recruiter));
        when(userRepository.findById(CANDIDATE_USER_ID)).thenReturn(Optional.of(candidate));
        when(userRepository.findById(INTERVIEWER_1_ID)).thenReturn(Optional.of(interviewer1));
        when(userRepository.findById(INTERVIEWER_2_ID)).thenReturn(Optional.of(interviewer2));

        when(interviewRepository.findByIdAndCompanyId(INTERVIEW_ID, COMPANY_ID)).thenReturn(Optional.of(interview));
        when(interviewRepository.findById(INTERVIEW_ID)).thenReturn(Optional.of(interview));
        when(jobApplicationRepository.findById(200L)).thenReturn(Optional.of(application));
        when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

        CompanyMember member = CompanyMember.builder().status(CompanyMemberStatus.ACTIVE).build();
        when(companyMemberRepository.findByUserIdAndCompanyId(anyLong(), eq(COMPANY_ID))).thenReturn(Optional.of(member));

        RecruitmentCommunicationTemplate defaultInviteTpl = RecruitmentCommunicationTemplate.builder()
                .id(1L)
                .templateKey("INTERVIEW_INVITATION")
                .templateName("Interview Invitation")
                .category(CommunicationCategory.INTERVIEW_INVITATION)
                .isSystemDefault(true)
                .isActive(true)
                .subjectTemplate("Interview Invitation: {{jobTitle}} with {{companyName}}")
                .bodyTemplate("Dear {{candidateName}}, interview at {{interviewDate}}")
                .build();
        when(templateRepository.findByTemplateKeyAndIsSystemDefaultTrue("INTERVIEW_INVITATION"))
                .thenReturn(Optional.of(defaultInviteTpl));
        when(templateRepository.findFirstByTemplateKeyAndIsActiveTrue("INTERVIEW_INVITATION"))
                .thenReturn(Optional.of(defaultInviteTpl));

        // Default: all features entitled
        when(entitlementEvaluationService.hasCapability(anyLong(), anyString())).thenReturn(true);
        when(entitlementEvaluationService.getNumericLimit(anyLong(), anyString())).thenReturn(500L);
    }

    // =========================================================================
    // 1. SCHEDULING LIFECYCLE & SUBSCRIPTION ENTITLEMENTS
    // =========================================================================

    @Nested
    @DisplayName("1. Scheduling Lifecycle & Entitlement Enforcement")
    class SchedulingLifecycleTests {

        @Test
        @DisplayName("Should successfully schedule interview with standard UTC and single interviewer")
        void testScheduleInterviewSuccess() {
            LocalDateTime proposed = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0);
            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(proposed)
                    .durationMinutes(45)
                    .timezone("UTC")
                    .meetingPlatform("Google Meet")
                    .meetingLink("https://meet.google.com/test-meet")
                    .notes("Review system design portfolio")
                    .build();

            InterviewResponse response = schedulingService.scheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
            verify(interviewRepository).save(any(Interview.class));
            verify(usageMeteringService).recordUsage(argThat(r ->
                    "company.interviews.scheduled".equals(r.getMetricKey()) &&
                    r.getBillingAccountId().equals(BILLING_ACCOUNT_ID) &&
                    r.getCompanyId().equals(COMPANY_ID)
            ));
            verify(applicationEventPublisher).publishEvent(any(InterviewScheduledEvent.class));
        }

        @Test
        @DisplayName("Should block non-UTC custom timezones when subscription lacks custom timezones capability")
        void testCustomTimezoneRestrictedWhenDisabled() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.scheduling.custom_timezones"))
                    .thenReturn(false);

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.now().plusDays(2).withHour(15).withMinute(0))
                    .durationMinutes(60)
                    .timezone("America/New_York")
                    .build();

            assertThatThrownBy(() -> schedulingService.scheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("interview.scheduling.custom_timezones");

            verify(interviewRepository, never()).save(any(Interview.class));
        }

        @Test
        @DisplayName("Should allow custom timezones when subscription possesses custom timezones capability")
        void testCustomTimezoneAllowedWhenEntitled() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.scheduling.custom_timezones"))
                    .thenReturn(true);

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.now().plusDays(2).withHour(15).withMinute(0))
                    .durationMinutes(60)
                    .timezone("Asia/Kolkata")
                    .meetingPlatform("Zoom")
                    .build();

            InterviewResponse response = schedulingService.scheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getTimezone()).isEqualTo("Asia/Kolkata");
            verify(interviewRepository).save(any(Interview.class));
        }

        @Test
        @DisplayName("Should block multi-interviewer panel when subscription lacks multi-interviewer capability")
        void testMultiInterviewerRestrictedWhenDisabled() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.scheduling.multi_interviewer"))
                    .thenReturn(false);

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.now().plusDays(2).withHour(11).withMinute(0))
                    .durationMinutes(60)
                    .timezone("UTC")
                    .interviewerIds(List.of(INTERVIEWER_1_ID, INTERVIEWER_2_ID))
                    .build();

            assertThatThrownBy(() -> schedulingService.scheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("interview.scheduling.multi_interviewer");

            verify(interviewRepository, never()).save(any(Interview.class));
        }

        @Test
        @DisplayName("Should enforce monthly scheduled interview quota limit")
        void testMonthlyQuotaExceededBlocksScheduling() {
            when(entitlementEvaluationService.getNumericLimit(BILLING_ACCOUNT_ID, "interview.scheduling.monthly_scheduled_limit"))
                    .thenReturn(25L);
            when(interviewRepository.countByCompanyId(COMPANY_ID)).thenReturn(25L);

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.now().plusDays(2).withHour(14).withMinute(0))
                    .durationMinutes(60)
                    .timezone("UTC")
                    .build();

            assertThatThrownBy(() -> schedulingService.scheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(QuotaExceededException.class)
                    .hasMessageContaining("company.interviews.scheduled");

            verify(interviewRepository, never()).save(any(Interview.class));
        }
    }

    // =========================================================================
    // 2. CONFLICT DETECTION & AVAILABILITY MATRIX
    // =========================================================================

    @Nested
    @DisplayName("2. Conflict Detection & Availability Matrix")
    class ConflictDetectionTests {

        @Test
        @DisplayName("Should block conflict check when conflict detection feature is not entitled")
        void testConflictCheckRestrictedWhenDisabled() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.scheduling.conflict_detection"))
                    .thenReturn(false);

            InterviewScheduleConflictCheckRequest req = InterviewScheduleConflictCheckRequest.builder()
                    .interviewId(INTERVIEW_ID)
                    .scheduledAt(LocalDateTime.now().plusDays(1).withHour(10).withMinute(0))
                    .durationMinutes(60)
                    .timezone("UTC")
                    .interviewerIds(List.of(INTERVIEWER_1_ID))
                    .build();

            assertThatThrownBy(() -> schedulingService.checkConflicts(COMPANY_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("interview.scheduling.conflict_detection");
        }

        @Test
        @DisplayName("Should detect conflict when proposed time overlaps with existing scheduled interview")
        void testConflictDetectionIdentifiesOverlap() {
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 15, 14, 0);

            Interview overlapping = Interview.builder()
                    .id(205L)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(proposed)
                    .durationMinutes(60)
                    .interviewer(interviewer1)
                    .build();

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(INTERVIEWER_1_ID), anyCollection()))
                    .thenReturn(List.of(overlapping));

            InterviewScheduleConflictCheckRequest req = InterviewScheduleConflictCheckRequest.builder()
                    .interviewId(INTERVIEW_ID)
                    .scheduledAt(proposed)
                    .durationMinutes(60)
                    .timezone("UTC")
                    .interviewerIds(List.of(INTERVIEWER_1_ID))
                    .build();

            InterviewConflictCheckResponse response = schedulingService.checkConflicts(COMPANY_ID, req, RECRUITER_EMAIL);

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflicts()).isNotEmpty();
        }

        @Test
        @DisplayName("Should return no conflict when proposed slot is completely available")
        void testConflictDetectionReportsNoConflictWhenAvailable() {
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 20, 10, 0);

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(INTERVIEWER_1_ID), anyCollection()))
                    .thenReturn(Collections.emptyList());

            InterviewScheduleConflictCheckRequest req = InterviewScheduleConflictCheckRequest.builder()
                    .interviewId(INTERVIEW_ID)
                    .scheduledAt(proposed)
                    .durationMinutes(45)
                    .timezone("UTC")
                    .interviewerIds(List.of(INTERVIEWER_1_ID))
                    .build();

            InterviewConflictCheckResponse response = schedulingService.checkConflicts(COMPANY_ID, req, RECRUITER_EMAIL);

            assertThat(response.isHasConflict()).isFalse();
            assertThat(response.getConflicts()).isEmpty();
        }
    }

    // =========================================================================
    // 3. RESCHEDULING & CANCELLATION TELEMETRY
    // =========================================================================

    @Nested
    @DisplayName("3. Rescheduling & Cancellation Telemetry")
    class ReschedulingAndCancellationTests {

        @Test
        @DisplayName("Should reschedule interview, increment reschedule count, and publish event")
        void testRescheduleInterviewIncrementsCount() {
            LocalDateTime newTime = LocalDateTime.now().plusDays(4).withHour(15).withMinute(0);
            InterviewRescheduleRequest req = InterviewRescheduleRequest.builder()
                    .scheduledAt(newTime)
                    .durationMinutes(60)
                    .timezone("UTC")
                    .reason("Candidate travel conflict")
                    .build();

            InterviewResponse response = schedulingService.rescheduleInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);

            ArgumentCaptor<Interview> captor = ArgumentCaptor.forClass(Interview.class);
            verify(interviewRepository).save(captor.capture());
            assertThat(captor.getValue().getRescheduleCount()).isEqualTo(1);
            assertThat(captor.getValue().getLastRescheduledAt()).isNotNull();

            verify(applicationEventPublisher).publishEvent(any(InterviewRescheduledEvent.class));
        }

        @Test
        @DisplayName("Should cancel interview, record cancellation reason, and publish event")
        void testCancelInterviewSetsStatusAndReason() {
            CancelInterviewRequest req = CancelInterviewRequest.builder()
                    .reason("Position filled internally")
                    .build();

            InterviewResponse response = schedulingService.cancelInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo(InterviewStatus.CANCELLED);

            ArgumentCaptor<Interview> captor = ArgumentCaptor.forClass(Interview.class);
            verify(interviewRepository).save(captor.capture());
            assertThat(captor.getValue().getStatus()).isEqualTo(InterviewStatus.CANCELLED);
            assertThat(captor.getValue().getCancellationReason()).isEqualTo("Position filled internally");

            verify(applicationEventPublisher).publishEvent(any(InterviewCancelledEvent.class));
        }

        @Test
        @DisplayName("Should reject cancellation on already cancelled interview")
        void testCannotCancelAlreadyCancelledInterview() {
            interview.setStatus(InterviewStatus.CANCELLED);

            CancelInterviewRequest req = CancelInterviewRequest.builder()
                    .reason("Duplicate cancellation attempt")
                    .build();

            assertThatThrownBy(() -> schedulingService.cancelInterview(COMPANY_ID, INTERVIEW_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(InvalidInterviewStatusTransitionException.class)
                    .hasMessageContaining("CANCELLED");
        }
    }

    // =========================================================================
    // 4. CANDIDATE PRIVACY & RECRUITER NOTES WITHHOLDING
    // =========================================================================

    @Nested
    @DisplayName("4. Candidate Privacy & Data Protection")
    class CandidatePrivacyTests {

        @Test
        @DisplayName("Candidate schedule view must withhold private recruiter notes")
        void testCandidateScheduleWithholdsInternalNotes() {
            InterviewScheduleDetailDto detail = schedulingService.getCandidateSchedule(CANDIDATE_USER_ID, INTERVIEW_ID, "UTC");

            assertThat(detail).isNotNull();
            assertThat(detail.getCandidateName()).isEqualTo("Jane Doe");
            assertThat(detail.getNotes()).isNull(); // Privacy rule: notes masked
        }

        @Test
        @DisplayName("Recruiter schedule view preserves full internal notes")
        void testRecruiterSchedulePreservesNotes() {
            InterviewScheduleDetailDto detail = schedulingService.getInterviewSchedule(COMPANY_ID, INTERVIEW_ID, RECRUITER_EMAIL, "UTC");

            assertThat(detail).isNotNull();
            assertThat(detail.getNotes()).isEqualTo("Confidential internal notes regarding salary expectations and rubric focus");
        }

        @Test
        @DisplayName("Unauthorized candidate cannot view another candidate's interview schedule")
        void testUnauthorizedCandidateRejected() {
            Long intruderUserId = 999L;

            assertThatThrownBy(() -> schedulingService.getCandidateSchedule(intruderUserId, INTERVIEW_ID, "UTC"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not own this interview");
        }
    }

    // =========================================================================
    // 5. CANDIDATE COMMUNICATION & TEMPLATE GATING
    // =========================================================================

    @Nested
    @DisplayName("5. Candidate Communication & Template Entitlements")
    class CommunicationEntitlementTests {

        @Test
        @DisplayName("Event listener dispatches interview invitation communication on scheduled event")
        void testEventListenerDispatchesInvitation() {
            when(communicationRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
            when(communicationRepository.save(any(RecruitmentCommunication.class))).thenAnswer(inv -> {
                RecruitmentCommunication c = inv.getArgument(0);
                c.setId(888L);
                return c;
            });

            InterviewScheduledEvent event = new InterviewScheduledEvent(INTERVIEW_ID, RECRUITER_EMAIL);
            communicationEventListener.onInterviewScheduled(event);

            verify(communicationRepository, atLeastOnce()).save(argThat(c ->
                    c.getCategory() == CommunicationCategory.INTERVIEW_INVITATION &&
                    c.getRelatedInterviewId().equals(INTERVIEW_ID) &&
                    c.getRecipientEmail().equals("candidate@email.com")
            ));
        }

        @Test
        @DisplayName("Should block custom communication templates when subscription lacks custom templates capability")
        void testCustomTemplateRestrictedOnStarterPlan() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.communication.custom_templates"))
                    .thenReturn(false);

            RecruitmentCommunicationTemplate customTpl = RecruitmentCommunicationTemplate.builder()
                    .id(77L)
                    .companyId(COMPANY_ID)
                    .templateKey("CUSTOM_TECH_INVITE")
                    .templateName("Custom Tech Invite")
                    .isSystemDefault(false)
                    .subjectTemplate("Invitation: {{jobTitle}}")
                    .bodyTemplate("Hello {{candidateName}}")
                    .build();

            when(templateRepository.findByTemplateKeyAndCompanyId("CUSTOM_TECH_INVITE", COMPANY_ID))
                    .thenReturn(Optional.of(customTpl));

            SendRecruitmentCommunicationRequest req = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .category(CommunicationCategory.INTERVIEW_INVITATION)
                    .templateKey("CUSTOM_TECH_INVITE")
                    .build();

            assertThatThrownBy(() -> communicationService.sendCommunication(COMPANY_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("interview.communication.custom_templates");
        }

        @Test
        @DisplayName("Should block automated reminders when subscription lacks automated reminders capability")
        void testAutomatedRemindersRestrictedWhenDisabled() {
            when(entitlementEvaluationService.hasCapability(BILLING_ACCOUNT_ID, "interview.communication.automated_reminders"))
                    .thenReturn(false);

            SendRecruitmentCommunicationRequest req = SendRecruitmentCommunicationRequest.builder()
                    .applicationId(200L)
                    .category(CommunicationCategory.INTERVIEW_REMINDER)
                    .customSubject("Interview Reminder")
                    .customMessage("Please remember your upcoming interview tomorrow.")
                    .build();

            assertThatThrownBy(() -> communicationService.sendCommunication(COMPANY_ID, req, RECRUITER_EMAIL))
                    .isInstanceOf(FeatureNotEntitledException.class)
                    .hasMessageContaining("interview.communication.automated_reminders");
        }
    }
}
