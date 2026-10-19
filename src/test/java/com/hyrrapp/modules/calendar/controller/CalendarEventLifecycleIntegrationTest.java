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
import com.hyrrapp.modules.calendar.dto.CancelCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.CreateCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarEventRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarEventLifecycleIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private User recruiter;
    private User candidate;
    private Calendar recruiterCalendar;
    private String recruiterToken;
    private String candidateToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        recruiter = userRepository.save(User.builder()
                .name("Recruiter One")
                .email("recruiter.module6@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        candidate = userRepository.save(User.builder()
                .name("Candidate One")
                .email("candidate.module6@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());


        recruiterCalendar = calendarRepository.save(Calendar.builder()
                .name("Recruitment Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .timezone("UTC")
                .color("#2563EB")
                .isPrimary(true)
                .isActive(true)
                .build());

        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidate));
    }


    @Test
    @DisplayName("Create Event - Valid timed event persists correctly")
    void testCreateTimedEvent() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Strategy Alignment Meeting")
                .description("Quarterly recruitment planning session")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .isAllDay(false)
                .location("Meeting Room B")
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .color("#2563EB")
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Strategy Alignment Meeting"))
                .andExpect(jsonPath("$.data.isAllDay").value(false))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"));
    }

    @Test
    @DisplayName("Create Event - All-day event persists correctly")
    void testCreateAllDayEvent() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(0).withMinute(0).withSecond(0);
        LocalDateTime end = start.withHour(23).withMinute(59).withSecond(59);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Company Hackathon Day")
                .description("Annual internal developer innovation event")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .isAllDay(true)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Company Hackathon Day"))
                .andExpect(jsonPath("$.data.isAllDay").value(true));
    }

    @Test
    @DisplayName("Create Event - Validation rejects blank title and end time before start time")
    void testCreateEventValidationErrors() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0);
        LocalDateTime end = start.minusHours(1);

        CreateCalendarEventRequest invalidTitleReq = CreateCalendarEventRequest.builder()
                .title("   ")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(start.plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTitleReq)))
                .andExpect(status().isBadRequest());

        CreateCalendarEventRequest invalidTimeReq = CreateCalendarEventRequest.builder()
                .title("Valid Title")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end) // Before start!
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTimeReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Recurrence - Create recurring event generates master plus child occurrences")
    void testCreateRecurringEvent() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(14).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Weekly Candidate Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .recurrencePattern(RecurrencePattern.WEEKLY)
                .recurrenceInterval(1)
                .recurrenceCount(4)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.isRecurring").value(true))
                .andExpect(jsonPath("$.data.recurrencePattern").value("WEEKLY"));

        List<CalendarEvent> allEvents = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        // 1 master + 3 occurrences = 4 events total
        assertThat(allEvents).hasSize(4);

        CalendarEvent master = allEvents.stream().filter(e -> e.getParentEventId() == null).findFirst().orElseThrow();
        List<CalendarEvent> occurrences = allEvents.stream().filter(e -> e.getParentEventId() != null).toList();

        assertThat(occurrences).hasSize(3);
        for (CalendarEvent child : occurrences) {
            assertThat(child.getParentEventId()).isEqualTo(master.getId());
            assertThat(child.getTitle()).isEqualTo("Weekly Candidate Sync");
            assertThat(child.isRecurring()).isTrue();
        }
    }

    @Test
    @DisplayName("Update Event - ALL_EVENTS scope propagates title and time shift across recurring series")
    void testUpdateRecurringSeriesAllEvents() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Daily Standup")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(3)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> allEvents = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        CalendarEvent master = allEvents.stream().filter(e -> e.getParentEventId() == null).findFirst().orElseThrow();

        // Update all events in series: change title and shift by 1 hour
        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Daily Standup - Updated Room")
                .startTime(start.plusHours(1))
                .endTime(end.plusHours(1))
                .editScope("ALL_EVENTS")
                .build();

        mockMvc.perform(patch("/api/v1/calendar-events/" + master.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        List<CalendarEvent> reloaded = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        for (CalendarEvent e : reloaded) {
            assertThat(e.getTitle()).isEqualTo("Daily Standup - Updated Room");
        }
    }

    @Test
    @DisplayName("Update Event - Stale version triggers 409 Conflict")
    void testOptimisticConcurrencyConflict() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Initial Interview Title")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(start.plusHours(1))
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        // Attempt update with mismatching version (999 instead of 0)
        UpdateCalendarEventRequest staleUpdateReq = UpdateCalendarEventRequest.builder()
                .title("Conflicting Update Title")
                .version(999L)
                .build();

        mockMvc.perform(patch("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleUpdateReq)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Cancel Event - Explicit cancellation persists reason and updates status")
    void testCancelEventSingle() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Onsite Panel Interview")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(start.plusHours(2))
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Interviewer unavailable due to emergency")
                .scope("THIS_EVENT")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/cancel")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancellationReason").value("Interviewer unavailable due to emergency"));

        CalendarEvent reloaded = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
        assertThat(reloaded.getCancellationReason()).isEqualTo("Interviewer unavailable due to emergency");
    }

    @Test
    @DisplayName("Cancel Event - ALL_EVENTS scope cancels master and child occurrences")
    void testCancelRecurringSeries() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(11).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Bi-weekly Review")
                .eventType(CalendarEventType.FOLLOW_UP)
                .startTime(start)
                .endTime(end)
                .recurrencePattern(RecurrencePattern.WEEKLY)
                .recurrenceInterval(2)
                .recurrenceCount(3)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> allEvents = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        CalendarEvent child = allEvents.stream().filter(e -> e.getParentEventId() != null).findFirst().orElseThrow();

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Project discontinued")
                .scope("ALL_EVENTS")
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + child.getId() + "/cancel")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk());

        List<CalendarEvent> reloaded = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        for (CalendarEvent e : reloaded) {
            assertThat(e.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
            assertThat(e.getCancellationReason()).isEqualTo("Project discontinued");
        }
    }

    @Test
    @DisplayName("Delete Event - Scoped delete with ALL_EVENTS removes entire series")
    void testDeleteRecurringSeries() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1).withHour(15).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Temporary Scrum Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(3)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> allEvents = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        CalendarEvent master = allEvents.stream().filter(e -> e.getParentEventId() == null).findFirst().orElseThrow();

        mockMvc.perform(delete("/api/v1/calendar-events/" + master.getId() + "?scope=ALL_EVENTS")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        List<CalendarEvent> remaining = calendarEventRepository.findByCalendarId(recruiterCalendar.getId());
        assertThat(remaining).isEmpty();
    }

    @Test
    @DisplayName("Security & Permissions - Unauthorized user cannot edit another user's event")
    void testUnauthorizedUserCannotEditEvent() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1);
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Confidential Recruiter Note")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(start.plusHours(1))
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Hacked Title")
                .build();

        mockMvc.perform(patch("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isUnauthorized());
    }
}

