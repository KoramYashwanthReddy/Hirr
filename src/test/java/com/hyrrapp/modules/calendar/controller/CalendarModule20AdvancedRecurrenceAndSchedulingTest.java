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
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule20AdvancedRecurrenceAndSchedulingTest {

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
    private CompanyHolidayRepository companyHolidayRepository;

    @Autowired
    private CompanySchedulingPolicyRepository companySchedulingPolicyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User adminA;
    private User adminB;
    private User regularUser;
    private String adminAToken;
    private String adminBToken;
    private String regularUserToken;

    private Company companyA;
    private Company companyB;
    private Calendar calA;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp Recurrence")
                .domain("acme-recurrence.com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Corp Recurrence")
                .domain("beta-recurrence.com")
                .status("ACTIVE")
                .build());

        adminA = userRepository.findByEmail("admin.a@acme-recurrence.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Admin A")
                        .firstName("Admin")
                        .lastName("A")
                        .email("admin.a@acme-recurrence.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build()));

        adminB = userRepository.findByEmail("admin.b@beta-recurrence.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Admin B")
                        .firstName("Admin")
                        .lastName("B")
                        .email("admin.b@beta-recurrence.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build()));

        regularUser = userRepository.findByEmail("user.regular@acme-recurrence.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Regular User")
                        .firstName("Regular")
                        .lastName("User")
                        .email("user.regular@acme-recurrence.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build()));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(adminA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(adminB)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(regularUser)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        adminAToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminA));
        adminBToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminB));
        regularUserToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));

        calA = calendarRepository.save(Calendar.builder()
                .name("Admin A Work Calendar")
                .ownerUser(adminA)
                .scope(CalendarScope.PERSONAL)
                .isPrimary(true)
                .isActive(true)
                .build());
    }

    @Test
    @DisplayName("Module 20: Recurrence preview computes DAILY pattern with interval, count, and RFC 5545 RRULE")
    void testRecurrencePreview_Daily() throws Exception {
        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2026, 11, 2, 9, 0))
                .endTime(LocalDateTime.of(2026, 11, 2, 10, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(2)
                .recurrenceCount(5)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rrule", containsString("FREQ=DAILY;INTERVAL=2;COUNT=5")))
                .andExpect(jsonPath("$.data.totalOccurrences", is(5)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2026-11-02T09:00")))
                .andExpect(jsonPath("$.data.occurrences[1].startTime", startsWith("2026-11-04T09:00")))
                .andExpect(jsonPath("$.data.occurrences[2].startTime", startsWith("2026-11-06T09:00")))
                .andExpect(jsonPath("$.data.occurrences[3].startTime", startsWith("2026-11-08T09:00")))
                .andExpect(jsonPath("$.data.occurrences[4].startTime", startsWith("2026-11-10T09:00")));
    }

    @Test
    @DisplayName("Module 20: Recurrence preview computes WEEKLY pattern across selected weekdays (Mon, Wed, Fri)")
    void testRecurrencePreview_WeeklySelectedWeekdays() throws Exception {
        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2026, 11, 2, 14, 0)) // Monday
                .endTime(LocalDateTime.of(2026, 11, 2, 15, 0))
                .recurrencePattern(RecurrencePattern.WEEKLY)
                .recurrenceInterval(1)
                .recurrenceDaysOfWeek("MONDAY,WEDNESDAY,FRIDAY")
                .recurrenceCount(6)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rrule", containsString("FREQ=WEEKLY;BYDAY=MO,WE,FR;COUNT=6")))
                .andExpect(jsonPath("$.data.totalOccurrences", is(6)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2026-11-02T14:00"))) // Mon
                .andExpect(jsonPath("$.data.occurrences[1].startTime", startsWith("2026-11-04T14:00"))) // Wed
                .andExpect(jsonPath("$.data.occurrences[2].startTime", startsWith("2026-11-06T14:00"))) // Fri
                .andExpect(jsonPath("$.data.occurrences[3].startTime", startsWith("2026-11-09T14:00"))) // Mon
                .andExpect(jsonPath("$.data.occurrences[4].startTime", startsWith("2026-11-11T14:00"))) // Wed
                .andExpect(jsonPath("$.data.occurrences[5].startTime", startsWith("2026-11-13T14:00"))); // Fri
    }

    @Test
    @DisplayName("Module 20: Recurrence preview computes MONTHLY ordinal weekday pattern (1st Monday of month)")
    void testRecurrencePreview_MonthlyOrdinalWeekday() throws Exception {
        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2026, 11, 2, 10, 0)) // 1st Monday of Nov 2026
                .endTime(LocalDateTime.of(2026, 11, 2, 11, 0))
                .recurrencePattern(RecurrencePattern.MONTHLY)
                .monthlyPatternType(MonthlyPatternType.ORDINAL_WEEKDAY)
                .recurrenceInterval(1)
                .recurrenceCount(3)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOccurrences", is(3)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2026-11-02T10:00")))
                .andExpect(jsonPath("$.data.occurrences[1].startTime", startsWith("2026-12-07T10:00"))) // 1st Mon of Dec
                .andExpect(jsonPath("$.data.occurrences[2].startTime", startsWith("2027-01-04T10:00"))); // 1st Mon of Jan
    }

    @Test
    @DisplayName("Module 20: Recurrence preview correctly handles YEARLY leap-year adjustment for Feb 29")
    void testRecurrencePreview_YearlyLeapYear() throws Exception {
        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2024, 2, 29, 11, 0)) // Leap year
                .endTime(LocalDateTime.of(2024, 2, 29, 12, 0))
                .recurrencePattern(RecurrencePattern.YEARLY)
                .recurrenceInterval(1)
                .recurrenceCount(5)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOccurrences", is(5)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2024-02-29T11:00")))
                .andExpect(jsonPath("$.data.occurrences[1].startTime", startsWith("2025-02-28T11:00"))) // Non-leap year adjusted
                .andExpect(jsonPath("$.data.occurrences[2].startTime", startsWith("2026-02-28T11:00")))
                .andExpect(jsonPath("$.data.occurrences[3].startTime", startsWith("2027-02-28T11:00")))
                .andExpect(jsonPath("$.data.occurrences[4].startTime", startsWith("2028-02-29T11:00"))); // Leap year
    }

    @Test
    @DisplayName("Module 20: Company Holiday integration correctly applies SKIP_OCCURRENCE policy")
    void testCompanyHoliday_SkipOccurrencePolicy() throws Exception {
        // Create holiday on 2026-11-03 for Company A
        companyHolidayRepository.save(CompanyHoliday.builder()
                .company(companyA)
                .holidayDate(LocalDate.of(2026, 11, 3))
                .name("Election Day")
                .isRecurringYearly(false)
                .build());

        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2026, 11, 2, 9, 0))
                .endTime(LocalDateTime.of(2026, 11, 2, 10, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(4)
                .holidayPolicy(HolidayPolicy.SKIP_OCCURRENCE)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                // Nov 2, (Nov 3 skipped), Nov 4, Nov 5, Nov 6 -> 4 total occurrences generated
                .andExpect(jsonPath("$.data.totalOccurrences", is(4)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2026-11-02T09:00")))
                .andExpect(jsonPath("$.data.occurrences[1].startTime", startsWith("2026-11-04T09:00")))
                .andExpect(jsonPath("$.data.occurrences[2].startTime", startsWith("2026-11-05T09:00")))
                .andExpect(jsonPath("$.data.occurrences[3].startTime", startsWith("2026-11-06T09:00")));
    }

    @Test
    @DisplayName("Module 20: Company Holiday integration rolls forward to NEXT_WORKING_DAY")
    void testCompanyHoliday_NextWorkingDayPolicy() throws Exception {
        // Create holiday on Monday 2026-11-02 for Company A
        companyHolidayRepository.save(CompanyHoliday.builder()
                .company(companyA)
                .holidayDate(LocalDate.of(2026, 11, 2))
                .name("Founder's Day")
                .isRecurringYearly(false)
                .build());

        RecurrencePreviewRequest request = RecurrencePreviewRequest.builder()
                .startTime(LocalDateTime.of(2026, 11, 2, 10, 0)) // Falls on holiday
                .endTime(LocalDateTime.of(2026, 11, 2, 11, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(2)
                .holidayPolicy(HolidayPolicy.NEXT_WORKING_DAY)
                .timezone("UTC")
                .build();

        mockMvc.perform(post("/api/v1/calendars/recurrence/preview")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOccurrences", is(2)))
                .andExpect(jsonPath("$.data.occurrences[0].startTime", startsWith("2026-11-03T10:00"))) // Rolled to Tuesday
                .andExpect(jsonPath("$.data.occurrences[0].holidayAdjusted", is(true)));
    }

    @Test
    @DisplayName("Module 20: Creating a recurring event materializes occurrences with a shared seriesId")
    void testCreateRecurringEvent_MaterializesOccurrences() throws Exception {
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Daily Standup")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.of(2026, 11, 9, 9, 30))
                .endTime(LocalDateTime.of(2026, 11, 9, 10, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(4)
                .build();

        String res = mockMvc.perform(post("/api/v1/calendars/" + calA.getId() + "/events")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isRecurring", is(true)))
                .andExpect(jsonPath("$.data.seriesId", notNullValue()))
                .andReturn().getResponse().getContentAsString();

        CalendarEventDto parentDto = objectMapper.readTree(res).path("data").traverse(objectMapper).readValueAs(CalendarEventDto.class);
        String seriesId = parentDto.getSeriesId();

        List<CalendarEvent> allInSeries = calendarEventRepository.findBySeriesId(seriesId);
        assertThat(allInSeries).hasSize(4);
        assertThat(allInSeries).allMatch(e -> seriesId.equals(e.getSeriesId()));
    }

    @Test
    @DisplayName("Module 20: Editing THIS_EVENT marks occurrence as exception without modifying sibling occurrences")
    void testEditSingleOccurrence_ExceptionsPreserved() throws Exception {
        // 1. Create a 3-event series
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Architecture Review")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.of(2026, 11, 16, 14, 0))
                .endTime(LocalDateTime.of(2026, 11, 16, 15, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(3)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + calA.getId() + "/events")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> events = calendarEventRepository.findByCalendarId(calA.getId());
        assertThat(events).hasSize(3);

        events.sort((a, b) -> a.getStartTime().compareTo(b.getStartTime()));
        CalendarEvent secondOccurrence = events.get(1);
        LocalDateTime originalStart = secondOccurrence.getStartTime();

        // 2. Update second occurrence with editScope = THIS_EVENT
        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Architecture Review - Rescheduled Time")
                .startTime(originalStart.plusHours(2))
                .endTime(originalStart.plusHours(3))
                .editScope("THIS_EVENT")
                .build();

        mockMvc.perform(put("/api/v1/calendars/events/" + secondOccurrence.getId())
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title", is("Architecture Review - Rescheduled Time")))
                .andExpect(jsonPath("$.data.isException", is(true)))
                .andExpect(jsonPath("$.data.originalStartTime", notNullValue()));

        // Sibling occurrences remain intact
        CalendarEvent firstOccurrence = calendarEventRepository.findById(events.get(0).getId()).orElseThrow();
        CalendarEvent thirdOccurrence = calendarEventRepository.findById(events.get(2).getId()).orElseThrow();

        assertThat(firstOccurrence.getTitle()).isEqualTo("Architecture Review");
        assertThat(firstOccurrence.isException()).isFalse();
        assertThat(thirdOccurrence.getTitle()).isEqualTo("Architecture Review");
        assertThat(thirdOccurrence.isException()).isFalse();
    }

    @Test
    @DisplayName("Module 20: Editing THIS_AND_FOLLOWING splits the series into past and future branches")
    void testEditThisAndFollowing_SplitsSeries() throws Exception {
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Weekly Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.of(2026, 11, 2, 10, 0))
                .endTime(LocalDateTime.of(2026, 11, 2, 11, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(4)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + calA.getId() + "/events")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> events = calendarEventRepository.findByCalendarId(calA.getId());
        events.sort((a, b) -> a.getStartTime().compareTo(b.getStartTime()));
        assertThat(events).hasSize(4);

        String initialSeriesId = events.get(0).getSeriesId();
        CalendarEvent thirdOccurrence = events.get(2);

        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Weekly Sync - New Format")
                .editScope("THIS_AND_FOLLOWING")
                .build();

        mockMvc.perform(put("/api/v1/calendars/events/" + thirdOccurrence.getId())
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk());

        // Verify past events (#0, #1) retain old title and old seriesId
        CalendarEvent ev0 = calendarEventRepository.findById(events.get(0).getId()).orElseThrow();
        CalendarEvent ev1 = calendarEventRepository.findById(events.get(1).getId()).orElseThrow();
        assertThat(ev0.getTitle()).isEqualTo("Weekly Sync");
        assertThat(ev0.getSeriesId()).isEqualTo(initialSeriesId);
        assertThat(ev1.getTitle()).isEqualTo("Weekly Sync");
        assertThat(ev1.getSeriesId()).isEqualTo(initialSeriesId);

        // Verify future events (#2, #3) have new title and new seriesId
        CalendarEvent ev2 = calendarEventRepository.findById(events.get(2).getId()).orElseThrow();
        CalendarEvent ev3 = calendarEventRepository.findById(events.get(3).getId()).orElseThrow();
        assertThat(ev2.getTitle()).isEqualTo("Weekly Sync - New Format");
        assertThat(ev3.getTitle()).isEqualTo("Weekly Sync - New Format");
        assertThat(ev2.getSeriesId()).isNotEqualTo(initialSeriesId);
        assertThat(ev3.getSeriesId()).isEqualTo(ev2.getSeriesId());
    }

    @Test
    @DisplayName("Module 20: Cancelling THIS_AND_FOLLOWING marks current and future occurrences cancelled")
    void testCancelThisAndFollowing_CancelsFutureOccurrences() throws Exception {
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Candidate Phone Screenings")
                .eventType(CalendarEventType.SCREENING)
                .startTime(LocalDateTime.of(2026, 12, 1, 15, 0))
                .endTime(LocalDateTime.of(2026, 12, 1, 16, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(4)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + calA.getId() + "/events")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> events = calendarEventRepository.findByCalendarId(calA.getId());
        events.sort((a, b) -> a.getStartTime().compareTo(b.getStartTime()));
        CalendarEvent secondOccurrence = events.get(1);

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("No longer required")
                .scope("THIS_AND_FOLLOWING")
                .build();

        mockMvc.perform(post("/api/v1/calendars/events/" + secondOccurrence.getId() + "/cancel")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk());

        // Occurrence #0 remains SCHEDULED
        CalendarEvent ev0 = calendarEventRepository.findById(events.get(0).getId()).orElseThrow();
        assertThat(ev0.getStatus()).isEqualTo(CalendarEventStatus.SCHEDULED);

        // Occurrences #1, #2, #3 are CANCELLED
        CalendarEvent ev1 = calendarEventRepository.findById(events.get(1).getId()).orElseThrow();
        CalendarEvent ev2 = calendarEventRepository.findById(events.get(2).getId()).orElseThrow();
        CalendarEvent ev3 = calendarEventRepository.findById(events.get(3).getId()).orElseThrow();

        assertThat(ev1.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
        assertThat(ev2.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
        assertThat(ev3.getStatus()).isEqualTo(CalendarEventStatus.CANCELLED);
    }

    @Test
    @DisplayName("Module 20: Cancelling ALL_EVENTS marks every occurrence in the series cancelled")
    void testCancelAllEvents_CancelsEntireSeries() throws Exception {
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Recurring Retrospective")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.of(2026, 12, 10, 11, 0))
                .endTime(LocalDateTime.of(2026, 12, 10, 12, 0))
                .recurrencePattern(RecurrencePattern.DAILY)
                .recurrenceInterval(1)
                .recurrenceCount(3)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + calA.getId() + "/events")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<CalendarEvent> events = calendarEventRepository.findByCalendarId(calA.getId());
        CalendarEvent someOccurrence = events.get(1);

        CancelCalendarEventRequest cancelReq = CancelCalendarEventRequest.builder()
                .reason("Project discontinued")
                .scope("ALL_EVENTS")
                .build();

        mockMvc.perform(post("/api/v1/calendars/events/" + someOccurrence.getId() + "/cancel")
                        .header("Authorization", adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelReq)))
                .andExpect(status().isOk());

        List<CalendarEvent> updatedList = calendarEventRepository.findBySeriesId(someOccurrence.getSeriesId());
        assertThat(updatedList).allMatch(e -> e.getStatus() == CalendarEventStatus.CANCELLED);
    }

    @Test
    @DisplayName("Module 20: Company Scheduling Policy and Holidays enforce tenant isolation & RBAC")
    void testCompanySchedulingPolicyAndHolidays_TenantIsolation() throws Exception {
        // 1. Admin A configures policy for Company A
        UpdateCompanySchedulingPolicyRequest policyReq = UpdateCompanySchedulingPolicyRequest.builder()
                .defaultHolidayPolicy(HolidayPolicy.NEXT_WORKING_DAY)
                .workingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY")
                .allowHolidayScheduling(false)
                .maxSchedulingHorizonDays(180)
                .build();

        mockMvc.perform(put("/api/v1/calendars/scheduling-policy")
                        .header("Authorization", adminAToken)
                        .param("companyId", companyA.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(policyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyId", is(companyA.getId().intValue())))
                .andExpect(jsonPath("$.data.defaultHolidayPolicy", is("NEXT_WORKING_DAY")));

        // 2. Regular user (Interviewer, not Company Admin) cannot update policy (403 Forbidden)
        mockMvc.perform(put("/api/v1/calendars/scheduling-policy")
                        .header("Authorization", regularUserToken)
                        .param("companyId", companyA.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(policyReq)))
                .andExpect(status().isForbidden());

        // 3. Admin A adds holiday for Company A
        CreateCompanyHolidayRequest holidayReq = CreateCompanyHolidayRequest.builder()
                .holidayDate(LocalDate.of(2026, 12, 25))
                .name("Winter Holiday")
                .isRecurringYearly(true)
                .build();

        String holidayRes = mockMvc.perform(post("/api/v1/calendars/holidays")
                        .header("Authorization", adminAToken)
                        .param("companyId", companyA.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(holidayReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name", is("Winter Holiday")))
                .andReturn().getResponse().getContentAsString();

        CompanyHolidayDto createdHoliday = objectMapper.readTree(holidayRes).path("data").traverse(objectMapper).readValueAs(CompanyHolidayDto.class);

        // 4. Admin B for Company B views holidays -> should not see Company A's holiday
        mockMvc.perform(get("/api/v1/calendars/holidays")
                        .header("Authorization", adminBToken)
                        .param("companyId", companyB.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(0)));

        // 5. Admin B cannot delete Company A's holiday (403 Forbidden)
        mockMvc.perform(delete("/api/v1/calendars/holidays/" + createdHoliday.getId())
                        .header("Authorization", adminBToken))
                .andExpect(status().isForbidden());

        // 6. Admin A can successfully delete Company A's holiday (200 OK)
        mockMvc.perform(delete("/api/v1/calendars/holidays/" + createdHoliday.getId())
                        .header("Authorization", adminAToken))
                .andExpect(status().isOk());
    }
}
