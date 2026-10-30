package com.hyrrapp.modules.interview;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.InterviewScheduleConflictException;
import com.hyrrapp.common.exception.InvalidInterviewStatusTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.WorkingHoursDto;
import com.hyrrapp.modules.calendar.entity.UserAvailabilityException;
import com.hyrrapp.modules.calendar.entity.UserWorkingHours;
import com.hyrrapp.modules.calendar.repository.UserAvailabilityExceptionRepository;
import com.hyrrapp.modules.calendar.repository.UserWorkingHoursRepository;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.interview.service.InterviewConflictDetectionService;
import com.hyrrapp.modules.interview.service.InterviewTimezoneService;
import com.hyrrapp.modules.interview.service.impl.InterviewSchedulingServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 21 — Interview Scheduling, Availability & Conflict Detection Tests")
class InterviewSchedulingAvailabilityAndConflictDetectionTest {

    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private InterviewAssignmentRepository interviewAssignmentRepository;
    @Mock
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CalendarAvailabilityService calendarAvailabilityService;
    @Mock
    private UserWorkingHoursRepository userWorkingHoursRepository;
    @Mock
    private UserAvailabilityExceptionRepository userAvailabilityExceptionRepository;

    private InterviewTimezoneService timezoneService;
    private InterviewConflictDetectionService conflictDetectionService;
    private InterviewSchedulingServiceImpl schedulingService;

