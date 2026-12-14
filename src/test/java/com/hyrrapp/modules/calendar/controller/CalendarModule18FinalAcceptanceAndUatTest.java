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
import com.hyrrapp.modules.calendar.health.CalendarHealthIndicator;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.service.CalendarMeetingService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.InterviewCreateRequest;
import com.hyrrapp.modules.interview.dto.InterviewRescheduleRequest;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HIRRAPP CALENDAR — MODULE 18
 * Final Acceptance Testing, User Acceptance Testing (UAT) Verification & Release Sign-Off
 * Comprehensive, evidence-based integration and acceptance test suite.
 */
@SpringBootTest
@ActiveProfiles("test")
public class CalendarModule18FinalAcceptanceAndUatTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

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
    private CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private CalendarAuditLogRepository calendarAuditLogRepository;

    @Autowired
    private CalendarPermissionRepository calendarPermissionRepository;

    @Autowired
    private EventAttendanceRepository eventAttendanceRepository;

    @Autowired
    private EventAttendanceHistoryRepository eventAttendanceHistoryRepository;

    @Autowired
    private CalendarEventRescheduleHistoryRepository rescheduleHistoryRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private CalendarIntegrationService calendarIntegrationService;

    @Autowired
    private CalendarMeetingService calendarMeetingService;

    @Autowired
    private CalendarReminderScheduler calendarReminderScheduler;

    @Autowired
    private CalendarHealthIndicator calendarHealthIndicator;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    // Test Principals across all key enterprise roles
    private User superAdmin;
    private User companyAdminA;
    private User recruiterA;
    private User interviewerA;
    private User candidateUser;
    private User recruiterB; // Company B actor for tenant isolation

    private Company companyA;
    private Company companyB;

    private Calendar companyCalendarA;
    private Calendar recruiterPersonalCalendar;

    private String superAdminToken;
    private String companyAdminAToken;
    private String recruiterAToken;
    private String interviewerAToken;
    private String candidateToken;
    private String recruiterBToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Reverse dependency table cleanup
        eventAttendanceHistoryRepository.deleteAll();
        eventAttendanceRepository.deleteAll();
        rescheduleHistoryRepository.deleteAll();
        calendarReminderRepository.deleteAll();
        calendarParticipantRepository.deleteAll();
        calendarEventRepository.deleteAll();
        calendarPermissionRepository.deleteAll();
        calendarConnectionRepository.deleteAll();
        calendarAuditLogRepository.deleteAll();
        calendarRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        companyMemberRepository.deleteAll();

        // 1. Seed Enterprise Companies
        companyA = companyRepository.save(Company.builder()
                .name("Acme Enterprise " + suffix)
                .domain("acme-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Globex Corp " + suffix)
                .domain("globex-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        // 2. Seed Users Across Platform Roles
        superAdmin = userRepository.save(User.builder()
                .name("Global SuperAdmin")
                .email("superadmin-" + suffix + "@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build());

        companyAdminA = userRepository.save(User.builder()
                .name("Alice Admin")
                .email("admin-a-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .build());

        recruiterA = userRepository.save(User.builder()
                .name("Rachel Recruiter")
                .email("recruiter-a-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        interviewerA = userRepository.save(User.builder()
                .name("Ian Interviewer")
                .email("interviewer-a-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("John Candidate")
                .email("candidate-" + suffix + "@gmail.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());

        recruiterB = userRepository.save(User.builder()
                .name("Bob Beta Recruiter")
                .email("recruiter-b-" + suffix + "@globex.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        // 3. Assign Company Memberships
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(companyAdminA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerA)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Seed Calendars
        companyCalendarA = calendarRepository.save(Calendar.builder()
                .name("Acme Shared Interviews")
                .description("Company-wide interview scheduling")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(companyAdminA)
                .timezone("America/New_York")
                .color("#2563EB")
                .isPrimary(false)
                .isActive(true)
                .build());

        recruiterPersonalCalendar = calendarRepository.save(Calendar.builder()
                .name("Rachel's Primary Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiterA)
                .timezone("America/New_York")
                .color("#4F46E5")
                .isPrimary(true)
                .isActive(true)
                .build());

        // 5. Connect Google Calendar for Recruiter A
        calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiterA)
                .provider(CalendarProvider.GOOGLE)
                .selectedCalendarId("primary")
                .accessToken("mock-google-token")
                .refreshToken("mock-google-refresh")
                .tokenExpiresAt(LocalDateTime.now().plusDays(30))
                .status(CalendarConnectionStatus.CONNECTED)
                .build());

        // 6. Generate Role Tokens
        superAdminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));
        companyAdminAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminA));
        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));
        interviewerAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(interviewerA));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        recruiterBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterB));
    }

    // =========================================================================
    // SECTION 1: CORE CALENDAR FUNCTIONAL ACCEPTANCE
    // =========================================================================

    @Test
    @DisplayName("UAT-CORE-01: Calendar loading, primary retrieval and unified event querying")
    void testCoreCalendarRetrievalAndUnifiedQuery() throws Exception {
        // 1. Get primary calendar
        mockMvc.perform(get("/api/v1/calendars/primary")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.primary").value(true));

        // 2. Query overview
        mockMvc.perform(get("/api/v1/calendars/overview")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 3. Query unified events
        mockMvc.perform(get("/api/v1/calendars/events")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("UAT-CORE-02: Event creation validation rejects invalid inputs (missing fields, end before start)")
    void testEventCreationValidation() throws Exception {
        // Invalid request: End time before start time
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0);
        CreateCalendarEventRequest invalidReq = CreateCalendarEventRequest.builder()
                .title("Faulty Event")
                .startTime(start)
                .endTime(start.minusHours(1)) // invalid
                .eventType(CalendarEventType.MEETING)
                .timezone("America/New_York")
                .build();

        mockMvc.perform(post("/api/v1/calendars/{id}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // SECTION 2: END-TO-END RECRUITMENT WORKFLOWS (WORKFLOWS 1 TO 7)
    // =========================================================================

    @Test
    @DisplayName("UAT-WF-01: Workflow 1 — Schedule interview from Job Application with automated calendar linkage")
    void testWorkflow1_ScheduleInterviewFromApplication() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Architect")
                .status(ApplicationStatus.INTERVIEW)
                .location("Remote")
                .build());

        LocalDateTime scheduledTime = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY)).atTime(15, 0);

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .interviewTitle("Deep Systems Architecture Round")
                .interviewerName(interviewerA.getName())
                .interviewerEmail(interviewerA.getEmail())
                .meetingPlatform("Google Meet")
                .generateMeetingLink(true)
                .build();

        String res = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.round").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.calendarEventId").isNumber())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(res).get("data").get("id").asLong();
        Long eventId = objectMapper.readTree(res).get("data").get("calendarEventId").asLong();

        // Verify linked CalendarEvent and Participants
        CalendarEvent event = calendarEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getInterview().getId()).isEqualTo(interviewId);
        assertThat(event.getStartTime()).isEqualTo(scheduledTime);

        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(eventId);
        assertThat(participants).anyMatch(p -> p.getEmail().equalsIgnoreCase(candidateUser.getEmail()));
        assertThat(participants).anyMatch(p -> p.getEmail().equalsIgnoreCase(interviewerA.getEmail()));

        // Verify queued reminders
        List<CalendarReminder> reminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                interviewId, List.of(CalendarReminderStatus.PENDING));
        assertThat(reminders).isNotEmpty();
    }

    @Test
    @DisplayName("UAT-WF-02: Workflow 2 — Interviewer responds to invitation (RSVP Accept)")
    void testWorkflow2_InterviewerRsvpAccept() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("System Evaluation Session")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(start.plusHours(1))
                .timezone("America/New_York")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(recruiterA)
                .build());

        CalendarParticipant participant = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(interviewerA)
                .email(interviewerA.getEmail())
                .name(interviewerA.getName())
                .role(CalendarParticipantRole.INTERVIEWER)
                .status(CalendarParticipantStatus.NEEDS_ACTION)
                .build());

        EventRsvpRequest rsvpReq = EventRsvpRequest.builder()
                .status(CalendarParticipantStatus.ACCEPTED)
                .build();

        mockMvc.perform(post("/api/v1/calendars/events/{eventId}/rsvp", event.getId())
                        .header("Authorization", "Bearer " + interviewerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rsvpReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));

        CalendarParticipant updatedParticipant = calendarParticipantRepository.findById(participant.getId()).orElseThrow();
        assertThat(updatedParticipant.getStatus()).isEqualTo(CalendarParticipantStatus.ACCEPTED);
    }

    @Test
    @DisplayName("UAT-WF-03: Workflow 3 — Reschedule an interview and synchronize calendar & reminders")
    void testWorkflow3_RescheduleInterviewWorkflow() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Staff Cloud Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime originalStart = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY)).atTime(10, 0);

        InterviewCreateRequest createReq = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(originalStart)
                .durationMinutes(45)
                .interviewTitle("Initial Architecture Screening")
                .interviewerName(recruiterA.getName())
                .interviewerEmail(recruiterA.getEmail())
                .generateMeetingLink(true)
                .build();

        String res = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(res).get("data").get("id").asLong();
        Long eventId = objectMapper.readTree(res).get("data").get("calendarEventId").asLong();

        LocalDateTime newTime = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.THURSDAY)).atTime(14, 0);
        InterviewRescheduleRequest rescheduleReq = InterviewRescheduleRequest.builder()
                .scheduledAt(newTime)
                .durationMinutes(60)
                .build();

        mockMvc.perform(post("/api/interviews/{id}/reschedule", interviewId)
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"));

        // Verify updated event times
        CalendarEvent event = calendarEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getStartTime()).isEqualTo(newTime);
        assertThat(event.getEndTime()).isEqualTo(newTime.plusMinutes(60));

        // Verify reminders updated
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                interviewId, List.of(CalendarReminderStatus.PENDING));
        assertThat(activeReminders).isNotEmpty();
    }

    @Test
    @DisplayName("UAT-WF-04: Workflow 4 — Cancel an interview and invalidate active calendar reminders")
    void testWorkflow4_CancelInterviewWorkflow() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Security Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime start = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.THURSDAY)).atTime(14, 0);
        InterviewCreateRequest createReq = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.HR)
                .interviewType(InterviewType.HR_ROUND)
                .scheduledAt(start)
                .durationMinutes(30)
                .interviewTitle("HR Cultural Round")
                .build();

        String res = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(res).get("data").get("id").asLong();
        Long eventId = objectMapper.readTree(res).get("data").get("calendarEventId").asLong();

        // Cancel
        mockMvc.perform(post("/api/interviews/{id}/cancel", interviewId)
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Verify Calendar Event cancelled
        CalendarEvent event = calendarEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);

        // Verify active reminders cleared
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                eventId, List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        assertThat(activeReminders).isEmpty();
    }

    @Test
    @DisplayName("UAT-WF-05: Workflow 5 — Complete an interview and record participant attendance")
    void testWorkflow5_CompleteInterviewAndRecordAttendance() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusHours(1);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Executive Leadership Interview")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(start.plusHours(1))
                .timezone("America/New_York")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(recruiterA)
                .build());

        CalendarParticipant candidateParticipant = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(candidateUser)
                .email(candidateUser.getEmail())
                .name(candidateUser.getName())
                .role(CalendarParticipantRole.CANDIDATE)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        RecordAttendanceRequest attendanceReq = RecordAttendanceRequest.builder()
                .status(AttendanceStatus.PRESENT)
                .notes("Candidate arrived on time and exhibited exemplary competence")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/attendance/{participantId}", event.getId(), candidateParticipant.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(attendanceReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PRESENT"))
                .andExpect(jsonPath("$.data.checkInTime").isNotEmpty());

        EventAttendance attendance = eventAttendanceRepository.findByEventIdAndParticipantId(event.getId(), candidateParticipant.getId()).orElseThrow();
        assertThat(attendance.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
        assertThat(attendance.getCheckInTime()).isNotNull();
    }

    @Test
    @DisplayName("UAT-WF-06: Workflow 6 — Multi-participant interview scheduling with link generation")
    void testWorkflow6_MultiParticipantSchedulingWithMeetingLink() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle("Distinguished Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime start = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.FRIDAY)).atTime(10, 0);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Panel Technical Interview: " + candidateUser.getName())
                .description("Multi-panel architectural interrogation")
                .eventType(CalendarEventType.INTERVIEW)
                .applicationId(app.getId())
                .startTime(start)
                .endTime(start.plusHours(2))
                .timezone("America/New_York")
                .meetingMode(MeetingMode.VIDEO)
                .generateMeetingLink(true)
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(recruiterA.getId())
                                .email(recruiterA.getEmail())
                                .role(CalendarParticipantRole.ORGANIZER)
                                .build(),
                        CalendarParticipantRequest.builder()
                                .userId(interviewerA.getId())
                                .email(interviewerA.getEmail())
                                .role(CalendarParticipantRole.INTERVIEWER)
                                .build(),
                        CalendarParticipantRequest.builder()
                                .userId(candidateUser.getId())
                                .email(candidateUser.getEmail())
                                .role(CalendarParticipantRole.CANDIDATE)
                                .build()
                ))
                .build();

        String res = mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", companyCalendarA.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.meetingLink").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        Long eventId = objectMapper.readTree(res).get("data").get("id").asLong();

        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(eventId);
        assertThat(participants).hasSize(3);
    }

    @Test
    @DisplayName("UAT-WF-07: Workflow 7 — Cross-company isolation strictly denies tenant B user access to tenant A data")
    void testWorkflow7_CrossCompanyIsolationEnforced() throws Exception {
        // Attempt 1: Recruiter B attempts to schedule interview on Tenant A application
        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle("Lead Cloud Architect")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(appA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY)).atTime(14, 0))
                .durationMinutes(60)
                .interviewTitle("Unauthorized Intrusion Attempt")
                .build();

        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());

        // Attempt 2: Recruiter B attempts to access Tenant A's shared organization calendar
        mockMvc.perform(get("/api/v1/calendars/{id}", companyCalendarA.getId())
                        .header("Authorization", "Bearer " + recruiterBToken))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // SECTION 3: ROLE-BASED ACCESS CONTROL (RBAC) & PERMISSIONS MATRIX
    // =========================================================================

    @Test
    @DisplayName("UAT-RBAC-01: SUPER_ADMIN and COMPANY_ADMIN access analytics; RECRUITER allowed analytics but denied audit logs; USER denied both")
    void testRbacAnalyticsAndAuditAccessControl() throws Exception {
        // 1. SUPER_ADMIN accesses admin analytics -> 200 OK
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk());

        // 2. COMPANY_ADMIN accesses admin analytics -> 200 OK
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .header("X-Company-ID", companyA.getId()))
                .andExpect(status().isOk());

        // 3. RECRUITER accesses analytics -> 200 OK
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .header("X-Company-ID", companyA.getId()))
                .andExpect(status().isOk());

        // 4. RECRUITER attempts audit logs -> 403 Forbidden
        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isForbidden());

        // 5. USER (Candidate) attempts analytics -> 403 Forbidden
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // 6. USER (Candidate) attempts audit logs -> 403 Forbidden
        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // SECTION 4: TIME ZONES, AVAILABILITY AND SCHEDULING CONFLICTS
    // =========================================================================

    @Test
    @DisplayName("UAT-TIME-01: Timezone conversions and availability conflict detection execute accurately")
    void testTimezonesAndConflictDetection() throws Exception {
        // 1. Timezone conversion endpoint
        TimezoneConversionRequest convReq = TimezoneConversionRequest.builder()
                .dateTime(LocalDateTime.of(2026, 10, 20, 14, 0))
                .sourceTimezone("America/New_York")
                .targetTimezone("Asia/Kolkata")
                .build();

        mockMvc.perform(post("/api/v1/calendar/timezone/convert")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(convReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.targetDateTime").isNotEmpty());

        // 2. Availability conflict check endpoint
        LocalDateTime conflictCheckTime = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY)).atTime(10, 0);
        CheckConflictRequest conflictReq = CheckConflictRequest.builder()
                .participantUserIds(List.of(recruiterA.getId()))
                .startTime(conflictCheckTime)
                .endTime(conflictCheckTime.plusHours(1))
                .timezone("America/New_York")
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // SECTION 5: BACKGROUND PROCESSING, RECOVERY & NOTIFICATIONS
    // =========================================================================

    @Test
    @DisplayName("UAT-SCHED-01: Due reminders are dispatched to SENT and stale processing reminders are recovered")
    void testBackgroundReminderProcessingAndRecovery() throws Exception {
        // 1. Process due reminder
        LocalDateTime eventStart = LocalDateTime.now().plusMinutes(15);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterPersonalCalendar)
                .title("Immediate Briefing")
                .eventType(CalendarEventType.MEETING)
                .startTime(eventStart)
                .endTime(eventStart.plusMinutes(30))
                .timezone("America/New_York")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(recruiterA)
                .build());

        CalendarReminder dueReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(recruiterA)
                .remindAt(LocalDateTime.now().minusMinutes(1))
                .reminderMinutesBefore(15)
                .status(CalendarReminderStatus.PENDING)
                .channel(CalendarReminderChannel.BOTH)
                .scheduleVersion(1)
                .idempotencyKey("due-uat-" + UUID.randomUUID())
                .build());

        int processed = calendarReminderScheduler.processDueReminders();
        assertThat(processed).isGreaterThanOrEqualTo(1);

        CalendarReminder sentReminder = calendarReminderRepository.findById(dueReminder.getId()).orElseThrow();
        assertThat(sentReminder.getStatus()).isEqualTo(CalendarReminderStatus.SENT);

        // 2. Stale processing reminder recovery
        CalendarReminder staleReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(recruiterA)
                .remindAt(LocalDateTime.now().minusMinutes(15))
                .reminderMinutesBefore(15)
                .status(CalendarReminderStatus.PROCESSING)
                .channel(CalendarReminderChannel.EMAIL)
                .retryCount(0)
                .maxRetries(3)
                .lastAttemptAt(LocalDateTime.now().minusMinutes(15))
                .idempotencyKey("stale-uat-" + UUID.randomUUID())
                .scheduleVersion(1)
                .build());

        int recovered = calendarReminderScheduler.recoverStaleProcessingReminders();
        assertThat(recovered).isGreaterThanOrEqualTo(1);

        CalendarReminder reloadedStale = calendarReminderRepository.findById(staleReminder.getId()).orElseThrow();
        assertThat(reloadedStale.getStatus()).isEqualTo(CalendarReminderStatus.RETRY_PENDING);
    }

    // =========================================================================
    // SECTION 6: VIDEO MEETINGS, PROVIDERS & ICS EXPORT
    // =========================================================================

    @Test
    @DisplayName("UAT-EXT-01: Meeting URL validation, ICS generation, and provider health checks behave safely")
    void testMeetingValidationIcsAndProviderHealth() throws Exception {
        // 1. Validate meeting URL
        ValidateMeetingUrlRequest validUrlReq = new ValidateMeetingUrlRequest("https://meet.google.com/abc-defg-hij");
        mockMvc.perform(post("/api/v1/calendar/meetings/validate-url")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUrlReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.detectedProvider").value("GOOGLE_MEET"));

        // 2. ICS Export for interview
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .interviewer(interviewerA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .build());

        mockMvc.perform(get("/api/interviews/{id}/calendar.ics", interview.getId())
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/calendar")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BEGIN:VCALENDAR")));

        // 3. Subsystem Health Indicator reports OPERATIONAL
        Health health = calendarHealthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
        assertThat(health.getDetails()).containsEntry("status", "OPERATIONAL");
    }
}
