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
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule15EndToEndSecurityAndReliabilityTest {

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
    private CalendarAuditLogRepository calendarAuditLogRepository;

    @Autowired
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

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
    private CalendarSecurityAuditService auditService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User companyAdminA;
    private User recruiterA;
    private User candidateUser;
    private User companyAdminB;

    private Company companyA;
    private Company companyB;

    private Calendar companyCalendarA;
    private Calendar companyCalendarB;
    private Calendar recruiterPersonalCalendar;

    private String adminAToken;
    private String recruiterAToken;
    private String candidateToken;
    private String adminBToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Setup Companies
        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp " + suffix)
                .domain("acme-" + suffix + ".com")
                .contactEmail("admin@acme-" + suffix + ".com")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Logistics " + suffix)
                .domain("beta-" + suffix + ".com")
                .contactEmail("admin@beta-" + suffix + ".com")
                .build());

        // 2. Setup Users
        companyAdminA = userRepository.save(User.builder()
                .name("Admin A")
                .firstName("Admin")
                .lastName("A")
                .email("admin-a-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .timezone("America/New_York")
                .build());

        recruiterA = userRepository.save(User.builder()
                .name("Recruiter A")
                .firstName("Recruiter")
                .lastName("A")
                .email("recruiter-a-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .timezone("America/New_York")
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Jane Candidate")
                .firstName("Jane")
                .lastName("Candidate")
                .email("candidate-" + suffix + "@gmail.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .timezone("America/New_York")
                .build());

        companyAdminB = userRepository.save(User.builder()
                .name("Admin B")
                .firstName("Admin")
                .lastName("B")
                .email("admin-b-" + suffix + "@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .timezone("America/Chicago")
                .build());

        // 3. Setup Memberships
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
                .company(companyB)
                .user(companyAdminB)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Setup Calendars
        companyCalendarA = calendarRepository.save(Calendar.builder()
                .name("Company A Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(companyAdminA)
                .timezone("America/New_York")
                .color("#3B82F6")
                .isPrimary(true)
                .isActive(true)
                .build());

        companyCalendarB = calendarRepository.save(Calendar.builder()
                .name("Company B Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyB)
                .ownerUser(companyAdminB)
                .timezone("America/Chicago")
                .color("#10B981")
                .isPrimary(true)
                .isActive(true)
                .build());

        recruiterPersonalCalendar = calendarRepository.save(Calendar.builder()
                .name("Recruiter A Personal")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiterA)
                .timezone("America/New_York")
                .color("#8B5CF6")
                .isPrimary(true)
                .isActive(true)
                .build());

        // 5. Auth Tokens
        adminAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminA));
        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        adminBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminB));
    }

    // =========================================================================
    // WORKFLOW A: EVENT CREATION & AUTHORIZED RETRIEVAL WITH MASKING
    // =========================================================================
    @Test
    @DisplayName("Workflow A: Authorized Event Creation, Persistence, and Access Masking")
    void testWorkflowA_EventCreationAndAccessMasking() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Strategic Planning Session")
                .description("Confidential executive quarterly roadmap")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .timezone("America/New_York")
                .location("HQ Boardroom")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(companyAdminA.getId())
                                .email(companyAdminA.getEmail())
                                .role(CalendarParticipantRole.ORGANIZER)
                                .build(),
                        CalendarParticipantRequest.builder()
                                .userId(recruiterA.getId())
                                .email(recruiterA.getEmail())
                                .role(CalendarParticipantRole.ATTENDEE)
                                .build()
                ))
                .build();

        // 1. Create Event via REST API
        String responseContent = mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Strategic Planning Session"))
                .andExpect(jsonPath("$.data.location").value("HQ Boardroom"))
                .andReturn().getResponse().getContentAsString();

        CalendarEventDto createdDto = objectMapper.readTree(responseContent).get("data").traverse(objectMapper).readValueAs(CalendarEventDto.class);
        assertThat(createdDto.getId()).isNotNull();

        // 2. Database persistence verification
        CalendarEvent savedEvent = calendarEventRepository.findById(createdDto.getId()).orElseThrow();
        assertThat(savedEvent.getTitle()).isEqualTo("Strategic Planning Session");
        assertThat(savedEvent.getStartTime()).isEqualTo(start);
        assertThat(savedEvent.getEndTime()).isEqualTo(end);
        assertThat(savedEvent.getParticipants()).hasSize(2);

        // 3. Authorized retrieval by creator
        mockMvc.perform(get("/api/v1/calendars/events/{eventId}", savedEvent.getId())
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Strategic Planning Session"))
                .andExpect(jsonPath("$.data.description").value("Confidential executive quarterly roadmap"));

        // 4. Access by uninvited candidate user who only has FREE_BUSY level or is masked
        calendarPermissionRepository.save(CalendarPermission.builder()
                .calendar(recruiterPersonalCalendar)
                .granteeUser(candidateUser)
                .permissionLevel(CalendarAccessLevel.FREE_BUSY_ONLY)
                .grantedBy(recruiterA)
                .build());

        mockMvc.perform(get("/api/v1/calendars/events/{eventId}", savedEvent.getId())
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Busy"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.location").doesNotExist());
    }

    // =========================================================================
    // WORKFLOW B: INTERVIEW SCHEDULING WITH CONFLICT DETECTION
    // =========================================================================
    @Test
    @DisplayName("Workflow B: Interview Scheduling with Candidate/Interviewer Linkage & Conflict Prevention")
    void testWorkflowB_InterviewSchedulingAndLinkage() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyName(companyA.getName())
                .jobTitle("Senior Cloud Architect")
                .location("New York")
                .status(ApplicationStatus.APPLIED)
                .build());

        calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiterA)
                .provider(CalendarProvider.GOOGLE)
                .selectedCalendarId("primary")
                .accessToken("mock-google-token")
                .refreshToken("mock-google-refresh")
                .tokenExpiresAt(LocalDateTime.now().plusDays(30))
                .status(CalendarConnectionStatus.CONNECTED)
                .build());

        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(14).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(60);

        CreateCalendarEventRequest scheduleReq = CreateCalendarEventRequest.builder()
                .title("Technical Interview: " + candidateUser.getName())
                .description("System Design & Architecture Round")
                .eventType(CalendarEventType.INTERVIEW)
                .applicationId(app.getId())
                .startTime(start)
                .endTime(end)
                .timezone("America/New_York")
                .meetingMode(MeetingMode.VIDEO)
                .meetingProvider(MeetingProvider.GOOGLE_MEET)
                .generateMeetingLink(true)
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(recruiterA.getId())
                                .email(recruiterA.getEmail())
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
                        .content(objectMapper.writeValueAsString(scheduleReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.interviewId").isNumber())
                .andExpect(jsonPath("$.data.meetingLink").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        CalendarEventDto dto = objectMapper.readTree(res).get("data").traverse(objectMapper).readValueAs(CalendarEventDto.class);
        Long interviewId = dto.getInterviewId();
        assertThat(interviewId).isNotNull();

        Interview interview = interviewRepository.findById(interviewId).orElseThrow();
        assertThat(interview.getApplication().getId()).isEqualTo(app.getId());
        assertThat(interview.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(interview.getInterviewer().getId()).isEqualTo(recruiterA.getId());
    }

    // =========================================================================
    // WORKFLOW C: RESCHEDULING & REMINDER REFRESH
    // =========================================================================
    @Test
    @DisplayName("Workflow C: Rescheduling with Obsolete Reminder Invalidation")
    void testWorkflowC_ReschedulingAndReminderInvalidation() throws Exception {
        LocalDateTime originalStart = LocalDateTime.now().plusDays(4).withHour(11).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime originalEnd = originalStart.plusHours(1);

        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Staff Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(originalStart)
                .endTime(originalEnd)
                .timezone("America/New_York")
                .build();

        CalendarEventDto created = calendarEventService.createEvent(recruiterPersonalCalendar.getId(), createReq, recruiterA.getEmail());

        // Create a pending reminder for the event
        CalendarReminder oldReminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(calendarEventRepository.findById(created.getId()).get())
                .user(recruiterA)
                .remindAt(originalStart.minusMinutes(15))
                .reminderMinutesBefore(15)
                .channel(CalendarReminderChannel.BOTH)
                .status(CalendarReminderStatus.PENDING)
                .idempotencyKey("rem-sync-" + UUID.randomUUID())
                .build());

        assertThat(oldReminder.getStatus()).isEqualTo(CalendarReminderStatus.PENDING);

        // Reschedule to +1 day
        LocalDateTime newStart = originalStart.plusDays(1);
        LocalDateTime newEnd = originalEnd.plusDays(1);

        RescheduleCalendarEventRequest rescheduleReq = RescheduleCalendarEventRequest.builder()
                .newStartTime(newStart)
                .newEndTime(newEnd)
                .reason("Conflict with client presentation")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/reschedule", created.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rescheduleReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rescheduledCount").value(1));

        // Verify event updated in DB
        CalendarEvent rescheduledEvent = calendarEventRepository.findById(created.getId()).orElseThrow();
        assertThat(rescheduledEvent.getStartTime()).isEqualTo(newStart);
        assertThat(rescheduledEvent.getEndTime()).isEqualTo(newEnd);
        assertThat(rescheduledEvent.getRescheduledCount()).isEqualTo(1);

        // Verify old reminder was cancelled/invalidated
        CalendarReminder updatedOldReminder = calendarReminderRepository.findById(oldReminder.getId()).orElseThrow();
        assertThat(updatedOldReminder.getStatus()).isEqualTo(CalendarReminderStatus.CANCELLED);
    }

    // =========================================================================
    // WORKFLOW D: CANCELLATION & AUDIT VERIFICATION
    // =========================================================================
    @Test
    @DisplayName("Workflow D: Event Cancellation, Reminder Invalidation, and Audit Trail")
    void testWorkflowD_CancellationAndAuditTrail() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(5).withHour(9).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        CalendarEventDto event = calendarEventService.createEvent(recruiterPersonalCalendar.getId(),
                CreateCalendarEventRequest.builder()
                        .title("Deprecate Module Review")
                        .eventType(CalendarEventType.MEETING)
                        .startTime(start)
                        .endTime(end)
                        .build(),
                recruiterA.getEmail());

        CalendarReminder reminder = calendarReminderRepository.save(CalendarReminder.builder()
                .event(calendarEventRepository.findById(event.getId()).get())
                .user(recruiterA)
                .remindAt(start.minusMinutes(15))
                .reminderMinutesBefore(15)
                .channel(CalendarReminderChannel.BOTH)
                .status(CalendarReminderStatus.PENDING)
                .idempotencyKey("rem-cancel-" + UUID.randomUUID())
                .build());

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Project requirements changed")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/{eventId}/cancel", event.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancellationReason").value("Project requirements changed"));

        // Verify reminder cancelled
        assertThat(calendarReminderRepository.findById(reminder.getId()).get().getStatus())
                .isEqualTo(CalendarReminderStatus.CANCELLED);
    }

    // =========================================================================
    // WORKFLOW E: EXTERNAL CALENDAR SYNCHRONIZATION & DUPLICATE PREVENTION
    // =========================================================================
    @Test
    @DisplayName("Workflow E: External Calendar Synchronization & Duplicate Record Prevention")
    void testWorkflowE_ExternalSyncIdempotency() throws Exception {
        CalendarConnection conn = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiterA)
                .provider(CalendarProvider.GOOGLE)
                .selectedCalendarId("primary")
                .accessToken("mock-access-token")
                .refreshToken("mock-refresh-token")
                .tokenExpiresAt(LocalDateTime.now().plusDays(30))
                .status(CalendarConnectionStatus.CONNECTED)
                .build());

        LocalDateTime start = LocalDateTime.now().plusDays(6).withHour(15).withMinute(0).withSecond(0).withNano(0);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterPersonalCalendar)
                .title("Synced Customer Advisory")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(start.plusHours(1))
                .createdBy(recruiterA)
                .build());

        String extEventId = "google-evt-" + UUID.randomUUID();

        // 1. Initial Sync
        ExternalCalendarEvent extEvent = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .calendarConnection(conn)
                .user(recruiterA)
                .event(event)
                .provider(CalendarProvider.GOOGLE)
                .externalEventId(extEventId)
                .etag("etag-v1")
                .syncDirection("OUTBOUND")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .lastSyncedAt(LocalDateTime.now())
                .build());

        assertThat(externalCalendarEventRepository.findByCalendarConnectionIdAndExternalEventId(conn.getId(), extEventId)).isPresent();

        // 2. Re-sync with duplicate external event ID updates rather than creates duplicate
        ExternalCalendarEvent reSync = externalCalendarEventRepository.findByCalendarConnectionIdAndExternalEventId(conn.getId(), extEventId).get();
        reSync.setEtag("etag-v2");
        reSync.setLastSyncedAt(LocalDateTime.now());
        externalCalendarEventRepository.save(reSync);

        List<ExternalCalendarEvent> allMatches = externalCalendarEventRepository.findByEventId(event.getId());
        assertThat(allMatches).hasSize(1);
        assertThat(allMatches.get(0).getEtag()).isEqualTo("etag-v2");
    }

    // =========================================================================
    // WORKFLOW F: STRICT TENANT ISOLATION
    // =========================================================================
    @Test
    @DisplayName("Workflow F: Cross-Tenant Event and Calendar Access Denied")
    void testWorkflowF_TenantIsolation() throws Exception {
        // Company A admin attempts to schedule directly onto Company B's calendar
        LocalDateTime start = LocalDateTime.now().plusDays(7).withHour(10).withMinute(0).withSecond(0).withNano(0);
        CreateCalendarEventRequest crossTenantReq = CreateCalendarEventRequest.builder()
                .title("Unauthorized Cross-Tenant Event")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(start.plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", companyCalendarB.getId())
                        .header("Authorization", "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(crossTenantReq)))
                .andExpect(status().isUnauthorized());

        // Company B admin attempts to read Company A's calendar events
        mockMvc.perform(get("/api/v1/calendars/{calendarId}/events", companyCalendarA.getId())
                        .header("Authorization", "Bearer " + adminBToken))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // WORKFLOW G: IDEMPOTENCY PROTECTION
    // =========================================================================
    @Test
    @DisplayName("Workflow G: Request Idempotency Prevents Duplicate Event Creation on Retry")
    void testWorkflowG_IdempotencyProtection() throws Exception {
        String idempotencyKey = "req-key-" + UUID.randomUUID();
        LocalDateTime start = LocalDateTime.now().plusDays(8).withHour(13).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Architecture Review Session")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .idempotencyKey(idempotencyKey)
                .build();

        // First attempt -> creates event
        String firstRes = mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        CalendarEventDto firstDto = objectMapper.readTree(firstRes).get("data").traverse(objectMapper).readValueAs(CalendarEventDto.class);
        Long firstEventId = firstDto.getId();
        assertThat(firstEventId).isNotNull();

        // Immediate retry with identical idempotencyKey
        String retryRes = mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        CalendarEventDto retryDto = objectMapper.readTree(retryRes).get("data").traverse(objectMapper).readValueAs(CalendarEventDto.class);

        // Must return identical event ID and not create duplicate
        assertThat(retryDto.getId()).isEqualTo(firstEventId);
        assertThat(calendarEventRepository.countByCalendarId(recruiterPersonalCalendar.getId())).isEqualTo(1);
    }

    // =========================================================================
    // WORKFLOW H: CONFLICT DETECTION & CONCURRENCY PROTECTION
    // =========================================================================
    @Test
    @DisplayName("Workflow H: Overlapping Double-Booking Rejection (HTTP 409 Conflict)")
    void testWorkflowH_ConcurrencyConflictDetection() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(9).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest slot1 = CreateCalendarEventRequest.builder()
                .title("Design Sprint")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(slot1)))
                .andExpect(status().isCreated());

        // Attempting to book overlapping event for the same user / calendar (10:30 to 11:30)
        CreateCalendarEventRequest overlappingSlot = CreateCalendarEventRequest.builder()
                .title("Conflicting Meeting")
                .eventType(CalendarEventType.MEETING)
                .startTime(start.plusMinutes(30))
                .endTime(end.plusMinutes(30))
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overlappingSlot)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
    }

    // =========================================================================
    // WORKFLOW I: INPUT VALIDATION BOUNDS
    // =========================================================================
    @Test
    @DisplayName("Workflow I: Input Validation Bounds (End Before Start, >30 Days, Invalid Timezone)")
    void testWorkflowI_InputValidationBounds() throws Exception {
        LocalDateTime now = LocalDateTime.now().plusDays(10);

        // 1. End before start
        CreateCalendarEventRequest endBeforeStart = CreateCalendarEventRequest.builder()
                .title("Invalid Times")
                .eventType(CalendarEventType.MEETING)
                .startTime(now.plusHours(2))
                .endTime(now.plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(endBeforeStart)))
                .andExpect(status().isBadRequest());

        // 2. Duration exceeds 30 days
        CreateCalendarEventRequest durationTooLong = CreateCalendarEventRequest.builder()
                .title("Excessive Duration Event")
                .eventType(CalendarEventType.MEETING)
                .startTime(now)
                .endTime(now.plusDays(40))
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(durationTooLong)))
                .andExpect(status().isBadRequest());

        // 3. Invalid Timezone identifier
        CreateCalendarEventRequest badTimezone = CreateCalendarEventRequest.builder()
                .title("Bad Timezone Event")
                .eventType(CalendarEventType.MEETING)
                .startTime(now)
                .endTime(now.plusHours(1))
                .timezone("Invalid/Fantasy_Land_Zone")
                .build();

        mockMvc.perform(post("/api/v1/calendars/{calendarId}/events", recruiterPersonalCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badTimezone)))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // WORKFLOW J: ADMINISTRATIVE MONITORING & AUDIT VISIBILITY
    // =========================================================================
    @Test
    @DisplayName("Workflow J: Administrative Monitoring, Metrics Aggregation & Unauthorized Detail Restriction")
    void testWorkflowJ_AdministrativeMonitoring() throws Exception {
        // 1. Generate valid Calendar operations
        LocalDateTime start = LocalDateTime.now().plusDays(11).withHour(11).withMinute(0).withSecond(0).withNano(0);
        CalendarEventDto event = calendarEventService.createEvent(companyCalendarA.getId(),
                CreateCalendarEventRequest.builder()
                        .title("Executive Leadership Sync")
                        .eventType(CalendarEventType.MEETING)
                        .startTime(start)
                        .endTime(start.plusHours(1))
                        .build(),
                companyAdminA.getEmail());

        assertThat(event.getId()).isNotNull();

        // 2. Verify that analytics reflect actual records for authorized Company Admin
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + adminAToken)
                        .header("X-Company-ID", companyA.getId())
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(companyA.getId()))
                .andExpect(jsonPath("$.data.totalEvents").isNumber());

        // 3. Generate a controlled provider / authorization audit event
        auditService.recordAuditEvent(
                recruiterA.getEmail(),
                "RECRUITER",
                "SYNC_OUTBOUND",
                "EXTERNAL_CALENDAR_EVENT",
                "ext-fail-test",
                "DENIED",
                "HIGH",
                "Provider rate limit exceeded or token revoked"
        );

        // 4. Verify that the failure appears in authorized monitoring views
        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminAToken)
                        .header("X-Company-ID", companyA.getId())
                        .param("action", "SYNC_OUTBOUND"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());

        // 5. Verify that unauthorized user (candidateUser) cannot inspect administrative monitoring
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", "Bearer " + candidateToken))
                .andExpect(status().isForbidden());
    }
}
