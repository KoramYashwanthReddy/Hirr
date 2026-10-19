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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarEventControllerIntegrationTest {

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
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiter;
    private User candidate;
    private String recruiterToken;
    private String candidateToken;
    private Calendar recruiterCalendar;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        recruiter = userRepository.save(User.builder()
                .name("Rachel Recruiter")
                .firstName("Rachel")
                .lastName("Recruiter")
                .email("rachel.recruiter@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.RECRUITER)
                .active(true)
                .enabled(true)
                .build());

        candidate = userRepository.save(User.builder()
                .name("Charlie Candidate")
                .firstName("Charlie")
                .lastName("Candidate")
                .email("charlie.candidate@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidate));

        recruiterCalendar = calendarRepository.save(Calendar.builder()
                .name("Recruitment Master Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .timezone("UTC")
                .isPrimary(true)
                .build());
    }

    @Test
    @DisplayName("GET /api/v1/calendars supports pagination and filtering")
    void testListCalendarsPagination() throws Exception {
        calendarRepository.save(Calendar.builder()
                .name("Interviews Secondary")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .isActive(true)
                .build());

        mockMvc.perform(get("/api/v1/calendars")
                        .param("page", "0")
                        .param("size", "10")
                        .param("scope", "PERSONAL")
                        .param("active", "true")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    @DisplayName("PATCH /api/v1/calendars/{id} updates calendar metadata")
    void testPatchCalendarMetadata() throws Exception {
        UpdateCalendarRequest req = UpdateCalendarRequest.builder()
                .name("Updated Recruitment Calendar")
                .description("Updated notes")
                .color("#3B82F6")
                .timezone("America/New_York")
                .build();

        mockMvc.perform(patch("/api/v1/calendars/" + recruiterCalendar.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Updated Recruitment Calendar"))
                .andExpect(jsonPath("$.data.timezone").value("America/New_York"))
                .andExpect(jsonPath("$.data.color").value("#3B82F6"));
    }

    @Test
    @DisplayName("DELETE /api/v1/calendars/{id} archives calendar when events exist")
    void testDeleteCalendarArchivesWhenEventsExist() throws Exception {
        Calendar cal = calendarRepository.save(Calendar.builder()
                .name("Project Review")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .isPrimary(false)
                .isActive(true)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(cal)
                .title("Kickoff Meeting")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .createdBy(recruiter)
                .build());

        mockMvc.perform(delete("/api/v1/calendars/" + cal.getId())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        Calendar archived = calendarRepository.findById(cal.getId()).orElseThrow();
        assertThat(archived.isActive()).isFalse();
    }

    @Test
    @DisplayName("GET /api/v1/calendars/{id}/events returns paginated and filtered events")
    void testGetCalendarEventsPaginated() throws Exception {
        LocalDateTime base = LocalDateTime.now().plusDays(1);

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Screening 1")
                .eventType(CalendarEventType.SCREENING)
                .startTime(base)
                .endTime(base.plusHours(1))
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Interview 2")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(base.plusHours(2))
                .endTime(base.plusHours(3))
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        mockMvc.perform(get("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .param("type", "SCREENING")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Screening 1"));
    }

    @Test
    @DisplayName("GET /api/v1/calendars/{id}/events rejects end time before start time")
    void testGetEventsInvalidDateRange() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2);
        LocalDateTime end = start.minusHours(1);

        mockMvc.perform(get("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .param("start", start.toString())
                        .param("end", end.toString())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/calendars/{id}/events rejects invalid timezone and zero-duration non-all-day event")
    void testCreateEventValidationErrors() throws Exception {
        LocalDateTime now = LocalDateTime.now().plusDays(1);

        // Zero duration non-all-day event
        CreateCalendarEventRequest zeroDuration = CreateCalendarEventRequest.builder()
                .title("Invalid Duration")
                .startTime(now)
                .endTime(now)
                .isAllDay(false)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(zeroDuration)))
                .andExpect(status().isBadRequest());

        // Invalid timezone
        CreateCalendarEventRequest badTz = CreateCalendarEventRequest.builder()
                .title("Invalid Timezone")
                .startTime(now)
                .endTime(now.plusHours(1))
                .isAllDay(false)
                .timezone("Invalid/Fantasy_Zone")
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badTz)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET, PATCH, DELETE on /api/v1/calendar-events/{eventId}")
    void testDirectCalendarEventOperations() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2);
        LocalDateTime end = start.plusHours(1);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Round 1 Technical")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(end)
                .createdBy(recruiter)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        // 1. GET /api/v1/calendar-events/{eventId}
        mockMvc.perform(get("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Round 1 Technical"));

        // 2. PATCH /api/v1/calendar-events/{eventId}
        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Round 1 Technical - Rescheduled")
                .startTime(start.plusHours(2))
                .endTime(end.plusHours(2))
                .build();

        mockMvc.perform(patch("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Round 1 Technical - Rescheduled"));

        // 3. DELETE /api/v1/calendar-events/{eventId}
        mockMvc.perform(delete("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(calendarEventRepository.findById(event.getId())).isEmpty();
    }

    @Test
    @DisplayName("DELETE on interview-linked event cancels instead of hard deleting to preserve interview record")
    void testDeleteInterviewLinkedEventCancels() throws Exception {
        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(candidate)
                .companyName("Amazon")
                .jobTitle("SDE II")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        LocalDateTime sched = LocalDateTime.now().plusDays(3);
        Interview interview = interviewRepository.save(Interview.builder()
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .scheduledAt(sched)
                .durationMinutes(45)
                .status(InterviewStatus.SCHEDULED)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Interview - Tech Round")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(sched)
                .endTime(sched.plusMinutes(45))
                .createdBy(recruiter)
                .interview(interview)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        mockMvc.perform(delete("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk());

        CalendarEvent remaining = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(remaining.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
    }
}