    private final Long COMPANY_ID = 100L;
    private final Long OTHER_COMPANY_ID = 200L;
    private final String ACTOR_EMAIL = "recruiter@acme.com";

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
                userAvailabilityExceptionRepository
        );
    }

    @Nested
    @DisplayName("1. Time-Zone Conversion and Daylight Saving Time (DST) Tests")
    class TimezoneAndDstTests {

        @Test
        @DisplayName("validateAndGetZoneId: accepts valid IANA zones and rejects invalid ones")
        void validateTimezone_SuccessAndFailure() {
            assertThat(timezoneService.validateAndGetZoneId("UTC")).isEqualTo(ZoneId.of("UTC"));
            assertThat(timezoneService.validateAndGetZoneId("America/New_York")).isEqualTo(ZoneId.of("America/New_York"));
            assertThat(timezoneService.validateAndGetZoneId("Asia/Kolkata")).isEqualTo(ZoneId.of("Asia/Kolkata"));

            assertThatThrownBy(() -> timezoneService.validateAndGetZoneId("Invalid/Timezone"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid or unsupported IANA time zone identifier");

            assertThatThrownBy(() -> timezoneService.validateAndGetZoneId(""))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Time zone identifier is required");
        }

        @Test
        @DisplayName("toUtcInstant: correctly converts localized client time to UTC")
        void toUtcInstant_ConvertsCorrectly() {
            // 2026-11-05 10:00:00 EST (UTC-5) -> 2026-11-05 15:00:00 UTC
            LocalDateTime local = LocalDateTime.of(2026, 11, 5, 10, 0, 0);
            LocalDateTime utc = timezoneService.toUtcInstant(local, "America/New_York");
            assertThat(utc).isEqualTo(LocalDateTime.of(2026, 11, 5, 15, 0, 0));
        }

        @Test
        @DisplayName("fromUtcToLocal: converts canonical UTC to target local time")
        void fromUtcToLocal_ConvertsCorrectly() {
            // 2026-11-05 15:00:00 UTC -> 2026-11-05 20:30:00 IST (UTC+5:30)
            LocalDateTime utc = LocalDateTime.of(2026, 11, 5, 15, 0, 0);
            LocalDateTime ist = timezoneService.fromUtcToLocal(utc, "Asia/Kolkata");
            assertThat(ist).isEqualTo(LocalDateTime.of(2026, 11, 5, 20, 30, 0));
        }

        @Test
        @DisplayName("toUtcInstant: handles DST forward transition (gap / non-existent time) safely")
        void toUtcInstant_HandlesDstForwardGap() {
            // America/New_York spring forward: 2026-03-08 02:30 does not exist (jumps 02:00 -> 03:00)
            LocalDateTime springGap = LocalDateTime.of(2026, 3, 8, 2, 30, 0);
            LocalDateTime utc = timezoneService.toUtcInstant(springGap, "America/New_York");
            assertThat(utc).isNotNull();
            // Automatically adjusted to 03:00 EDT (UTC-4) -> 07:00 UTC
            assertThat(utc).isEqualTo(LocalDateTime.of(2026, 3, 8, 7, 0, 0));
        }

        @Test
        @DisplayName("toUtcInstant: handles DST backward transition (overlap / ambiguous time) predictably")
        void toUtcInstant_HandlesDstBackwardOverlap() {
            // America/New_York fall back: 2026-11-01 01:30 repeats twice
            LocalDateTime fallOverlap = LocalDateTime.of(2026, 11, 1, 1, 30, 0);
            LocalDateTime utc = timezoneService.toUtcInstant(fallOverlap, "America/New_York");
            assertThat(utc).isNotNull();
            // Chooses earlier daylight offset (EDT, UTC-4) -> 05:30 UTC
            assertThat(utc).isEqualTo(LocalDateTime.of(2026, 11, 1, 5, 30, 0));
        }
    }

    @Nested
    @DisplayName("2. Conflict Detection & Double-Booking Prevention Tests")
    class ConflictDetectionTests {

        @Test
        @DisplayName("detectConflicts: detects overlapping interview for primary interviewer using half-open rule")
        void detectConflicts_PrimaryInterviewerOverlap() {
            LocalDateTime start = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
            Interview existing = Interview.builder()
                    .id(201L)
                    .scheduledAt(start)
                    .durationMinutes(60) // 14:00 - 15:00
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(88L), anyCollection()))
                    .thenReturn(List.of(existing));

            // Propose 14:30 - 15:30 (overlaps 14:00 - 15:00)
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 10, 14, 30, 0);
            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, null, List.of(88L), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflictCount()).isEqualTo(1);
            assertThat(response.getConflicts().get(0).getCategory()).isEqualTo("INTERVIEW_OVERLAP");
            assertThat(response.getConflicts().get(0).getParticipantRole()).isEqualTo("INTERVIEWER");
        }

        @Test
        @DisplayName("detectConflicts: back-to-back interviews do NOT conflict")
        void detectConflicts_BackToBack_NoConflict() {
            LocalDateTime start = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
            Interview existing = Interview.builder()
                    .id(201L)
                    .scheduledAt(start)
                    .durationMinutes(60) // 14:00 - 15:00
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(88L), anyCollection()))
                    .thenReturn(List.of(existing));

            // Propose 15:00 - 16:00 (exact adjacent boundary)
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 10, 15, 0, 0);
            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, null, List.of(88L), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isFalse();
            assertThat(response.getConflictCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("detectConflicts: checks all assigned panel members from InterviewAssignment")
        void detectConflicts_PanelInterviewerOverlap() {
            Interview interview = Interview.builder().id(500L).build();
            User panelist = User.builder().id(99L).build();
            InterviewAssignment assign = InterviewAssignment.builder()
                    .interview(interview)
                    .interviewer(panelist)
                    .status(AssignmentStatus.ASSIGNED)
                    .build();

            when(interviewRepository.findById(500L)).thenReturn(Optional.of(interview));
            when(interviewAssignmentRepository.findByInterviewId(500L)).thenReturn(List.of(assign));

            Interview existingPanelistBooking = Interview.builder()
                    .id(202L)
                    .scheduledAt(LocalDateTime.of(2026, 11, 10, 10, 0, 0))
                    .durationMinutes(60) // 10:00 - 11:00
                    .status(InterviewStatus.RESCHEDULED)
                    .build();

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(99L), anyCollection()))
                    .thenReturn(List.of(existingPanelistBooking));

            // Propose 10:15 - 11:15 for interview 500
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 10, 10, 15, 0);
            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, 500L, null, null, proposed, 60, null
            );

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflicts().get(0).getParticipantId()).isEqualTo(99L);
        }

        @Test
        @DisplayName("detectConflicts: detects candidate conflict on overlapping interview")
        void detectConflicts_CandidateConflict() {
            User candidate = User.builder().id(77L).build();
            JobApplication app = JobApplication.builder().id(300L).user(candidate).build();
            when(jobApplicationRepository.findById(300L)).thenReturn(Optional.of(app));

            Interview existingCandidateInterview = Interview.builder()
                    .id(105L)
                    .scheduledAt(LocalDateTime.of(2026, 11, 10, 13, 0, 0))
                    .durationMinutes(45) // 13:00 - 13:45
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findByApplicationUserIdAndStatusIn(eq(77L), anyCollection()))
                    .thenReturn(List.of(existingCandidateInterview));

            // Propose 13:30 - 14:30
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 10, 13, 30, 0);
            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, 300L, List.of(), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflicts().get(0).getCategory()).isEqualTo("CANDIDATE_CONFLICT");
            assertThat(response.getConflicts().get(0).getParticipantRole()).isEqualTo("CANDIDATE");
        }

        @Test
        @DisplayName("detectConflicts: cancelled and completed interviews do NOT conflict")
        void detectConflicts_CancelledCompleted_DoNotConflict() {
            // findByInterviewerIdAndStatusIn only queries SCHEDULED, RESCHEDULED
            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(88L), anyCollection()))
                    .thenReturn(Collections.emptyList());

            LocalDateTime proposed = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, null, List.of(88L), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isFalse();
        }

        @Test
        @DisplayName("detectConflicts: detects when interview is outside interviewer working hours")
        void detectConflicts_OutsideWorkingHours() {
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 9, 7, 0, 0); // Monday 07:00 AM
            UserWorkingHours wh = UserWorkingHours.builder()
                    .dayOfWeek(DayOfWeek.MONDAY)
                    .startTime(LocalTime.of(9, 0))
                    .endTime(LocalTime.of(17, 0))
                    .isActive(true)
                    .build();

            when(userWorkingHoursRepository.findByUserIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(88L, DayOfWeek.MONDAY))
                    .thenReturn(List.of(wh));

            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, null, List.of(88L), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflicts().get(0).getCategory()).isEqualTo("OUTSIDE_WORKING_HOURS");
        }

        @Test
        @DisplayName("detectConflicts: detects interviewer date-specific unavailable exception")
        void detectConflicts_UnavailableException() {
            LocalDateTime proposed = LocalDateTime.of(2026, 11, 12, 14, 0, 0);
            UserAvailabilityException ex = UserAvailabilityException.builder()
                    .exceptionDate(LocalDate.of(2026, 11, 12))
                    .isAvailable(false)
                    .isAllDay(true)
                    .reason("Doctor Appointment")
                    .build();

            when(userAvailabilityExceptionRepository.findByUserIdAndExceptionDateOrderByStartTimeAsc(88L, LocalDate.of(2026, 11, 12)))
                    .thenReturn(List.of(ex));

            InterviewConflictCheckResponse response = conflictDetectionService.detectConflicts(
                    COMPANY_ID, null, null, List.of(88L), proposed, 60, null
            );

            assertThat(response.isHasConflict()).isTrue();
            assertThat(response.getConflicts().get(0).getCategory()).isEqualTo("UNAVAILABLE_EXCEPTION");
        }
    }

    @Nested
    @DisplayName("3. Scheduling Lifecycle, Safe Rescheduling & Cancellation Tests")
    class SchedulingLifecycleTests {

        @Test
        @DisplayName("scheduleInterview: successfully schedules interview and records status history")
        void scheduleInterview_Success() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            Interview interview = Interview.builder()
                    .id(10L)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .durationMinutes(60)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));
            when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.of(2026, 11, 20, 14, 0, 0))
                    .timezone("America/New_York")
                    .durationMinutes(60)
                    .meetingPlatform("Google Meet")
                    .meetingLink("https://meet.google.com/test-meet")
                    .build();

            InterviewResponse resp = schedulingService.scheduleInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL);

            assertThat(resp).isNotNull();
            assertThat(interview.getTimezone()).isEqualTo("America/New_York");
            // 14:00 EST -> 19:00 UTC
            assertThat(interview.getScheduledAt()).isEqualTo(LocalDateTime.of(2026, 11, 20, 19, 0, 0));
            verify(interviewStatusHistoryRepository, times(1)).save(any(InterviewStatusHistory.class));
        }

        @Test
        @DisplayName("scheduleInterview: rejects terminal candidate application")
        void scheduleInterview_Fails_TerminalApplication() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            JobApplication app = JobApplication.builder().status(ApplicationStatus.REJECTED).build();
            Interview interview = Interview.builder().id(10L).companyId(COMPANY_ID).application(app).build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.of(2026, 11, 20, 14, 0, 0))
                    .build();

            assertThatThrownBy(() -> schedulingService.scheduleInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL))
                    .isInstanceOf(ApplicationNotInInterviewStageException.class)
                    .hasMessageContaining("application is in terminal state REJECTED");
        }

        @Test
        @DisplayName("rescheduleInterview: successfully reschedules and excludes itself from conflict check")
        void rescheduleInterview_Success() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            Interview interview = Interview.builder()
                    .id(10L)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(LocalDateTime.of(2026, 11, 15, 14, 0, 0))
                    .durationMinutes(60)
                    .timezone("UTC")
                    .build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));
            when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

            InterviewRescheduleRequest req = InterviewRescheduleRequest.builder()
                    .scheduledAt(LocalDateTime.of(2026, 11, 16, 10, 0, 0))
                    .durationMinutes(45)
                    .timezone("UTC")
                    .reason("Interviewer conflict with sprint demo")
                    .build();

            InterviewResponse resp = schedulingService.rescheduleInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL);

            assertThat(resp).isNotNull();
            assertThat(interview.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);
            assertThat(interview.getScheduledAt()).isEqualTo(LocalDateTime.of(2026, 11, 16, 10, 0, 0));
            assertThat(interview.getDurationMinutes()).isEqualTo(45);
            verify(interviewStatusHistoryRepository, times(1)).save(any(InterviewStatusHistory.class));
        }

        @Test
        @DisplayName("rescheduleInterview: preserves original booking intact when conflict check fails")
        void rescheduleInterview_ConflictPreservesOriginal() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            LocalDateTime originalTime = LocalDateTime.of(2026, 11, 15, 14, 0, 0);
            User interviewer = User.builder().id(88L).build();
            Interview interview = Interview.builder()
                    .id(10L)
                    .companyId(COMPANY_ID)
                    .interviewer(interviewer)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(originalTime)
                    .durationMinutes(60)
                    .timezone("UTC")
                    .build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));

            // Another interview exists at proposed time 2026-11-16 10:00
            Interview otherInterview = Interview.builder()
                    .id(999L)
                    .scheduledAt(LocalDateTime.of(2026, 11, 16, 10, 0, 0))
                    .durationMinutes(60)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findByInterviewerIdAndStatusIn(eq(88L), anyCollection()))
                    .thenReturn(List.of(otherInterview));

            InterviewRescheduleRequest req = InterviewRescheduleRequest.builder()
                    .scheduledAt(LocalDateTime.of(2026, 11, 16, 10, 15, 0))
                    .durationMinutes(60)
                    .timezone("UTC")
                    .reason("Attempted reschedule")
                    .build();

            assertThatThrownBy(() -> schedulingService.rescheduleInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL))
                    .isInstanceOf(InterviewScheduleConflictException.class);

            // Verify original booking is completely intact
            assertThat(interview.getScheduledAt()).isEqualTo(originalTime);
            assertThat(interview.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
            verify(interviewRepository, never()).save(any());
        }

        @Test
        @DisplayName("cancelInterview: sets status to CANCELLED, records reason and releases slot")
        void cancelInterview_Success() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            Interview interview = Interview.builder()
                    .id(10L)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));
            when(interviewRepository.save(any(Interview.class))).thenAnswer(inv -> inv.getArgument(0));

            CancelInterviewRequest req = CancelInterviewRequest.builder()
                    .reason("Candidate accepted another offer")
                    .build();

            InterviewResponse resp = schedulingService.cancelInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL);

            assertThat(resp).isNotNull();
            assertThat(interview.getStatus()).isEqualTo(InterviewStatus.CANCELLED);
            assertThat(interview.getCancellationReason()).isEqualTo("Candidate accepted another offer");
            verify(interviewStatusHistoryRepository, times(1)).save(any(InterviewStatusHistory.class));
        }

        @Test
        @DisplayName("cancelInterview: fails if interview is already cancelled or completed")
        void cancelInterview_Fails_AlreadyCancelled() {
            User actor = User.builder().id(1L).email(ACTOR_EMAIL).build();
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(actor));

            Interview interview = Interview.builder()
                    .id(10L)
                    .companyId(COMPANY_ID)
                    .status(InterviewStatus.CANCELLED)
                    .build();

            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.of(interview));
            when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));

            CancelInterviewRequest req = CancelInterviewRequest.builder().reason("Repeat").build();

            assertThatThrownBy(() -> schedulingService.cancelInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL))
                    .isInstanceOf(InvalidInterviewStatusTransitionException.class)
                    .hasMessageContaining("Cannot cancel an interview that is already CANCELLED");
        }
    }

    @Nested
    @DisplayName("4. Authorization & Multi-Tenant Isolation Tests")
    class AuthorizationAndTenantTests {

        @Test
        @DisplayName("scheduleInterview: denies cross-tenant interview scheduling")
        void scheduleInterview_Fails_CrossTenant() {
            when(userRepository.findByEmail(ACTOR_EMAIL)).thenReturn(Optional.of(User.builder().build()));
            when(interviewRepository.findByIdAndCompanyId(10L, COMPANY_ID)).thenReturn(Optional.empty());

            ScheduleInterviewRequest req = ScheduleInterviewRequest.builder()
                    .scheduledAt(LocalDateTime.of(2026, 11, 20, 14, 0, 0))
                    .build();

            assertThatThrownBy(() -> schedulingService.scheduleInterview(COMPANY_ID, 10L, req, ACTOR_EMAIL))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Interview not found");
        }

        @Test
        @DisplayName("getCandidateSchedule: candidate can view own interview without confidential notes")
        void getCandidateSchedule_Success() {
            User candidate = User.builder().id(77L).name("Jane Candidate").email("jane@email.com").timezone("America/Chicago").build();
            JobApplication app = JobApplication.builder().id(300L).user(candidate).jobTitle("Backend Engineer").build();

            Interview interview = Interview.builder()
                    .id(50L)
                    .application(app)
                    .companyId(COMPANY_ID)
                    .scheduledAt(LocalDateTime.of(2026, 11, 15, 18, 0, 0)) // 18:00 UTC
                    .durationMinutes(60)
                    .timezone("UTC")
                    .notes("Confidential internal recruiter salary notes")
                    .round(InterviewRound.TECHNICAL)
                    .status(InterviewStatus.SCHEDULED)
                    .build();

            when(interviewRepository.findById(50L)).thenReturn(Optional.of(interview));

            InterviewScheduleDetailDto detail = schedulingService.getCandidateSchedule(77L, 50L, "America/Chicago");

            assertThat(detail).isNotNull();
            assertThat(detail.getCandidateName()).isEqualTo("Jane Candidate");
            assertThat(detail.getJobTitle()).isEqualTo("Backend Engineer");
            assertThat(detail.getNotes()).isNull(); // Privacy safe: notes withheld from candidate!
            assertThat(detail.getLocalTimeCandidate()).contains("America/Chicago");
        }

        @Test
        @DisplayName("getCandidateSchedule: denies access if candidate does not own the interview")
        void getCandidateSchedule_Fails_UnauthorizedCandidate() {
            User candidate = User.builder().id(77L).build();
            JobApplication app = JobApplication.builder().user(candidate).build();
            Interview interview = Interview.builder().id(50L).application(app).build();

            when(interviewRepository.findById(50L)).thenReturn(Optional.of(interview));

            assertThatThrownBy(() -> schedulingService.getCandidateSchedule(999L, 50L, "UTC"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("candidate does not own this interview schedule");
        }
    }
}
