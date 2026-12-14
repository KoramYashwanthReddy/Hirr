package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.CalendarScheduleConflictException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CreateCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.UpdateCalendarEventRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.health.CalendarHealthIndicator;
import com.hyrrapp.modules.calendar.metrics.CalendarOperationalMetrics;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarDegradationService;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule25ScalabilityAndDisasterRecoveryTest {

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
    private CalendarReminderRepository reminderRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private CalendarReminderScheduler reminderScheduler;

    @Autowired
    private CalendarDegradationService degradationService;

    @Autowired
    private CalendarOperationalMetrics operationalMetrics;

    @Autowired
    private CalendarHealthIndicator healthIndicator;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User companyAdmin;
    private String adminToken;

    private User recruiter;
    private String recruiterToken;

    private Company company;
    private Calendar primaryCalendar;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        company = companyRepository.save(Company.builder()
                .name("SRE Reliability Corp " + UUID.randomUUID())
                .domain("sre-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        companyAdmin = userRepository.save(User.builder()
                .firstName("SRE")
                .lastName("Admin")
                .name("SRE Admin")
                .email("sre.admin." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        adminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdmin));

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(companyAdmin)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        recruiter = userRepository.save(User.builder()
                .firstName("Scheduling")
                .lastName("Lead")
                .name("Scheduling Lead")
                .email("sched.lead." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());
        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(recruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        primaryCalendar = calendarRepository.save(Calendar.builder()
                .name("Main Scheduling Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(company)
                .ownerUser(companyAdmin)
                .timezone("UTC")
                .isPrimary(true)
                .build());
    }

    @Test
    @DisplayName("1. High concurrency booking: idempotency key prevents duplicate appointments")
    void testHighConcurrency_idempotencyKeyPreventsDuplicateBookings() {
        String idempKey = "idemp-booking-" + UUID.randomUUID();
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CreateCalendarEventRequest req1 = CreateCalendarEventRequest.builder()
                .title("High-Volume Screen Session 1")
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .eventType(CalendarEventType.INTERVIEW)
                .idempotencyKey(idempKey)
                .build();

        var firstResult = calendarEventService.createEvent(primaryCalendar.getId(), req1, recruiter.getEmail());
        assertThat(firstResult).isNotNull();
        assertThat(firstResult.getId()).isNotNull();

        // Duplicate request with the identical idempotency key
        CreateCalendarEventRequest req2 = CreateCalendarEventRequest.builder()
                .title("High-Volume Screen Session 1 (Retry)")
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .eventType(CalendarEventType.INTERVIEW)
                .idempotencyKey(idempKey)
                .build();

        var secondResult = calendarEventService.createEvent(primaryCalendar.getId(), req2, recruiter.getEmail());

        // Must return the exact same event ID without creating duplicate
        assertThat(secondResult.getId()).isEqualTo(firstResult.getId());
    }

    @Test
    @DisplayName("2. Optimistic concurrency control: version increments on event modification")
    void testOptimisticLocking_versionIncrementOnUpdate() {
        LocalDateTime start = LocalDateTime.now().plusDays(4);
        LocalDateTime end = start.plusHours(1);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(primaryCalendar)
                .title("Pre-Screen Interview")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .startTime(start)
                .endTime(end)
                .createdBy(companyAdmin)
                .build());

        long initialVersion = event.getVersion();

        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Updated Pre-Screen Interview (Versioned)")
                .build();

        var updatedDto = calendarEventService.updateEvent(event.getId(), updateReq, recruiter.getEmail());
        assertThat(updatedDto.getTitle()).isEqualTo("Updated Pre-Screen Interview (Versioned)");

        CalendarEvent reloaded = calendarEventRepository.findById(event.getId()).orElseThrow();
        assertThat(reloaded.getVersion()).isGreaterThan(initialVersion);
    }

    @Test
    @DisplayName("3. Scheduling conflict detection: overlapping time slot throws conflict exception")
    void testSchedulingConflict_concurrentOverlapRejected() {
        LocalDateTime start = LocalDateTime.now().plusDays(5).withHour(14).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        // First booking
        CreateCalendarEventRequest req1 = CreateCalendarEventRequest.builder()
                .title("Technical Interview A")
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .eventType(CalendarEventType.INTERVIEW)
                .build();
        calendarEventService.createEvent(primaryCalendar.getId(), req1, recruiter.getEmail());

        // Conflicting booking on the same calendar and overlapping time
        CreateCalendarEventRequest req2 = CreateCalendarEventRequest.builder()
                .title("Technical Interview B (Conflict)")
                .startTime(start.plusMinutes(15))
                .endTime(end.plusMinutes(15))
                .timezone("UTC")
                .eventType(CalendarEventType.INTERVIEW)
                .build();

        assertThatThrownBy(() -> calendarEventService.createEvent(primaryCalendar.getId(), req2, recruiter.getEmail()))
                .isInstanceOf(CalendarScheduleConflictException.class);
    }

    @Test
    @DisplayName("4. Background job durability: stale PROCESSING reminders are recovered to RETRY_PENDING")
    void testReminderScheduler_recoversStaleProcessingReminders() {
        CalendarReminder staleReminder = reminderRepository.save(CalendarReminder.builder()
                .user(companyAdmin)
                .channel(CalendarReminderChannel.IN_APP)
                .status(CalendarReminderStatus.PROCESSING)
                .reminderMinutesBefore(15)
                .remindAt(LocalDateTime.now().minusMinutes(20))
                .lastAttemptAt(LocalDateTime.now().minusMinutes(10)) // Stale attempt (> 5 min)
                .idempotencyKey("stale-rem-" + System.nanoTime())
                .scheduleVersion(1)
                .build());

        int recoveredCount = reminderScheduler.recoverStaleProcessingReminders();
        assertThat(recoveredCount).isGreaterThanOrEqualTo(1);

        CalendarReminder reloaded = reminderRepository.findById(staleReminder.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CalendarReminderStatus.RETRY_PENDING);
        assertThat(reloaded.getNextRetryAt()).isNotNull();
    }

    @Test
    @DisplayName("5. Graceful degradation: Circuit breaker trips to OPEN after threshold failures and protects threads")
    void testCircuitBreaker_tripsToOpenAfterThresholdFailures() {
        degradationService.resetCircuitBreaker(CalendarProvider.GOOGLE);
        assertThat(degradationService.canExecuteExternalCall(CalendarProvider.GOOGLE)).isTrue();

        // Simulate 5 consecutive provider outages
        for (int i = 0; i < 5; i++) {
            degradationService.recordFailure(CalendarProvider.GOOGLE, "HTTP 503 Service Unavailable");
        }

        // Fast-fail: Circuit should now be OPEN
        assertThat(degradationService.canExecuteExternalCall(CalendarProvider.GOOGLE)).isFalse();
        var statuses = degradationService.getCircuitBreakerStatuses();
        assertThat(statuses.get(CalendarProvider.GOOGLE).getState()).isEqualTo("CIRCUIT_OPEN");
        assertThat(operationalMetrics.getCircuitBreakerState()).isEqualTo(1);

        // Reset
        degradationService.resetCircuitBreaker(CalendarProvider.GOOGLE);
        assertThat(degradationService.canExecuteExternalCall(CalendarProvider.GOOGLE)).isTrue();
    }

    @Test
    @DisplayName("6. Disaster Recovery plan: verifies RTO (15m), RPO (5m), and critical tables")
    void testDisasterRecoveryPlan_containsTargetRtoAndRpo() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/operations/dr/plan")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("X-Company-ID", company.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetRtoMinutes").value(15))
                .andExpect(jsonPath("$.data.targetRpoMinutes").value(5))
                .andExpect(jsonPath("$.data.disasterRecoveryTier").value("TIER_1_CRITICAL"))
                .andExpect(jsonPath("$.data.criticalTables", hasItems("calendars", "calendar_events", "calendar_reminders")));
    }

    @Test
    @DisplayName("7. Backup verification integrity check: evaluates referential integrity and zero orphans")
    void testBackupIntegrityVerification_validatesReferentialIntegrity() throws Exception {
        mockMvc.perform(post("/api/v1/calendar/operations/dr/verify-backup")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("X-Company-ID", company.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.referentialIntegrityCheck").value(true))
                .andExpect(jsonPath("$.data.orphanedEventsCount").value(0))
                .andExpect(jsonPath("$.data.estimatedRtoMinutes", lessThanOrEqualTo(15)));
    }

    @Test
    @DisplayName("8. Disaster Recovery simulation: executes database failover steps and outcome validation")
    void testDisasterRecoverySimulation_executesFailoverSteps() throws Exception {
        mockMvc.perform(post("/api/v1/calendar/operations/dr/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("X-Company-ID", company.getId())
                        .param("scenario", "DATABASE_FAILOVER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scenario").value("DATABASE_FAILOVER"))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.stepsExecuted", hasSize(greaterThan(3))));
    }

    @Test
    @DisplayName("9. Operational health dashboard: returns SRE health, queue backlog, and circuit breakers")
    void testOperationalHealthDashboard_reportsHealthDimensions() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/operations/health")
                        .header("Authorization", "Bearer " + adminToken)
                        .header("X-Company-ID", company.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operationalStatus", isIn(List.of("OPERATIONAL", "DEGRADED"))))
                .andExpect(jsonPath("$.data.targetRtoMinutes").value(15))
                .andExpect(jsonPath("$.data.targetRpoMinutes").value(5))
                .andExpect(jsonPath("$.data.circuitBreakers", notNullValue()));
    }

    @Test
    @DisplayName("10. Actuator CalendarHealthIndicator: reports health status and DR metrics")
    void testActuatorHealthIndicator_reportsOperationalAndDegradedStates() {
        Health health = healthIndicator.health();
        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isIn("UP", "DEGRADED");
        assertThat(health.getDetails().get("subsystem")).isEqualTo("CALENDAR_AND_SCHEDULING");
        assertThat(health.getDetails().get("targetRtoMinutes")).isEqualTo(15);
        assertThat(health.getDetails().get("targetRpoMinutes")).isEqualTo(5);
    }

    @Test
    @DisplayName("11. Micrometer operational metrics: correctly records scheduling and sync telemetry")
    void testMicrometerMetrics_recordsSchedulingAndSyncMetrics() {
        operationalMetrics.recordEventCreated("INTERVIEW");
        operationalMetrics.recordSchedulingConflict("OVERLAP");
        operationalMetrics.recordSyncOperation("MICROSOFT", "SUCCESS");

        assertThat(operationalMetrics.getRegistry().find("calendar.events.created.total").counter()).isNotNull();
        assertThat(operationalMetrics.getRegistry().find("calendar.scheduling.conflicts.total").counter()).isNotNull();
        assertThat(operationalMetrics.getRegistry().find("calendar.sync.operations.total").counter()).isNotNull();
    }
}
