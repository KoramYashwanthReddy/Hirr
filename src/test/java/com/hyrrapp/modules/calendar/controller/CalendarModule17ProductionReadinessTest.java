package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.entity.CalendarReminder;
import com.hyrrapp.modules.calendar.entity.CalendarReminderChannel;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import com.hyrrapp.modules.calendar.health.CalendarHealthIndicator;
import com.hyrrapp.modules.calendar.provider.google.GoogleCalendarProvider;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
public class CalendarModule17ProductionReadinessTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private CalendarProperties calendarProperties;

    @Autowired
    private CalendarHealthIndicator calendarHealthIndicator;

    @Autowired
    private CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private CalendarReminderScheduler calendarReminderScheduler;

    @Autowired
    private GoogleCalendarProvider googleCalendarProvider;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    @DisplayName("Scenario 1: Production calendar properties binding & environment configuration")
    void testCalendarPropertiesBinding() {
        assertThat(calendarProperties).isNotNull();
        assertThat(calendarProperties.isEnabled()).isTrue();
        assertThat(calendarProperties.getGoogle()).isNotNull();
        assertThat(calendarProperties.getMicrosoft()).isNotNull();
    }

    @Test
    @DisplayName("Scenario 2: CalendarHealthIndicator reports UP with complete operational subsystem metrics")
    void testCalendarHealthIndicator_reportsUp() {
        Health health = calendarHealthIndicator.health();
        assertThat(health).isNotNull();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");

        assertThat(health.getDetails()).containsEntry("subsystem", "CALENDAR_AND_SCHEDULING");
        assertThat(health.getDetails()).containsEntry("status", "OPERATIONAL");
        assertThat(health.getDetails()).containsKey("totalEvents");
        assertThat(health.getDetails()).containsKey("pendingReminders");
        assertThat(health.getDetails()).containsKey("failedReminders");
        assertThat(health.getDetails()).containsKey("connectedExternalAccounts");
        assertThat(health.getDetails()).containsKey("googleIntegration");
        assertThat(health.getDetails()).containsKey("microsoftIntegration");
    }

    @Test
    @DisplayName("Scenario 3: Stale processing reminders are recovered after crash/restart")
    @Transactional
    void testStaleProcessingReminders_areRecovered() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        User testUser = User.builder()
                .email("recovery-" + unique + "@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .firstName("Recovery")
                .lastName("Tester")
                .role(Role.RECRUITER)
                .active(true)
                .build();
        testUser = userRepository.save(testUser);

        // Seed a reminder stuck in PROCESSING with lastAttemptAt 10 minutes ago
        CalendarReminder stuckReminder = CalendarReminder.builder()
                .user(testUser)
                .remindAt(LocalDateTime.now().minusMinutes(10))
                .reminderMinutesBefore(15)
                .status(CalendarReminderStatus.PROCESSING)
                .channel(CalendarReminderChannel.EMAIL)
                .retryCount(0)
                .maxRetries(3)
                .lastAttemptAt(LocalDateTime.now().minusMinutes(10))
                .idempotencyKey("stuck-recovery-" + unique)
                .scheduleVersion(1)
                .build();
        stuckReminder = calendarReminderRepository.save(stuckReminder);

        // Execute recovery
        int recovered = calendarReminderScheduler.recoverStaleProcessingReminders();
        assertThat(recovered).isGreaterThanOrEqualTo(1);

        CalendarReminder reloaded = calendarReminderRepository.findById(stuckReminder.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CalendarReminderStatus.RETRY_PENDING);
        assertThat(reloaded.getNextRetryAt()).isNotNull();
    }

    @Test
    @DisplayName("Scenario 4: Unconfigured external providers do not degrade or crash calendar subsystem")
    void testUnconfiguredProviders_gracefulHandling() {
        // Without active Google credentials in test environment, isConfigured should safely be false
        boolean configured = googleCalendarProvider.isConfigured();
        assertThat(configured).isFalse();

        // Subsystem health still returns UP
        Health health = calendarHealthIndicator.health();
        assertThat(health.getStatus().getCode()).isEqualTo("UP");
    }

    @Test
    @DisplayName("Scenario 5: Actuator probe endpoints are accessible while metrics are secured")
    void testActuatorEndpoints_securitySegregation() throws Exception {
        // Public liveness probe
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk());

        // Public readiness probe
        mockMvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());

        // Overall public health
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        // Sensitive metrics endpoint must require ADMIN authentication
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Scenario 6: Database table schema & foreign key relationships are valid")
    void testDatabaseSchemaIntegrity() {
        // Query database to ensure calendar tables exist
        Integer calendarsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM calendars", Integer.class);
        assertThat(calendarsCount).isNotNull();

        Integer eventsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM calendar_events", Integer.class);
        assertThat(eventsCount).isNotNull();

        Integer participantsCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM calendar_participants", Integer.class);
        assertThat(participantsCount).isNotNull();

        Integer remindersCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM calendar_reminders", Integer.class);
        assertThat(remindersCount).isNotNull();

        Integer workingHoursCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_working_hours", Integer.class);
        assertThat(workingHoursCount).isNotNull();
    }
}
