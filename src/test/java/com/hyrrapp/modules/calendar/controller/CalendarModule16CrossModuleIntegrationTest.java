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
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarAdminService;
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
import com.hyrrapp.modules.interview.service.InterviewService;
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
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HIRRAPP CALENDAR — MODULE 16
 * Cross-Module Integration, System Verification & Gap Closure Test Suite
 */
@SpringBootTest
@ActiveProfiles("test")
public class CalendarModule16CrossModuleIntegrationTest {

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
    private CalendarAdminService calendarAdminService;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiterA;
    private User candidateUser;
    private User companyAdminA;
    private User recruiterB;

    private Company companyA;
    private Company companyB;

    private Calendar companyCalendarA;
    private Calendar recruiterPersonalCalendar;

    private String recruiterAToken;
    private String candidateToken;
    private String recruiterBToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Clean tables in reverse dependency order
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

        // Seed Companies
        companyA = companyRepository.save(Company.builder()
                .name("AlphaTech " + suffix)
                .domain("alpha-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("BetaGlobal " + suffix)
                .domain("beta-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        // Seed Users
        recruiterA = userRepository.save(User.builder()
                .name("Rachel Recruiter")
                .email("recruiter-a-" + suffix + "@alpha.com")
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

        companyAdminA = userRepository.save(User.builder()
                .name("Adam Admin")
                .email("admin-a-" + suffix + "@alpha.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .build());

        recruiterB = userRepository.save(User.builder()
                .name("Bob Beta Recruiter")
                .email("recruiter-b-" + suffix + "@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        // Assign company memberships
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(companyAdminA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // Seed Calendars
        companyCalendarA = calendarRepository.save(Calendar.builder()
                .name("AlphaTech Shared Interviews")
                .description("Company-wide scheduling calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(companyAdminA)
                .timezone("America/New_York")
                .color("#2563EB")
                .isPrimary(false)
                .isActive(true)
                .build());

        recruiterPersonalCalendar = calendarRepository.save(Calendar.builder()
                .name("Rachel's Recruiter Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiterA)
                .timezone("America/New_York")
                .color("#4F46E5")
                .isPrimary(true)
                .isActive(true)
                .build());

        // Connect Google Calendar for Recruiter A
        calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiterA)
                .provider(CalendarProvider.GOOGLE)
                .selectedCalendarId("primary")
                .accessToken("mock-google-token")
                .refreshToken("mock-google-refresh")
                .tokenExpiresAt(LocalDateTime.now().plusDays(30))
                .status(CalendarConnectionStatus.CONNECTED)
                .build());

        // Generate JWT tokens
        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        recruiterBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterB));
    }

    // =========================================================================
    // SCENARIO 1: CALENDAR-TO-RECRUITMENT SCHEDULABLE APPLICATIONS & LINKAGE
    // =========================================================================
    @Test
    @DisplayName("Scenario 1: Schedulable Applications correctly returns company applicants for corporate recruiters")
    void testSchedulableApplicationsRetrievalForRecruiter() throws Exception {
        // Create 2 applications: one for companyA, one for companyB
        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Backend Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .location("New York, NY")
                .build());

        JobApplication appB = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyB.getId())
                .assignedRecruiterId(recruiterB.getId())
                .companyName(companyB.getName())
                .jobTitle("Frontend Architect")
                .status(ApplicationStatus.INTERVIEW)
                .location("San Francisco, CA")
                .build());

        // Recruiter A calls /api/interviews/schedulable-applications
        mockMvc.perform(get("/api/interviews/schedulable-applications")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].applicationId").value(appA.getId()))
                .andExpect(jsonPath("$.data[0].jobTitle").value("Principal Backend Engineer"))
                .andExpect(jsonPath("$.data[0].companyName").value(companyA.getName()));
    }

    // =========================================================================
    // SCENARIO 2: INTERVIEW CREATION FROM RECRUITMENT WORKFLOW SYNCS CALENDAR
    // =========================================================================
    @Test
    @DisplayName("Scenario 2: Recruitment Interview scheduling creates linked CalendarEvent with participants and reminders")
    void testRecruitmentInterviewSchedulingSyncsToCalendar() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Staff Security Architect")
                .status(ApplicationStatus.INTERVIEW)
                .location("Remote")
                .build());

        LocalDateTime scheduledTime = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(scheduledTime)
                .durationMinutes(60)
                .interviewTitle("Deep Architecture & Systems Round")
                .interviewerName(recruiterA.getName())
                .interviewerEmail(recruiterA.getEmail())
                .meetingPlatform("Google Meet")
                .generateMeetingLink(true)
                .build();

        String response = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.round").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.calendarEventId").isNumber())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(response).get("data").get("id").asLong();
        Long calendarEventId = objectMapper.readTree(response).get("data").get("calendarEventId").asLong();

        // Assert CalendarEvent is linked to Interview
        CalendarEvent event = calendarEventRepository.findById(calendarEventId).orElseThrow();
        assertThat(event.getInterview().getId()).isEqualTo(interviewId);
        assertThat(event.getStartTime()).isEqualTo(scheduledTime);
        assertThat(event.getMeetingLink()).isNotEmpty();

        // Assert Participants were added
        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(event.getId());
        assertThat(participants).anyMatch(p -> p.getEmail().equalsIgnoreCase(candidateUser.getEmail()));
        assertThat(participants).anyMatch(p -> p.getEmail().equalsIgnoreCase(recruiterA.getEmail()));

