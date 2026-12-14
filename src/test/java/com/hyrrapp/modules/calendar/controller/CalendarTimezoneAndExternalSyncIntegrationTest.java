package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionRequest;
import com.hyrrapp.modules.calendar.dto.UpdateConnectionSettingsRequest;
import com.hyrrapp.modules.calendar.dto.UpdateTimezoneRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.repository.CalendarSyncHistoryRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarTimezoneAndExternalSyncIntegrationTest {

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
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @Autowired
    private CalendarSyncHistoryRepository calendarSyncHistoryRepository;

    @Autowired
    private TokenEncryptionService tokenEncryptionService;

    @MockitoBean
    private StringRedisTemplate redis;

    @MockitoBean
    private CalendarProviderRegistry providerRegistry;

    private final CalendarProviderService googleProvider = mock(CalendarProviderService.class);

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User primaryUser;
    private String primaryToken;
    private Calendar primaryCalendar;

    private User otherUser;
    private String otherToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        when(providerRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProvider);
        when(googleProvider.createEvent(anyString(), anyString(), any())).thenReturn("test-google-event");
        when(googleProvider.listEvents(anyString(), anyString(), any())).thenReturn(List.of());
        when(googleProvider.refreshAccessToken(anyString())).thenReturn(OAuthTokenResult.builder()
                .accessToken("refreshed-test-access-token")
                .refreshToken("refreshed-test-refresh-token")
                .expiresInSeconds(3600L)
                .providerAccountId("test-google-account").build());

        primaryUser = userRepository.save(User.builder()
                .name("Alex Recruiter")
                .email("alex.recruiter.m11@hirrapp.com")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.RECRUITER)
                .timezone("UTC")
                .active(true)
                .build());

        primaryToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(primaryUser));

        primaryCalendar = calendarRepository.save(Calendar.builder()
                .name("Alex Recruiting Primary")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(primaryUser)
                .timezone("UTC")
                .isPrimary(true)
                .isActive(true)
                .color("#2563EB")
                .build());

        otherUser = userRepository.save(User.builder()
                .name("Other Recruiter")
                .email("other.recruiter.m11@hirrapp.com")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.RECRUITER)
                .timezone("UTC")
                .active(true)
                .build());

        otherToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherUser));
    }

    // =========================================================================
    // 1. TIMEZONE MANAGEMENT & CONVERSIONS
    // =========================================================================

    @Test
    @DisplayName("Should retrieve default user timezone and supported timezones list")
    void testGetTimezoneAndSupported() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/timezone")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.timezone").value("UTC"))
                .andExpect(jsonPath("$.data.currentOffset").value("+00:00"));

        mockMvc.perform(get("/api/v1/calendar/timezone/supported")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[?(@.id == 'Asia/Kolkata')]").exists())
                .andExpect(jsonPath("$.data[?(@.id == 'America/New_York')]").exists());
    }

    @Test
    @DisplayName("Should update user preferred timezone with valid IANA timezone and reject invalid")
    void testUpdateTimezone() throws Exception {
        UpdateTimezoneRequest validReq = UpdateTimezoneRequest.builder()
                .timezone("Asia/Kolkata")
                .build();

        mockMvc.perform(put("/api/v1/calendar/timezone")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.data.currentOffset").value("+05:30"));

        // Reject invalid timezone
        UpdateTimezoneRequest invalidReq = UpdateTimezoneRequest.builder()
                .timezone("Invalid/Fictional_Zone")
                .build();

        mockMvc.perform(put("/api/v1/calendar/timezone")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should convert datetime across timezones and detect DST spring-forward gap and fall-back overlap")
    void testTimezoneConversionAndDstDetection() throws Exception {
        // Normal conversion: 2026-06-15T10:00:00 UTC to Asia/Kolkata (+05:30) -> 15:30:00
        TimezoneConversionRequest normalReq = TimezoneConversionRequest.builder()
                .sourceTimezone("UTC")
                .targetTimezone("Asia/Kolkata")
                .dateTime(LocalDateTime.of(2026, 6, 15, 10, 0, 0))
                .build();

        mockMvc.perform(post("/api/v1/calendar/timezone/convert")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(normalReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetDateTime").value("2026-06-15T15:30:00"))
                .andExpect(jsonPath("$.data.dstTransitionDetected").value(false));

        // DST Spring-forward gap in America/New_York: 2026-03-08T02:30:00 does not exist locally (clocks jump 2:00 -> 3:00)
        TimezoneConversionRequest gapReq = TimezoneConversionRequest.builder()
                .sourceTimezone("America/New_York")
                .targetTimezone("UTC")
                .dateTime(LocalDateTime.of(2026, 3, 8, 2, 30, 0))
                .build();

        mockMvc.perform(post("/api/v1/calendar/timezone/convert")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(gapReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dstTransitionDetected").value(true))
                .andExpect(jsonPath("$.data.transitionNote").isNotEmpty());

        // DST Fall-back overlap in America/New_York: 2026-11-01T01:30:00 occurs twice locally
        TimezoneConversionRequest overlapReq = TimezoneConversionRequest.builder()
                .sourceTimezone("America/New_York")
                .targetTimezone("UTC")
                .dateTime(LocalDateTime.of(2026, 11, 1, 1, 30, 0))
                .build();

        mockMvc.perform(post("/api/v1/calendar/timezone/convert")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overlapReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dstTransitionDetected").value(true))
                .andExpect(jsonPath("$.data.transitionNote").isNotEmpty());
    }

    // =========================================================================
    // 2. OAUTH & CONNECTION MANAGEMENT
    // =========================================================================

    @Test
    @DisplayName("Should initiate OAuth authorization flow and handle provider callback")
    void testOAuthInitiateAndCallback() throws Exception {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))).thenReturn(true);
        when(values.getAndDelete(anyString())).thenAnswer(invocation -> primaryUser.getId() + ":GOOGLE");
        when(googleProvider.buildAuthorizationUrl(anyString(), isNull())).thenReturn("https://accounts.google.com/test-calendar-consent");
        when(googleProvider.exchangeAuthorizationCode(eq("test-auth-code-12345"), isNull())).thenReturn(
                OAuthTokenResult.builder().accessToken("test-access-token")
                        .refreshToken("test-refresh-token").expiresInSeconds(3600L)
                        .providerAccountId("test-google-account").build());
        // Initiate Google connect
        org.springframework.test.web.servlet.MvcResult result = mockMvc.perform(get("/api/v1/calendar/GOOGLE/connect")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.state").isNotEmpty())
                .andReturn();

        String state = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.state");

        // Handle callback
        mockMvc.perform(get("/api/v1/calendar/GOOGLE/callback")
                        .header("Authorization", "Bearer " + primaryToken)
                        .param("code", "test-auth-code-12345")
                        .param("state", state))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data.status").value("CONNECTED"))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist()) // Never expose token!
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());
    }

    @Test
    @DisplayName("Should list connections, select calendar, and update sync settings")
    void testConnectionManagementAndSettings() throws Exception {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .providerAccountId("alex.gcal@gmail.com")
                .accessToken(tokenEncryptionService.encrypt("valid-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("valid-refresh-token"))
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .tokenExpiresAt(LocalDateTime.now().plusHours(1))
                .syncEnabled(true)
                .inboundSyncEnabled(false)
                .syncIntervalMinutes(30)
                .build());

        // Get connections
        mockMvc.perform(get("/api/v1/calendar/connections")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(connection.getId()))
                .andExpect(jsonPath("$.data[0].provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data[0].syncEnabled").value(true));

        // Update settings
        UpdateConnectionSettingsRequest settingsReq = UpdateConnectionSettingsRequest.builder()
                .syncEnabled(true)
                .inboundSyncEnabled(true)
                .syncIntervalMinutes(15)
                .build();

        mockMvc.perform(put("/api/v1/calendar/connections/" + connection.getId() + "/settings")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(settingsReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inboundSyncEnabled").value(true))
                .andExpect(jsonPath("$.data.syncIntervalMinutes").value(15));

        // Disconnect
        mockMvc.perform(delete("/api/v1/calendar/connections/" + connection.getId())
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk());

        CalendarConnection updated = calendarConnectionRepository.findById(connection.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarConnectionStatus.DISCONNECTED);
        assertThat(updated.getAccessToken()).isNull();
    }

    // =========================================================================
    // 3. EVENT SYNCHRONIZATION & HISTORY
    // =========================================================================

    @Test
    @DisplayName("Should sync calendar event to provider, prevent duplicate mappings, and export ICS")
    void testCalendarEventSyncAndIcs() throws Exception {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .providerAccountId("alex.gcal@gmail.com")
                .accessToken(tokenEncryptionService.encrypt("valid-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("valid-refresh-token"))
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .tokenExpiresAt(LocalDateTime.now().plusHours(1))
                .syncEnabled(true)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Architecture Technical Discussion")
                .description("Synchronizing to Google Calendar")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(1).withHour(11).withMinute(0))
                .endTime(LocalDateTime.now().plusDays(1).withHour(12).withMinute(0))
                .location("Virtual Room A")
                .timezone("UTC")
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(primaryUser)
                .build());

        // First sync: creates external event mapping
        mockMvc.perform(post("/api/v1/calendar/events/" + event.getId() + "/sync")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eventId").value(event.getId()))
                .andExpect(jsonPath("$.data.syncStatus").value("SYNCED"))
                .andExpect(jsonPath("$.data.externalEventId").isNotEmpty());

        List<ExternalCalendarEvent> mappings = externalCalendarEventRepository.findByEventId(event.getId());
        assertThat(mappings).hasSize(1);
        String externalEventId = mappings.get(0).getExternalEventId();

        // Second sync (idempotency & duplicate prevention): updates existing mapping rather than creating new one
        mockMvc.perform(post("/api/v1/calendar/events/" + event.getId() + "/sync")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.externalEventId").value(externalEventId));

        assertThat(externalCalendarEventRepository.findByEventId(event.getId())).hasSize(1);

        // Get sync status
        mockMvc.perform(get("/api/v1/calendar/events/" + event.getId() + "/sync-status")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.syncStatus").value("SYNCED"));

        // Export ICS
        mockMvc.perform(get("/api/v1/calendar/events/" + event.getId() + "/ics")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/calendar; charset=utf-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BEGIN:VCALENDAR")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUMMARY:Architecture Technical Discussion")));
    }

    @Test
    @DisplayName("Should execute manual trigger sync, import inbound external events, and record sync history")
    void testTriggerSyncAndHistory() throws Exception {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .providerAccountId("alex.gcal@gmail.com")
                .accessToken(tokenEncryptionService.encrypt("valid-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("valid-refresh-token"))
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .tokenExpiresAt(LocalDateTime.now().plusHours(1))
                .syncEnabled(true)
                .inboundSyncEnabled(true)
                .build());

        // Trigger manual sync
        mockMvc.perform(post("/api/v1/calendar/connections/" + connection.getId() + "/sync")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.eventsSynced").isNumber());

        // Verify sync history recorded
        mockMvc.perform(get("/api/v1/calendar/connections/" + connection.getId() + "/history")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].connectionId").value(connection.getId()))
                .andExpect(jsonPath("$.data[0].status").value("SUCCESS"));

        mockMvc.perform(get("/api/v1/calendar/sync/history")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("Should automatically refresh expired access token before synchronization")
    void testAutomaticTokenRefreshOnExpiredToken() throws Exception {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .providerAccountId("alex.gcal@gmail.com")
                .accessToken(tokenEncryptionService.encrypt("expired-access-token"))
                .refreshToken(tokenEncryptionService.encrypt("valid-refresh-token"))
                .selectedCalendarId("primary")
                .tokenExpiresAt(LocalDateTime.now().minusMinutes(10)) // Expired!
                .syncEnabled(true)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Meeting Needing Token Refresh")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(primaryUser)
                .build());

        mockMvc.perform(post("/api/v1/calendar/events/" + event.getId() + "/sync")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.syncStatus").value("SYNCED"));

        CalendarConnection reloaded = calendarConnectionRepository.findById(connection.getId()).orElseThrow();
        assertThat(reloaded.getTokenExpiresAt()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("Should enforce tenant isolation and deny cross-user connection access")
    void testTenantIsolationAndUnauthorizedAccess() throws Exception {
        CalendarConnection connection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .accessToken(tokenEncryptionService.encrypt("valid-token"))
                .build());

        // otherUser tries to trigger sync or view history of primaryUser's connection -> 404 Not Found
        mockMvc.perform(post("/api/v1/calendar/connections/" + connection.getId() + "/sync")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/calendar/connections/" + connection.getId() + "/history")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should handle provider webhooks with handshake validation")
    void testProviderWebhooks() throws Exception {
        // Microsoft Graph webhook handshake: echo back validationToken
        mockMvc.perform(post("/api/calendar/webhooks/MICROSOFT")
                        .param("validationToken", "test-ms-validation-token-abc"))
                .andExpect(status().isOk())
                .andExpect(content().string("test-ms-validation-token-abc"));

        // Google push notification
        mockMvc.perform(post("/api/calendar/webhooks/GOOGLE")
                        .header("X-Goog-Channel-ID", "channel-xyz")
                        .header("X-Goog-Resource-State", "exists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));
    }
}
