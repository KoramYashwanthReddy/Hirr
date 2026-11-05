package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CalendarViewsIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvc mockMvc;
    private User testUser;
    private String userToken;
    private Calendar userCalendar;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        testUser = userRepository.findByEmail("views.test.user@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Calendar Views Test User")
                        .firstName("Calendar")
                        .lastName("Views")
                        .email("views.test.user@hyrrapp.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build()));

        UserPrincipal principal = UserPrincipal.create(testUser);
        userToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(principal);

        userCalendar = calendarRepository.findByOwnerUserIdAndScope(testUser.getId(), CalendarScope.PERSONAL)
                .stream().findFirst()
                .orElseGet(() -> calendarRepository.save(Calendar.builder()
                        .name("Personal Calendar")
                        .ownerUser(testUser)
                        .scope(CalendarScope.PERSONAL)
                        .isPrimary(true)
                        .isActive(true)
                        .build()));
    }

    @Test
    @DisplayName("Module 05: Range retrieval handles overlapping events correctly")
    void testEventsOverlapRangeQuery() throws Exception {
        LocalDateTime baseTime = LocalDateTime.of(2026, 10, 15, 10, 0);

        // Event 1: starts before range (09:00), ends during range (11:00)
        CalendarEvent overlapStart = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Overlap Start Event")
                .startTime(baseTime.minusHours(1))
                .endTime(baseTime.plusHours(1))
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(testUser)
                .build());

        // Event 2: completely inside range (11:00 to 12:00)
        CalendarEvent insideRange = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Inside Range Event")
                .startTime(baseTime.plusHours(1))
                .endTime(baseTime.plusHours(2))
                .eventType(CalendarEventType.SCREENING)
                .status(CalendarEventStatus.CONFIRMED)
                .createdBy(testUser)
                .build());

        // Event 3: starts during range (13:00), ends after range (15:00)
        CalendarEvent overlapEnd = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Overlap End Event")
                .startTime(baseTime.plusHours(3))
                .endTime(baseTime.plusHours(5))
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(testUser)
                .build());

        // Event 4: outside range completely (16:00 to 17:00)
        CalendarEvent outsideRange = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Outside Range Event")
                .startTime(baseTime.plusHours(6))
                .endTime(baseTime.plusHours(7))
                .eventType(CalendarEventType.REMINDER)
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(testUser)
                .build());

        // Query range: 10:00 to 14:00 (baseTime to baseTime + 4h)
        String startParam = baseTime.toString();
        String endParam = baseTime.plusHours(4).toString();

        mockMvc.perform(get("/api/v1/calendars/" + userCalendar.getId() + "/events")
                        .param("start", startParam)
                        .param("end", endParam)
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$.data.content[*].title", hasItems(
                        "Overlap Start Event",
                        "Inside Range Event",
                        "Overlap End Event"
                )))
                .andExpect(jsonPath("$.data.content[*].title", not(hasItem("Outside Range Event"))));
    }

    @Test
    @DisplayName("Module 05: Unified events endpoint filters by type and status")
    void testUnifiedEventsFilteringByTypeAndStatus() throws Exception {
        LocalDateTime baseTime = LocalDateTime.of(2026, 11, 10, 10, 0);

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Special Interview Event")
                .startTime(baseTime)
                .endTime(baseTime.plusHours(1))
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(testUser)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(userCalendar)
                .title("Confirmed Screening Event")
                .startTime(baseTime.plusHours(2))
                .endTime(baseTime.plusHours(3))
                .eventType(CalendarEventType.SCREENING)
                .status(CalendarEventStatus.CONFIRMED)
                .createdBy(testUser)
                .build());

        // 1. Filter by type=INTERVIEW
        mockMvc.perform(get("/api/v1/calendars/events")
                        .param("start", baseTime.minusDays(1).toString())
                        .param("end", baseTime.plusDays(1).toString())
                        .param("type", "INTERVIEW")
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem("Special Interview Event")))
                .andExpect(jsonPath("$.data[*].title", not(hasItem("Confirmed Screening Event"))));

        // 2. Filter by status=CONFIRMED
        mockMvc.perform(get("/api/v1/calendars/events")
                        .param("start", baseTime.minusDays(1).toString())
                        .param("end", baseTime.plusDays(1).toString())
                        .param("status", "CONFIRMED")
                        .header("Authorization", userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].title", hasItem("Confirmed Screening Event")))
                .andExpect(jsonPath("$.data[*].title", not(hasItem("Special Interview Event"))));
    }

    @Test
    @DisplayName("Module 05: Static frontend assets contain required Month, Week, Day, Agenda & Grid features")
    void testFrontendAssetContents() throws Exception {
        Path jsPath = Paths.get("frontend/js/calendar/calendar-view.js");
        if (!Files.exists(jsPath)) {
            jsPath = Paths.get("src/main/resources/static/js/calendar/calendar-view.js");
        }
        if (!Files.exists(jsPath)) {
            jsPath = Paths.get("target/classes/static/js/calendar/calendar-view.js");
        }
        assertThat(Files.exists(jsPath)).isTrue();
        String jsContent = Files.readString(jsPath);

        // Verify Month View features
        assertThat(jsContent).contains("renderMonthGrid");
        assertThat(jsContent).contains("hyrr-cal-more-link");
        assertThat(jsContent).contains("openDayEventsPopover");

        // Verify Week View and Day View features
        assertThat(jsContent).contains("renderWeekGrid");
        assertThat(jsContent).contains("renderDayGrid");
        assertThat(jsContent).contains("calculateEventColumns");
        assertThat(jsContent).contains("hyrr-cal-now-line");
        assertThat(jsContent).contains("hyrr-cal-timegrid-slot");
        assertThat(jsContent).contains("openCreateEventModal");

        // Verify Agenda View features
        assertThat(jsContent).contains("renderAgendaView");
        assertThat(jsContent).contains("hyrr-cal-agenda-today-badge");

        // Verify Controls and Filters
        assertThat(jsContent).contains("hyrr-cal-filters-bar");
        assertThat(jsContent).contains("cal-search-input");
        assertThat(jsContent).contains("cal-type-filter");
        assertThat(jsContent).contains("cal-status-filter");
        assertThat(jsContent).contains("requestCounter");

        // Verify CSS tokens
        Path cssPath = Paths.get("frontend/css/calendar/shared-calendar.css");
        if (!Files.exists(cssPath)) {
            cssPath = Paths.get("src/main/resources/static/css/calendar/shared-calendar.css");
        }
        if (!Files.exists(cssPath)) {
            cssPath = Paths.get("target/classes/static/css/calendar/shared-calendar.css");
        }
        assertThat(Files.exists(cssPath)).isTrue();
        String cssContent = Files.readString(cssPath);

        assertThat(cssContent).contains(".hyrr-cal-filters-bar");
        assertThat(cssContent).contains(".hyrr-cal-timegrid-container");
        assertThat(cssContent).contains(".hyrr-cal-now-line");
        assertThat(cssContent).contains(".hyrr-cal-grid-event");
        assertThat(cssContent).contains(".hyrr-cal-more-link");
        assertThat(cssContent).contains(".hyrr-cal-agenda-today-badge");
    }
}
