package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarCoreControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User alice;
    private User bob;
    private String aliceToken;
    private String bobToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        alice = userRepository.save(User.builder()
                .name("Alice Candidate")
                .firstName("Alice")
                .lastName("Candidate")
                .email("alice.core@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        bob = userRepository.save(User.builder()
                .name("Bob Interviewer")
                .firstName("Bob")
                .lastName("Interviewer")
                .email("bob.core@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.INTERVIEWER)
                .active(true)
                .enabled(true)
                .build());

        aliceToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(alice));
        bobToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(bob));
    }

    @Test
    @DisplayName("Unauthenticated request to /api/v1/calendars is rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/calendars"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/calendars/overview returns primary calendar and system metadata")
    void testGetCalendarOverview() throws Exception {
        mockMvc.perform(get("/api/v1/calendars/overview")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.primaryCalendar.name").exists())
                .andExpect(jsonPath("$.data.totalCalendars").value(1))
                .andExpect(jsonPath("$.data.userRole").value("USER"));
    }

    @Test
    @DisplayName("POST /api/v1/calendars creates personal calendar")
    void testCreatePersonalCalendar() throws Exception {
        CreateCalendarRequest req = CreateCalendarRequest.builder()
                .name("Alice Focus Time")
                .description("Blocked hours for study and deep work")
                .scope(CalendarScope.PERSONAL)
                .timezone("UTC")
                .color("#10B981")
                .build();

        mockMvc.perform(post("/api/v1/calendars")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Alice Focus Time"))
                .andExpect(jsonPath("$.data.scope").value("PERSONAL"))
                .andExpect(jsonPath("$.data.ownerUserId").value(alice.getId()));
    }

    @Test
    @DisplayName("POST /api/v1/calendars/{id}/events creates calendar event with participants")
    void testCreateEventWithParticipants() throws Exception {
        Calendar primary = calendarRepository.save(Calendar.builder()
                .name("Alice Personal")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(alice)
                .build());

        LocalDateTime start = LocalDateTime.now().plusDays(2);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Mock Technical Screening")
                .description("Coding round preparation")
                .eventType(CalendarEventType.SCREENING)
                .startTime(start)
                .endTime(end)
                .isAllDay(false)
                .location("Google Meet")
                .meetingLink("https://meet.google.com/test-abc")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .email(bob.getEmail())
                                .name(bob.getName())
                                .role(CalendarParticipantRole.INTERVIEWER)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + primary.getId() + "/events")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Mock Technical Screening"))
                .andExpect(jsonPath("$.data.participants.length()").value(1))
                .andExpect(jsonPath("$.data.participants[0].email").value(bob.getEmail()));
    }

    @Test
    @DisplayName("GET /api/v1/calendars/events returns unified event feed")
    void testUnifiedEventsFeed() throws Exception {
        Calendar primary = calendarRepository.save(Calendar.builder()
                .name("Alice Primary")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(alice)
                .isPrimary(true)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primary)
                .title("Behavioral Round Prep")
                .eventType(CalendarEventType.REMINDER)
                .startTime(LocalDateTime.now().plusHours(5))
                .endTime(LocalDateTime.now().plusHours(6))
                .createdBy(alice)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        mockMvc.perform(get("/api/v1/calendars/events")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Behavioral Round Prep"));
    }

    @Test
    @DisplayName("User cannot access or modify another user's private calendar")
    void testTamperedCalendarAccessForbidden() throws Exception {
        Calendar bobsCal = calendarRepository.save(Calendar.builder()
                .name("Bob Confidential")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(bob)
                .build());

        // Alice tries to get Bob's calendar
        mockMvc.perform(get("/api/v1/calendars/" + bobsCal.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isUnauthorized());

        // Alice tries to create an event on Bob's calendar
        CreateCalendarEventRequest req = CreateCalendarEventRequest.builder()
                .title("Unauthorized Event")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + bobsCal.getId() + "/events")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/v1/calendars/events/{eventId}/rsvp updates participant response")
    void testRsvpToEvent() throws Exception {
        Calendar cal = calendarRepository.save(Calendar.builder()
                .name("Team Sync")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(alice)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(cal)
                .title("Architecture Review")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(3))
                .endTime(LocalDateTime.now().plusDays(3).plusHours(1))
                .createdBy(alice)
                .build());

        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(bob)
                .email(bob.getEmail())
                .name(bob.getName())
                .role(CalendarParticipantRole.ATTENDEE)
                .status(CalendarParticipantStatus.NEEDS_ACTION)
                .invitedAt(LocalDateTime.now())
                .build());

        EventRsvpRequest rsvp = EventRsvpRequest.builder()
                .status(CalendarParticipantStatus.ACCEPTED)
                .build();

        mockMvc.perform(post("/api/v1/calendars/events/" + event.getId() + "/rsvp")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rsvp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
    }
}
