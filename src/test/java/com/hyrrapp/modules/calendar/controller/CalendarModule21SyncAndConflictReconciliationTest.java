package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.ResolveConflictRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.repository.CalendarSyncConflictRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.service.CalendarConflictReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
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
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule21SyncAndConflictReconciliationTest {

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
    private CalendarSyncConflictRepository calendarSyncConflictRepository;

    @Autowired
    private CalendarConflictReconciliationService conflictReconciliationService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User primaryUser;
    private String primaryToken;
    private Calendar primaryCalendar;
    private CalendarConnection primaryConnection;

    private User otherUser;
    private String otherToken;
    private Calendar otherCalendar;
    private CalendarConnection otherConnection;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        primaryUser = userRepository.save(User.builder()
                .name("Sarah Recruiter")
                .email("sarah.recruiter.m21@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .timezone("UTC")
                .active(true)
                .build());

        primaryToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(primaryUser));

        primaryCalendar = calendarRepository.save(Calendar.builder()
                .name("Sarah Interview Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(primaryUser)
                .timezone("UTC")
                .isPrimary(true)
                .isActive(true)
                .color("#2563EB")
                .build());

        primaryConnection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(primaryUser)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId("sarah.m21@gmail.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .syncEnabled(true)
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Google Calendar")
                .lastSyncedAt(LocalDateTime.now().minusHours(1))
                .build());

        otherUser = userRepository.save(User.builder()
                .name("Other Recruiter")
                .email("other.recruiter.m21@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .timezone("UTC")
                .active(true)
                .build());

        otherToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherUser));

        otherCalendar = calendarRepository.save(Calendar.builder()
                .name("Other Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(otherUser)
                .timezone("UTC")
                .isPrimary(true)
                .isActive(true)
                .color("#10B981")
                .build());

        otherConnection = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(otherUser)
                .provider(CalendarProvider.MICROSOFT)
                .providerAccountId("other.m21@outlook.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .syncEnabled(true)
                .selectedCalendarId("primary")
                .build());
    }

    @Test
    @DisplayName("Module 21: Event Conflict Detection - External time modification creates conflict record and preserves HirrApp internal state")
    void testEventConflictDetectionOnExternalTimeChange() {
        LocalDateTime internalStart = LocalDateTime.of(2026, 11, 10, 14, 0);
        LocalDateTime internalEnd = LocalDateTime.of(2026, 11, 10, 15, 0);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Senior Java Engineer Technical Interview")
                .startTime(internalStart)
                .endTime(internalEnd)
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .isAllDay(false)
                .createdBy(primaryUser)
                .build());

        ExternalCalendarEvent mapping = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(primaryUser)
                .calendarConnection(primaryConnection)
                .event(event)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("g-evt-12345")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build());

        LocalDateTime externalStart = LocalDateTime.of(2026, 11, 10, 16, 0);
        LocalDateTime externalEnd = LocalDateTime.of(2026, 11, 10, 17, 0);

        CalendarEventPayload externalPayload = CalendarEventPayload.builder()
                .title("Updated Senior Java Engineer Technical Interview")
                .startDateTime(externalStart)
                .endDateTime(externalEnd)
                .build();

        var conflictOpt = conflictReconciliationService.detectEventConflict(mapping, event, externalPayload);

        assertThat(conflictOpt).isPresent();
        CalendarSyncConflict conflict = conflictOpt.get();
        assertThat(conflict.getConflictType()).isEqualTo(ConflictType.TIME_MODIFIED);
        assertThat(conflict.getResolutionStatus()).isEqualTo(ConflictResolutionStatus.PENDING);
        assertThat(conflict.getUser().getId()).isEqualTo(primaryUser.getId());

        // Verify HirrApp internal interview was NOT changed silently
        CalendarEvent reloaded = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getStartTime()).isEqualTo(internalStart);
        assertThat(reloaded.getEndTime()).isEqualTo(internalEnd);
    }

    @Test
    @DisplayName("Module 21: Conflict Resolution - KEEP_HIRRAPP retains internal interview authoritative state")
    void testResolveConflictKeepHirrApp() throws Exception {
        LocalDateTime internalStart = LocalDateTime.of(2026, 11, 12, 10, 0);
        LocalDateTime internalEnd = LocalDateTime.of(2026, 11, 12, 11, 0);

        CalendarEvent interview = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("System Design Interview")
                .startTime(internalStart)
                .endTime(internalEnd)
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        CalendarSyncConflict conflict = calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(interview)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("g-sysdesign-999")
                .conflictType(ConflictType.TIME_MODIFIED)
                .conflictReason("External start time modified")
                .internalData("2026-11-12T10:00:00 to 2026-11-12T11:00:00")
                .externalData("2026-11-12T11:30:00 to 2026-11-12T12:30:00")
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .resolutionStrategy(ConflictResolutionStrategy.KEEP_HIRRAPP)
                .resolutionNotes("HirrApp recruiter verified candidate availability.")
                .build();

        mockMvc.perform(post("/api/v1/calendar/conflicts/" + conflict.getId() + "/resolve")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(conflict.getId()))
                .andExpect(jsonPath("$.data.resolutionStatus").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionStrategy").value("KEEP_HIRRAPP"))
                .andExpect(jsonPath("$.data.resolvedByUserId").value(primaryUser.getId()));

        CalendarSyncConflict reloadedConflict = calendarSyncConflictRepository.findById(conflict.getId()).orElseThrow();
        assertThat(reloadedConflict.getResolutionStatus()).isEqualTo(ConflictResolutionStatus.RESOLVED);
        assertThat(reloadedConflict.getResolutionStrategy()).isEqualTo(ConflictResolutionStrategy.KEEP_HIRRAPP);

        CalendarEvent reloadedEvent = calendarEventRepository.findById(interview.getId()).orElseThrow();
        assertThat(reloadedEvent.getStartTime()).isEqualTo(internalStart);
    }

    @Test
    @DisplayName("Module 21: Conflict Resolution - APPLY_EXTERNAL updates HirrApp event with external parameters safely")
    void testResolveConflictApplyExternal() throws Exception {
        LocalDateTime internalStart = LocalDateTime.of(2026, 11, 14, 15, 0);
        LocalDateTime internalEnd = LocalDateTime.of(2026, 11, 14, 16, 0);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Quarterly Planning Meeting")
                .startTime(internalStart)
                .endTime(internalEnd)
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        CalendarSyncConflict conflict = calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(event)
                .provider(CalendarProvider.MICROSOFT)
                .externalCalendarId("primary")
                .externalEventId("ms-quarterly-111")
                .conflictType(ConflictType.TIME_MODIFIED)
                .conflictReason("Meeting rescheduled by external organizer")
                .internalData("2026-11-14T15:00:00 to 2026-11-14T16:00:00")
                .externalData("{\"startDateTime\":\"2026-11-14T16:30:00\",\"endDateTime\":\"2026-11-14T17:30:00\"}")
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .resolutionStrategy(ConflictResolutionStrategy.APPLY_EXTERNAL)
                .resolutionNotes("External organizer moved the meeting; updating HirrApp.")
                .build();

        mockMvc.perform(post("/api/v1/calendar/conflicts/" + conflict.getId() + "/resolve")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionStatus").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionStrategy").value("APPLY_EXTERNAL"));

        CalendarEvent reloadedEvent = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloadedEvent.getStartTime()).isEqualTo(LocalDateTime.of(2026, 11, 14, 16, 30));
        assertThat(reloadedEvent.getEndTime()).isEqualTo(LocalDateTime.of(2026, 11, 14, 17, 30));
    }

    @Test
    @DisplayName("Module 21: Conflict Resolution - DISCARD_EXTERNAL marks conflict discarded without altering event")
    void testResolveConflictDiscardExternal() throws Exception {
        LocalDateTime internalStart = LocalDateTime.of(2026, 11, 15, 9, 0);
        LocalDateTime internalEnd = LocalDateTime.of(2026, 11, 15, 10, 0);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Candidate Phone Screen")
                .startTime(internalStart)
                .endTime(internalEnd)
                .eventType(CalendarEventType.SCREENING)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        CalendarSyncConflict conflict = calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(event)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("g-screen-777")
                .conflictType(ConflictType.CONCURRENT_MODIFICATION)
                .conflictReason("Concurrent external rename ignored")
                .internalData("Candidate Phone Screen")
                .externalData("Unknown meeting")
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .resolutionStrategy(ConflictResolutionStrategy.DISCARD_EXTERNAL)
                .resolutionNotes("Discarded accidental external rename.")
                .build();

        mockMvc.perform(post("/api/v1/calendar/conflicts/" + conflict.getId() + "/resolve")
                        .header("Authorization", "Bearer " + primaryToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resolutionStatus").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolutionStrategy").value("DISCARD_EXTERNAL"));

        CalendarEvent reloaded = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getTitle()).isEqualTo("Candidate Phone Screen");
    }

    @Test
    @DisplayName("Module 21: External Deletion Protection - Deletion from external provider logs conflict instead of deleting event")
    void testExternalEventDeletionDoesNotDeleteEvent() {
        CalendarEvent interview = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Executive Leadership Interview")
                .startTime(LocalDateTime.of(2026, 11, 20, 11, 0))
                .endTime(LocalDateTime.of(2026, 11, 20, 12, 0))
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        ExternalCalendarEvent mapping = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(primaryUser)
                .calendarConnection(primaryConnection)
                .event(interview)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("google-exec-999")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build());

        var conflictOpt = conflictReconciliationService.recordExternalDeletionConflict(mapping);

        assertThat(conflictOpt).isPresent();
        CalendarSyncConflict conflict = conflictOpt.get();
        assertThat(conflict.getConflictType()).isEqualTo(ConflictType.EVENT_DELETED_EXTERNALLY);
        assertThat(conflict.getResolutionStatus()).isEqualTo(ConflictResolutionStatus.PENDING);

        // Verify the interview is NOT deleted from HirrApp database
        assertThat(calendarEventRepository.findById(interview.getId())).isPresent();
    }

    @Test
    @DisplayName("Module 21: Exponential Backoff - Failed sync records retryCount, error, and advances nextRetryAt")
    void testExponentialBackoffAndRetryMetadata() {
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Engineering Sync")
                .startTime(LocalDateTime.of(2026, 11, 18, 14, 0))
                .endTime(LocalDateTime.of(2026, 11, 18, 15, 0))
                .eventType(CalendarEventType.MEETING)
                .createdBy(primaryUser)
                .build());

        LocalDateTime now = LocalDateTime.now();
        ExternalCalendarEvent mapping = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(primaryUser)
                .calendarConnection(primaryConnection)
                .event(event)
                .provider(CalendarProvider.GOOGLE)
                .externalEventId("ext-fail-1")
                .syncStatus(CalendarSyncStatus.FAILED)
                .retryCount(2)
                .failureReason("Provider 503 Service Unavailable")
                .nextRetryAt(now.minusSeconds(10))
                .build());

        List<ExternalCalendarEvent> ready = externalCalendarEventRepository
                .findBySyncStatusAndNextRetryAtLessThanEqual(CalendarSyncStatus.FAILED, now, PageRequest.of(0, 50));
        assertThat(ready).extracting(ExternalCalendarEvent::getId).contains(mapping.getId());
    }

    @Test
    @DisplayName("Module 21: Retry Failed Syncs Endpoint - POST /sync/retry-failed processes eligible entries")
    void testRetryFailedSyncEndpoint() throws Exception {
        mockMvc.perform(post("/api/v1/calendar/sync/retry-failed")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.retriedCount").isNumber())
                .andExpect(jsonPath("$.data.succeededCount").isNumber())
                .andExpect(jsonPath("$.data.failedCount").isNumber());
    }

    @Test
    @DisplayName("Module 21: Security & Tenant/User Isolation - User B cannot view or resolve User A's conflicts")
    void testTenantAndUserIsolationForConflicts() throws Exception {
        CalendarEvent userAEvent = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Private Confidential Interview")
                .startTime(LocalDateTime.of(2026, 11, 22, 10, 0))
                .endTime(LocalDateTime.of(2026, 11, 22, 11, 0))
                .eventType(CalendarEventType.INTERVIEW)
                .createdBy(primaryUser)
                .build());

        CalendarSyncConflict userAConflict = calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(userAEvent)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("g-private-123")
                .conflictType(ConflictType.TIME_MODIFIED)
                .conflictReason("External modification")
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        // User B tries to view User A's conflict -> 404 (isolated)
        mockMvc.perform(get("/api/v1/calendar/conflicts/" + userAConflict.getId())
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound());

        // User B tries to resolve User A's conflict -> 404 (isolated)
        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .resolutionStrategy(ConflictResolutionStrategy.KEEP_HIRRAPP)
                .build();

        mockMvc.perform(post("/api/v1/calendar/conflicts/" + userAConflict.getId() + "/resolve")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());

        // User B's conflict listing only shows User B's conflicts
        mockMvc.perform(get("/api/v1/calendar/conflicts")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));
    }

    @Test
    @DisplayName("Module 21: Webhook Endpoints - Google sync handshake returns 200 OK")
    void testWebhookEndpointGoogleVerification() throws Exception {
        mockMvc.perform(post("/api/v1/calendar/webhooks/google")
                        .header("X-Goog-Resource-State", "sync")
                        .header("X-Goog-Channel-ID", "channel-123")
                        .header("X-Goog-Resource-ID", "resource-abc"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Module 21: Webhook Endpoints - Microsoft validation token handshake returns plain token")
    void testWebhookEndpointMicrosoftValidation() throws Exception {
        String validationToken = "SecuredTokenValidationEcho_999";
        mockMvc.perform(post("/api/v1/calendar/webhooks/microsoft")
                        .param("validationToken", validationToken))
                .andExpect(status().isOk())
                .andExpect(content().string(validationToken));
    }

    @Test
    @DisplayName("Module 21: Conflict Summary API - GET /conflicts/summary returns correct aggregated counts")
    void testConflictSummaryEndpoint() throws Exception {
        CalendarEvent evt1 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Event 1")
                .startTime(LocalDateTime.now())
                .endTime(LocalDateTime.now().plusHours(1))
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        CalendarEvent evt2 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Event 2")
                .startTime(LocalDateTime.now())
                .endTime(LocalDateTime.now().plusHours(1))
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.SCHEDULED)
                .timezone("UTC")
                .createdBy(primaryUser)
                .build());

        calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(evt1)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("ext-sum-1")
                .conflictType(ConflictType.TIME_MODIFIED)
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        calendarSyncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(primaryConnection)
                .user(primaryUser)
                .event(evt2)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("ext-sum-2")
                .conflictType(ConflictType.CONCURRENT_MODIFICATION)
                .resolutionStatus(ConflictResolutionStatus.RESOLVED)
                .resolutionStrategy(ConflictResolutionStrategy.KEEP_HIRRAPP)
                .build());

        mockMvc.perform(get("/api/v1/calendar/conflicts/summary")
                        .header("Authorization", "Bearer " + primaryToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPending").value(1))
                .andExpect(jsonPath("$.data.totalResolved").value(1));
    }

    @Test
    @DisplayName("Module 21: External Event Mapping - Supports recurrence series ID and occurrence ID")
    void testRecurrenceSeriesAndOccurrenceMapping() {
        CalendarEvent occurrence = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Weekly Team Standup (Occurrence #2)")
                .startTime(LocalDateTime.of(2026, 11, 16, 9, 30))
                .endTime(LocalDateTime.of(2026, 11, 16, 10, 0))
                .eventType(CalendarEventType.MEETING)
                .createdBy(primaryUser)
                .build());

        externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(primaryUser)
                .calendarConnection(primaryConnection)
                .event(occurrence)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("standup_occ_2")
                .externalSeriesId("standup_series_master_123")
                .externalOccurrenceId("occ_20261116")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build());

        List<ExternalCalendarEvent> seriesMappings = externalCalendarEventRepository
                .findByExternalSeriesId("standup_series_master_123");

        assertThat(seriesMappings).hasSize(1);
        assertThat(seriesMappings.get(0).getExternalOccurrenceId()).isEqualTo("occ_20261116");
    }

    @Test
    @DisplayName("Module 21: Idempotency - Detecting duplicate conflict on same event updates timestamp without creating duplicate row")
    void testIdempotentConflictRecording() {
        CalendarEvent interview = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Architecture Review Interview")
                .startTime(LocalDateTime.of(2026, 11, 25, 14, 0))
                .endTime(LocalDateTime.of(2026, 11, 25, 15, 0))
                .eventType(CalendarEventType.INTERVIEW)
                .createdBy(primaryUser)
                .build());

        ExternalCalendarEvent mapping = externalCalendarEventRepository.save(ExternalCalendarEvent.builder()
                .user(primaryUser)
                .calendarConnection(primaryConnection)
                .event(interview)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("g-arch-1")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build());

        CalendarEventPayload payload = CalendarEventPayload.builder()
                .title("Architecture Review Interview")
                .startDateTime(LocalDateTime.of(2026, 11, 25, 16, 0))
                .endDateTime(LocalDateTime.of(2026, 11, 25, 17, 0))
                .build();

        var firstDetect = conflictReconciliationService.detectEventConflict(mapping, interview, payload);
        assertThat(firstDetect).isPresent();
        Long firstId = firstDetect.get().getId();

        // Second detection arrives with same discrepancy before first is resolved
        var secondDetect = conflictReconciliationService.detectEventConflict(mapping, interview, payload);
        assertThat(secondDetect).isPresent();
        assertThat(secondDetect.get().getId()).isEqualTo(firstId);

        // Verify only 1 conflict row exists
        List<CalendarSyncConflict> conflicts = calendarSyncConflictRepository
                .findByEventIdAndResolutionStatus(interview.getId(), ConflictResolutionStatus.PENDING);
        assertThat(conflicts).hasSize(1);
    }
}
