package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CalendarControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @MockitoBean
    private StringRedisTemplate redis;

    @MockitoBean
    private ValueOperations<String, String> values;

    @Autowired
    private TokenEncryptionService tokenEncryptionService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;
    private Interview interviewA;
    private Interview interviewB;
    private CalendarConnection connectionA;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        externalCalendarEventRepository.deleteAll();
        calendarConnectionRepository.deleteAll();
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(any(), any(), eq(Duration.ofMinutes(10)))).thenReturn(true);
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();

        userA = userRepository.save(User.builder()
                .name("Alice Smith")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        userB = userRepository.save(User.builder()
                .name("Bob Jones")
                .firstName("Bob")
                .lastName("Jones")
                .email("bob@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        tokenA = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userA));
        tokenB = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userB));

        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Stripe")
                .jobTitle("Senior Backend Engineer")
                .status(com.hyrrapp.modules.application.entity.ApplicationStatus.INTERVIEW)
                .appliedDate(java.time.LocalDate.now())
                .build());

        JobApplication appB = jobApplicationRepository.save(JobApplication.builder()
                .user(userB)
                .companyName("Netflix")
                .jobTitle("Data Engineer")
                .status(com.hyrrapp.modules.application.entity.ApplicationStatus.INTERVIEW)
                .appliedDate(java.time.LocalDate.now())
                .build());

        interviewA = interviewRepository.save(Interview.builder()
                .application(appA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .durationMinutes(60)
                .meetingLink("https://meet.google.com/stripe-123")
                .build());

        interviewB = interviewRepository.save(Interview.builder()
                .application(appB)
                .round(InterviewRound.HR)
                .interviewType(InterviewType.PHONE)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(4))
                .durationMinutes(30)
                .build());

        connectionA = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(userA)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId("alice@gmail.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .accessToken(tokenEncryptionService.encrypt("valid-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("valid-refresh-token"))
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .build());
    }

    @Test
    @DisplayName("GET /api/calendar/connections: returns connections for authenticated user")
    void testGetConnections() throws Exception {
        mockMvc.perform(get("/api/calendar/connections")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data[0].providerAccountId").value("alice@gmail.com"));
    }

    @Test
    @DisplayName("DELETE /api/calendar/connections/{id}: disconnects user connection")
    void testDisconnectSuccess() throws Exception {
        mockMvc.perform(delete("/api/calendar/connections/" + connectionA.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        CalendarConnection updated = calendarConnectionRepository.findById(connectionA.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarConnectionStatus.DISCONNECTED);
        assertThat(updated.getAccessToken()).isNull();
    }

    @Test
    @DisplayName("DELETE /api/calendar/connections/{id}: returns 404 when disconnecting another user's connection (IDOR defense)")
    void testDisconnectIdor() throws Exception {
        mockMvc.perform(delete("/api/calendar/connections/" + connectionA.getId())
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/calendar/connections/{id}/calendars: lists available calendars")
    void testListCalendars() throws Exception {
        mockMvc.perform(get("/api/calendar/connections/" + connectionA.getId() + "/calendars")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value("primary"));
    }

    @Test
    @DisplayName("POST /api/calendar/connections/{id}/select-calendar: updates selected calendar")
    void testSelectCalendar() throws Exception {
        SelectCalendarRequest request = SelectCalendarRequest.builder()
                .calendarId("interviews-cal-id")
                .calendarName("Interviews & Recruiting")
                .build();

        mockMvc.perform(post("/api/calendar/connections/" + connectionA.getId() + "/select-calendar")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.selectedCalendarId").value("interviews-cal-id"))
                .andExpect(jsonPath("$.data.selectedCalendarName").value("Interviews & Recruiting"));
    }

    @Test
    @DisplayName("GET /api/calendar/GOOGLE/connect: initiates OAuth and returns authorization URL")
    void testInitiateOAuth() throws Exception {
        mockMvc.perform(get("/api/calendar/GOOGLE/connect")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data.authorizationUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.state").isNotEmpty());
    }

    @Test
    @DisplayName("GET /api/calendar/GOOGLE/callback: processes callback and creates connection")
    void testOAuthCallback() throws Exception {
        when(values.getAndDelete("hirr:auth:calendar_oauth_state:test-callback-state-123"))
                .thenReturn(userA.getId() + ":GOOGLE");

        mockMvc.perform(get("/api/calendar/GOOGLE/callback")
                        .param("code", "mock-auth-code")
                        .param("state", "test-callback-state-123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data.status").value("CONNECTED"));
    }

    @Test
    @DisplayName("POST /api/interviews/{id}/calendar/sync: synchronizes interview to connected calendar")
    void testSyncInterviewSuccess() throws Exception {
        mockMvc.perform(post("/api/interviews/" + interviewA.getId() + "/calendar/sync")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewId").value(interviewA.getId()))
                .andExpect(jsonPath("$.data.syncStatus").value("SYNCED"))
                .andExpect(jsonPath("$.data.externalEventId").isNotEmpty());
    }

    @Test
    @DisplayName("POST /api/interviews/{id}/calendar/sync: returns 404 for another user's interview (IDOR defense)")
    void testSyncInterviewIdor() throws Exception {
        mockMvc.perform(post("/api/interviews/" + interviewB.getId() + "/calendar/sync")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/interviews/{id}/calendar: retrieves synchronization status")
    void testGetInterviewSyncStatus() throws Exception {
        mockMvc.perform(get("/api/interviews/" + interviewA.getId() + "/calendar")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewId").value(interviewA.getId()));
    }

    @Test
    @DisplayName("GET /api/interviews/{id}/calendar.ics: downloads valid RFC 5545 iCalendar file")
    void testDownloadIcs() throws Exception {
        mockMvc.perform(get("/api/interviews/" + interviewA.getId() + "/calendar.ics")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"interview-" + interviewA.getId() + ".ics\""))
                .andExpect(content().contentType("text/calendar; charset=utf-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BEGIN:VCALENDAR")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("UID:interview-" + interviewA.getId() + "@hyrrapp.com")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUMMARY:Interview - Stripe - Senior Backend Engineer (TECHNICAL)")));
    }

    @Test
    @DisplayName("GET /api/calendar/connections without authentication returns 401")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/calendar/connections"))
                .andExpect(status().isUnauthorized());
    }
}
