package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarReschedulingCancellationAttendanceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarEventRescheduleHistoryRepository rescheduleHistoryRepository;

    @Autowired
    private EventAttendanceRepository eventAttendanceRepository;

    @Autowired
    private EventAttendanceHistoryRepository eventAttendanceHistoryRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User organizerUser;
    private User candidateUser;
    private User interviewerUser;
    private User externalCompanyUser;
    private Calendar companyCalendar;
    private CalendarEvent event;
    private CalendarParticipant organizerPart;
    private CalendarParticipant candidatePart;
    private CalendarParticipant interviewerPart;
    private Interview linkedInterview;
    private String organizerToken;
    private String candidateToken;
    private String externalToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        // 1. Create Companies
        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp A")
                .domain("acme-a.com")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Corp B")
                .domain("beta-b.com")
                .build());

        // 2. Create Users
        organizerUser = userRepository.save(User.builder()
                .name("Alice Recruiter")
                .email("alice.recruiter@acme-a.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Bob Candidate")
                .email("bob.candidate@gmail.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .build());

        interviewerUser = userRepository.save(User.builder()
                .name("Ian Interviewer")
                .email("ian.interviewer@acme-a.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .build());

        externalCompanyUser = userRepository.save(User.builder()
                .name("Eve External")
                .email("eve.external@beta-b.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .build());

        // 3. Associate Memberships
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(organizerUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(externalCompanyUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Create Calendar
        companyCalendar = calendarRepository.save(Calendar.builder()
                .name("Engineering Interviews")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(organizerUser)
                .timezone("UTC")
                .color("#4F46E5")
                .isActive(true)
                .build());

        // 5. Create Job Application & Interview
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyName(companyA.getName())
                .jobTitle("Principal Backend Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        linkedInterview = interviewRepository.save(Interview.builder()
                .application(application)
                .interviewer(interviewerUser)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().minusHours(1))
                .durationMinutes(60)
                .meetingLink("https://meet.hyrrapp.com/tech-1")
                .build());

        // 6. Create Calendar Event starting 1 hour ago (for realistic attendance testing)
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        LocalDateTime end = start.plusHours(1);

        event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendar)
                .title("Tech Round 1: Bob Candidate")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(organizerUser)
                .interview(linkedInterview)
                .rescheduledCount(0)
                .build());

        // 7. Add Participants
        organizerPart = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(organizerUser)
                .email(organizerUser.getEmail())
                .name(organizerUser.getName())
                .role(CalendarParticipantRole.ORGANIZER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        candidatePart = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(candidateUser)
                .email(candidateUser.getEmail())
                .name(candidateUser.getName())
                .role(CalendarParticipantRole.ATTENDEE)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        interviewerPart = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(interviewerUser)
                .email(interviewerUser.getEmail())
                .name(interviewerUser.getName())
                .role(CalendarParticipantRole.INTERVIEWER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        event.getParticipants().addAll(List.of(organizerPart, candidatePart, interviewerPart));
        event = calendarEventRepository.save(event);
        entityManager.flush();
        entityManager.clear();

        // 8. Generate JWTs
        organizerToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(organizerUser));
        candidateToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        externalToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(externalCompanyUser));
    }

    // =========================================================================
    // RESCHEDULING TESTS
    // =========================================================================

    @Test
    @DisplayName("Should successfully reschedule an event, update interview, and record reschedule history")
    void testRescheduleEvent_Success() throws Exception {
        LocalDateTime newStart = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY)).atTime(14, 0);
        LocalDateTime newEnd = newStart.plusHours(1);

        CalendarEvent freshEvent = calendarEventRepository.findById(event.getId()).orElseThrow();

        RescheduleCalendarEventRequest request = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .timezone("UTC")
                .reason("Candidate requested afternoon slot due to exam")
                .version(freshEvent.getVersion())
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.rescheduledCount").value(1))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));

        // Verify Calendar Event
        CalendarEvent updatedEvent = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(updatedEvent.getStartTime()).isEqualTo(newStart);
        assertThat(updatedEvent.getEndTime()).isEqualTo(newEnd);
        assertThat(updatedEvent.getRescheduledCount()).isEqualTo(1);

        // Verify Reschedule History
        List<CalendarEventRescheduleHistory> historyList = rescheduleHistoryRepository.findByEventIdOrderByCreatedAtDesc(event.getId());
        assertThat(historyList).hasSize(1);
        CalendarEventRescheduleHistory hist = historyList.get(0);
        assertThat(hist.getReason()).isEqualTo("Candidate requested afternoon slot due to exam");
        assertThat(hist.getRescheduledBy().getId()).isEqualTo(organizerUser.getId());
        assertThat(hist.getNewStartTime()).isEqualTo(newStart);

        // Verify linked Interview synchronization
        Interview updatedInterview = interviewRepository.findById(linkedInterview.getId()).orElseThrow();
        assertThat(updatedInterview.getScheduledAt()).isEqualTo(newStart);
        assertThat(updatedInterview.getStatus()).isEqualTo(InterviewStatus.RESCHEDULED);

        // Verify Interview status history
        assertThat(interviewStatusHistoryRepository.findAll()).isNotEmpty();
    }

    @Test
    @DisplayName("Should reject rescheduling when new end time is before new start time")
    void testRescheduleEvent_InvalidTimeRange() throws Exception {
        LocalDateTime newStart = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0);
        LocalDateTime newEnd = newStart.minusHours(1); // invalid end before start

        RescheduleCalendarEventRequest request = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .timezone("UTC")
                .reason("Invalid interval")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject rescheduling when an optimistic locking version mismatch occurs")
    void testRescheduleEvent_OptimisticLockingConflict() throws Exception {
        LocalDateTime newStart = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0);
        LocalDateTime newEnd = newStart.plusHours(1);

        RescheduleCalendarEventRequest request = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .timezone("UTC")
                .reason("Stale edit")
                .version(999L) // wrong version
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Should reject unauthorized user from rescheduling event")
    void testRescheduleEvent_Unauthorized() throws Exception {
        LocalDateTime newStart = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0);
        LocalDateTime newEnd = newStart.plusHours(1);

        RescheduleCalendarEventRequest request = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .reason("Unauthorized reschedule")
                .build();

        // Candidate (non-organizer/non-admin) should be unauthorized
        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        // External tenant should be unauthorized
        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", externalToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should retrieve reschedule history for an event")
    void testGetRescheduleHistory() throws Exception {
        // Pre-insert a history entry
        rescheduleHistoryRepository.save(CalendarEventRescheduleHistory.builder()
                .event(event)
                .interview(linkedInterview)
                .previousStartTime(event.getStartTime())
                .previousEndTime(event.getEndTime())
                .newStartTime(event.getStartTime().plusDays(1))
                .newEndTime(event.getEndTime().plusDays(1))
                .reason("Initial schedule adjustment")
                .rescheduledBy(organizerUser)
                .createdAt(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/v1/calendar-events/{eventId}/reschedule-history", event.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].reason").value("Initial schedule adjustment"))
                .andExpect(jsonPath("$.data[0].rescheduledByName").value(organizerUser.getName()));
    }

    // =========================================================================
    // CANCELLATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Should successfully cancel event and synchronize linked interview")
    void testCancelEvent_Success() throws Exception {
        CancelCalendarEventRequest request = CancelCalendarEventRequest.builder()
                .reason("Role put on hold by hiring manager")
                .scope("THIS_EVENT")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/cancel", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancellationReason").value("Role put on hold by hiring manager"));

        CalendarEvent cancelledEvent = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(cancelledEvent.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
        assertThat(cancelledEvent.getCancellationReason()).isEqualTo("Role put on hold by hiring manager");
        assertThat(cancelledEvent.getCancelledAt()).isNotNull();
        assertThat(cancelledEvent.getCancelledBy().getId()).isEqualTo(organizerUser.getId());

        Interview cancelledInterview = interviewRepository.findById(linkedInterview.getId()).orElseThrow();
        assertThat(cancelledInterview.getStatus()).isEqualTo(InterviewStatus.CANCELLED);

        // Job application must NOT be corrupted or closed
        JobApplication app = jobApplicationRepository.findById(linkedInterview.getApplication().getId()).orElseThrow();
        assertThat(app.getStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
    }

    @Test
    @DisplayName("Should reject repeated cancellation of an already cancelled event")
    void testCancelEvent_AlreadyCancelled() throws Exception {
        event.setStatus(CalendarEventStatus.CANCELLED);
        event.setCancellationReason("Already cancelled");
        calendarEventRepository.save(event);

        CancelCalendarEventRequest request = CancelCalendarEventRequest.builder()
                .reason("Trying to cancel again")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/cancel", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject cancellation of a completed event")
    void testCancelEvent_Completed() throws Exception {
        event.setStatus(CalendarEventStatus.COMPLETED);
        calendarEventRepository.save(event);

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/cancel", event.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should reject rescheduling of a cancelled event")
    void testRescheduleEvent_CancelledEvent() throws Exception {
        event.setStatus(CalendarEventStatus.CANCELLED);
        calendarEventRepository.save(event);

        RescheduleCalendarEventRequest request = RescheduleCalendarEventRequest.builder()
                .newStartTime(LocalDateTime.now().plusDays(1))
                .newEndTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .reason("Revive cancelled event")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // ATTENDANCE MANAGEMENT TESTS
    // =========================================================================

    @Test
    @DisplayName("Should retrieve and seed event attendance roster")
    void testGetEventAttendance() throws Exception {
        mockMvc.perform(get("/api/v1/calendar-events/{eventId}/attendance", event.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[?(@.email == 'bob.candidate@gmail.com')].status").value("PENDING"));

        List<EventAttendance> attendances = eventAttendanceRepository.findByEventIdOrderByEmailAsc(event.getId());
        assertThat(attendances).hasSize(3);
    }

    @Test
    @DisplayName("Should mark participant present and log check-in time and audit history")
    void testRecordAttendance_Present() throws Exception {
        RecordAttendanceRequest request = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.PRESENT)
                .notes("Arrived on time and fully prepared")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PRESENT"))
                .andExpect(jsonPath("$.data.checkInTime").isNotEmpty())
                .andExpect(jsonPath("$.data.notes").value("Arrived on time and fully prepared"));

        EventAttendance att = eventAttendanceRepository.findByEventIdAndParticipantId(event.getId(), candidatePart.getId()).orElseThrow();
        assertThat(att.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(att.getCheckInTime()).isNotNull();

        List<EventAttendanceHistory> history = eventAttendanceHistoryRepository.findByEventIdOrderByChangedAtDesc(event.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getNewStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    @DisplayName("Should mark candidate NO_SHOW and synchronize linked interview to NO_SHOW status")
    void testRecordAttendance_NoShow_SyncInterview() throws Exception {
        RecordAttendanceRequest request = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.NO_SHOW)
                .absenceReason("Candidate did not join Google Meet call after 20 minutes")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NO_SHOW"))
                .andExpect(jsonPath("$.data.absenceReason").value("Candidate did not join Google Meet call after 20 minutes"));

        // Interview should reflect NO_SHOW
        Interview iv = interviewRepository.findById(linkedInterview.getId()).orElseThrow();
        assertThat(iv.getStatus()).isEqualTo(InterviewStatus.NO_SHOW);
    }

    @Test
    @DisplayName("Should require correction reason when modifying already finalized attendance status")
    void testRecordAttendance_CorrectionReasonRequirement() throws Exception {
        // First mark present
        RecordAttendanceRequest firstReq = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.PRESENT)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstReq)))
                .andExpect(status().isOk());

        // Modifying from PRESENT to ABSENT without correction reason must fail
        RecordAttendanceRequest invalidCorrection = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.ABSENT)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidCorrection)))
                .andExpect(status().isBadRequest());

        // Modifying with correction reason must succeed
        RecordAttendanceRequest validCorrection = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.ABSENT)
                .correctionReason("Wrong participant was selected in error")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validCorrection)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ABSENT"));
    }

    @Test
    @DisplayName("Should support batch attendance recording")
    void testBatchRecordAttendance() throws Exception {
        BatchRecordAttendanceRequest batchReq = BatchRecordAttendanceRequest.builder()
                .records(List.of(
                        ParticipantAttendanceRecordDto.builder()
                                .participantId(organizerPart.getId())
                                .status(AttendanceStatus.PRESENT)
                                .notes("Organizer check-in")
                                .build(),
                        ParticipantAttendanceRecordDto.builder()
                                .participantId(candidatePart.getId())
                                .status(AttendanceStatus.PRESENT)
                                .notes("Candidate check-in")
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/batch", event.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(batchReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        assertThat(eventAttendanceRepository.findByEventIdAndParticipantId(event.getId(), organizerPart.getId()).get().getStatus())
                .isEqualTo(AttendanceStatus.PRESENT);
        assertThat(eventAttendanceRepository.findByEventIdAndParticipantId(event.getId(), candidatePart.getId()).get().getStatus())
                .isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    @DisplayName("Should retrieve attendance audit history for event")
    void testGetAttendanceHistory() throws Exception {
        // Record attendance to create history
        RecordAttendanceRequest req = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.PRESENT)
                .notes("History test")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidatePart.getId())
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/calendar-events/{eventId}/attendance/history", event.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].newStatus").value("PRESENT"))
                .andExpect(jsonPath("$.data[0].changedByName").value(organizerUser.getName()));
    }
}