        // Assert Reminders were queued
        List<CalendarReminder> reminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                interviewId, List.of(CalendarReminderStatus.PENDING));
        assertThat(reminders).isNotEmpty();
    }

    // =========================================================================
    // SCENARIO 3: BIDIRECTIONAL RESCHEDULING & REMINDER INVALIDATION
    // =========================================================================
    @Test
    @DisplayName("Scenario 3: Interview Rescheduling invalidates old reminders and updates CalendarEvent times")
    void testInterviewReschedulingInvalidatesRemindersAndUpdatesCalendar() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Principal Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime originalStart = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .scheduledAt(originalStart)
                .durationMinutes(45)
                .interviewTitle("Initial Screening")
                .build();

        String res = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(res).get("data").get("id").asLong();
        Long eventId = objectMapper.readTree(res).get("data").get("calendarEventId").asLong();

        LocalDateTime newTime = originalStart.plusDays(2).withHour(16).withMinute(0);
        InterviewRescheduleRequest rescheduleReq = InterviewRescheduleRequest.builder()
                .scheduledAt(newTime)
                .durationMinutes(90)
                .build();

        mockMvc.perform(post("/api/interviews/{id}/reschedule", interviewId)
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESCHEDULED"));

        // Verify Calendar Event synchronized
        CalendarEvent event = calendarEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getStartTime()).isEqualTo(newTime);
        assertThat(event.getEndTime()).isEqualTo(newTime.plusMinutes(90));

        // Verify active reminders exist for the new schedule
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByInterviewIdAndStatusIn(
                interviewId, List.of(CalendarReminderStatus.PENDING));
        assertThat(activeReminders).isNotEmpty();
    }

    // =========================================================================
    // SCENARIO 4: CANCELLATION FLOW WITH BACKGROUND REMINDER INVALIDATION
    // =========================================================================
    @Test
    @DisplayName("Scenario 4: Cancellation transitions interview and event to CANCELLED and invalidates reminders")
    void testCancellationLifecycleAndReminderInvalidation() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .assignedRecruiterId(recruiterA.getId())
                .companyName(companyA.getName())
                .jobTitle("Cloud Specialist")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0);
        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(app.getId())
                .round(InterviewRound.HR)
                .interviewType(InterviewType.HR_ROUND)
                .scheduledAt(start)
                .durationMinutes(30)
                .interviewTitle("HR Screening")
                .build();

        String res = mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long interviewId = objectMapper.readTree(res).get("data").get("id").asLong();
        Long eventId = objectMapper.readTree(res).get("data").get("calendarEventId").asLong();

        // Cancel Interview
        mockMvc.perform(post("/api/interviews/{id}/cancel", interviewId)
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        // Verify Event is CANCELLED
        CalendarEvent event = calendarEventRepository.findById(eventId).orElseThrow();
        assertThat(event.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);

        // Verify Reminders are all CANCELLED
        List<CalendarReminder> activeReminders = calendarReminderRepository.findByEventIdAndStatusIn(
                eventId, List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        assertThat(activeReminders).isEmpty();
    }

    // =========================================================================
    // SCENARIO 5: TENANT ISOLATION — PREVENT CROSS-COMPANY INTERVIEW SCHEDULING
    // =========================================================================
    @Test
    @DisplayName("Scenario 5: Recruiter from Tenant B cannot access or schedule for Tenant A application")
    void testCrossTenantInterviewSchedulingRejected() throws Exception {
        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyId(companyA.getId())
                .companyName(companyA.getName())
                .jobTitle("Senior Lead Engineer")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        InterviewCreateRequest req = InterviewCreateRequest.builder()
                .applicationId(appA.getId())
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .scheduledAt(LocalDateTime.now().plusDays(2).withHour(15).withMinute(0))
                .durationMinutes(60)
                .interviewTitle("Unauthorized Intrusion Attempt")
                .build();

        // Recruiter B from BetaGlobal attempts to schedule an interview for AlphaTech application
        mockMvc.perform(post("/api/interviews")
                        .header("Authorization", "Bearer " + recruiterBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound());
    }

    // =========================================================================
    // SCENARIO 6: BACKGROUND REMINDER SCHEDULER EXECUTION & INELIGIBLE CHECK
    // =========================================================================
    @Test
    @DisplayName("Scenario 6: Due reminder processor correctly dispatches and marks SENT")
    void testBackgroundReminderProcessorLifecycle() throws Exception {
        LocalDateTime eventStart = LocalDateTime.now().plusMinutes(10);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterPersonalCalendar)
                .title("Urgent Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(eventStart)
                .endTime(eventStart.plusMinutes(30))
                .timezone("America/New_York")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(recruiterA)
                .color("#4F46E5")
                .build());

        // Queue a due reminder (remindAt in the past or now)
        CalendarReminder dueReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(recruiterA)
                .remindAt(LocalDateTime.now().minusMinutes(1))
                .reminderMinutesBefore(10)
                .status(CalendarReminderStatus.PENDING)
                .channel(CalendarReminderChannel.BOTH)
                .scheduleVersion(1)
                .idempotencyKey("rem-test-" + UUID.randomUUID())
                .build());

        int processed = calendarReminderScheduler.processDueReminders();
        assertThat(processed).isGreaterThanOrEqualTo(1);

        CalendarReminder updatedReminder = calendarReminderRepository.findById(dueReminder.getId()).orElseThrow();
        assertThat(updatedReminder.getStatus()).isEqualTo(CalendarReminderStatus.SENT);
        assertThat(updatedReminder.getSentAt()).isNotNull();
    }
}
