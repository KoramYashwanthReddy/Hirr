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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarAvailabilityIntegrationTest {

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
    private UserWorkingHoursRepository workingHoursRepository;

    @Autowired
    private UserAvailabilityExceptionRepository availabilityExceptionRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private User recruiter;
    private User interviewer;
    private User candidate;
    private User externalUser;

    private Calendar recruiterCalendar;
    private Calendar interviewerCalendar;

    private String recruiterToken;
    private String interviewerToken;
    private String candidateToken;
    private String externalToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        Company companyA = companyRepository.save(Company.builder()
                .name("Acme Tech Corp")
                .domain("acmetech.com")
                .email("info@acmetech.com")
                .build());

        Company companyB = companyRepository.save(Company.builder()
                .name("Global Finance Ltd")
                .domain("globalfin.com")
                .email("info@globalfin.com")
                .build());

        recruiter = userRepository.save(User.builder()
                .name("Rachel Recruiter")
                .firstName("Rachel")
                .lastName("Recruiter")
                .email("rachel.recruiter@acmetech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .companyName(companyA.getName())
                .timezone("UTC")
                .active(true)
                .build());

        interviewer = userRepository.save(User.builder()
                .name("Ian Interviewer")
                .firstName("Ian")
                .lastName("Interviewer")
                .email("ian.interviewer@acmetech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .companyName(companyA.getName())
                .timezone("UTC")
                .active(true)
                .build());

        candidate = userRepository.save(User.builder()
                .name("Charlie Candidate")
                .firstName("Charlie")
                .lastName("Candidate")
                .email("charlie.candidate@gmail.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .companyName(companyA.getName())
                .timezone("UTC")
                .active(true)
                .build());

        externalUser = userRepository.save(User.builder()
                .name("Eve External")
                .firstName("Eve")
                .lastName("External")
                .email("eve.external@globalfin.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .companyName(companyB.getName())
                .timezone("UTC")
                .active(true)
                .build());

        recruiterCalendar = calendarRepository.save(Calendar.builder()
                .name("Recruiter Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(recruiter)
                .timezone("UTC")
                .color("#2563EB")
                .isPrimary(true)
                .isActive(true)
                .build());

        interviewerCalendar = calendarRepository.save(Calendar.builder()
                .name("Interviewer Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(interviewer)
                .timezone("UTC")
                .color("#059669")
                .isPrimary(true)
                .isActive(true)
                .build());

        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));
        interviewerToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(interviewer));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidate));
        externalToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(externalUser));
    }

    // =========================================================================
    // 1. WORKING HOURS TESTS
    // =========================================================================

    @Test
    @DisplayName("Working Hours - Configure valid weekly periods including multiple periods on one day")
    void testWorkingHours_ValidSchedule_SingleAndMultiplePeriods() throws Exception {
        UpdateWorkingHoursRequest request = UpdateWorkingHoursRequest.builder()
                .timezone("UTC")
                .defaultBufferBeforeMinutes(10)
                .defaultBufferAfterMinutes(15)
                .periods(List.of(
                        // Monday single period
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.MONDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(17, 0))
                                .isActive(true)
                                .build(),
                        // Tuesday split periods (morning shift + afternoon shift)
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.TUESDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(12, 0))
                                .isActive(true)
                                .build(),
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.TUESDAY)
                                .startTime(LocalTime.of(13, 0))
                                .endTime(LocalTime.of(17, 0))
                                .isActive(true)
                                .build()
                ))
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultBufferBeforeMinutes").value(10))
                .andExpect(jsonPath("$.data.defaultBufferAfterMinutes").value(15))
                .andExpect(jsonPath("$.data.periods.length()").value(3));

        List<UserWorkingHours> saved = workingHoursRepository.findByUserId(interviewer.getId());
        assertThat(saved).hasSize(3);
    }

    @Test
    @DisplayName("Working Hours - Reject invalid period where startTime is after endTime")
    void testWorkingHours_InvalidPeriods_StartAfterEnd_Rejected() throws Exception {
        UpdateWorkingHoursRequest request = UpdateWorkingHoursRequest.builder()
                .timezone("UTC")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.MONDAY)
                                .startTime(LocalTime.of(17, 0))
                                .endTime(LocalTime.of(9, 0)) // INVALID
                                .isActive(true)
                                .build()
                ))
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Working Hours - Reject overlapping working periods on the same day")
    void testWorkingHours_OverlappingPeriods_OnSameDay_Rejected() throws Exception {
        UpdateWorkingHoursRequest request = UpdateWorkingHoursRequest.builder()
                .timezone("UTC")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.WEDNESDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(13, 0))
                                .isActive(true)
                                .build(),
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.WEDNESDAY)
                                .startTime(LocalTime.of(12, 0)) // OVERLAPS WITH 09:00-13:00
                                .endTime(LocalTime.of(16, 0))
                                .isActive(true)
                                .build()
                ))
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Overlapping working periods")));
    }

    @Test
    @DisplayName("Working Hours - Reject invalid timezone identifier")
    void testWorkingHours_InvalidTimezone_Rejected() throws Exception {
        UpdateWorkingHoursRequest request = UpdateWorkingHoursRequest.builder()
                .timezone("Mars/OlympusMons")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.MONDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(17, 0))
                                .isActive(true)
                                .build()
                ))
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Invalid time zone")));
    }

    // =========================================================================
    // 2. AVAILABILITY EXCEPTIONS TESTS
    // =========================================================================

    @Test
    @DisplayName("Availability Exceptions - Add all-day leave and partial-day exceptions")
    void testAvailabilityExceptions_FullDayAndPartialDay() throws Exception {
        LocalDate leaveDate = LocalDate.now().plusDays(5);
        CreateAvailabilityExceptionRequest req1 = CreateAvailabilityExceptionRequest.builder()
                .exceptionDate(leaveDate)
                .isAllDay(true)
                .isAvailable(false)
                .reason("Annual Leave")
                .build();

        mockMvc.perform(post("/api/v1/availability/exceptions")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isAllDay").value(true))
                .andExpect(jsonPath("$.data.isAvailable").value(false))
                .andExpect(jsonPath("$.data.reason").value("Annual Leave"));

        LocalDate docDate = LocalDate.now().plusDays(6);
        CreateAvailabilityExceptionRequest req2 = CreateAvailabilityExceptionRequest.builder()
                .exceptionDate(docDate)
                .isAllDay(false)
                .startTime(LocalTime.of(14, 0))
                .endTime(LocalTime.of(16, 0))
                .isAvailable(false)
                .reason("Doctor Appointment")
                .build();

        mockMvc.perform(post("/api/v1/availability/exceptions")
                        .header("Authorization", "Bearer " + interviewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isAllDay").value(false))
                .andExpect(jsonPath("$.data.startTime").value("14:00"))
                .andExpect(jsonPath("$.data.endTime").value("16:00"));

        // Retrieve exceptions
        mockMvc.perform(get("/api/v1/availability/exceptions")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    // =========================================================================
    // 3. CONFLICT DETECTION ENGINE TESTS
    // =========================================================================

    @Test
    @DisplayName("Conflict Detection - Exact interval overlap detected")
    void testConflictDetection_ExactIntervalOverlap_Detected() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        // Save existing calendar event for interviewer
        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(interviewerCalendar)
                .title("Architecture Review")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(interviewer)
                .build());

        // Check proposed meeting exact overlap
        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .participantUserIds(List.of(interviewer.getId()))
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasConflict").value(true))
                .andExpect(jsonPath("$.data.conflictCount").value(1))
                .andExpect(jsonPath("$.data.conflicts[0].category").value("EVENT_OVERLAP"));
    }

    @Test
    @DisplayName("Conflict Detection - Adjacent interval with no buffer has NO conflict")
    void testConflictDetection_AdjacentBoundary_NoBuffer_Allowed() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1); // 10:00 - 11:00

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(interviewerCalendar)
                .title("Standup")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(interviewer)
                .build());

        // Proposed meeting starting right at 11:00 (half-open [11:00, 12:00))
        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(end)
                .endTime(end.plusHours(1))
                .timezone("UTC")
                .participantUserIds(List.of(interviewer.getId()))
                .bufferBeforeMinutes(0)
                .bufferAfterMinutes(0)
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasConflict").value(false));
    }

    @Test
    @DisplayName("Conflict Detection - Buffer conflict detected when meeting falls into transition buffer")
    void testConflictDetection_BufferOverlap_Detected() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1); // 10:00 - 11:00

        // Interviewer has 15-minute buffer after
        workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewer)
                .dayOfWeek(start.getDayOfWeek())
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(18, 0))
                .bufferAfterMinutes(15)
                .isActive(true)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(interviewerCalendar)
                .title("Deep Work")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(interviewer)
                .build());

        // Proposed meeting starting at 11:05 (violates the 15-min post-meeting transition buffer ending at 11:15)
        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(start.plusMinutes(65)) // 11:05
                .endTime(start.plusMinutes(125)) // 12:05
                .timezone("UTC")
                .participantUserIds(List.of(interviewer.getId()))
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasConflict").value(true))
                .andExpect(jsonPath("$.data.conflicts[0].category").value("BUFFER_CONFLICT"));
    }

    @Test
    @DisplayName("Conflict Detection - Cancelled event does NOT block availability")
    void testConflictDetection_CancelledEvent_Ignored() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(interviewerCalendar)
                .title("Cancelled Sync")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .status(CalendarEventStatus.CANCELLED) // CANCELLED
                .createdBy(interviewer)
                .build());

        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .participantUserIds(List.of(interviewer.getId()))
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasConflict").value(false));
    }

    @Test
    @DisplayName("Conflict Detection - Meeting outside configured working hours rejected")
    void testConflictDetection_OutsideWorkingHours_Detected() throws Exception {
        // Set interviewer to only work Monday 09:00 - 17:00
        workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewer)
                .dayOfWeek(DayOfWeek.MONDAY)
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0))
                .isActive(true)
                .build());

        // Find next Monday
        LocalDate nextMon = LocalDate.now();
        while (nextMon.getDayOfWeek() != DayOfWeek.MONDAY) {
            nextMon = nextMon.plusDays(1);
        }

        // Test time at 18:00 - 19:00 (outside 09:00 - 17:00)
        LocalDateTime eveningStart = nextMon.atTime(18, 0);
        LocalDateTime eveningEnd = nextMon.atTime(19, 0);

        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(eveningStart)
                .endTime(eveningEnd)
                .timezone("UTC")
                .participantUserIds(List.of(interviewer.getId()))
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasConflict").value(true))
                .andExpect(jsonPath("$.data.conflicts[0].category").value("OUTSIDE_WORKING_HOURS"));
    }

    // =========================================================================
    // 4. BOOKING ENFORCEMENT & SELF-CONFLICT TESTS
    // =========================================================================

    @Test
    @DisplayName("Booking Validation - Server rejects event creation when conflict exists (HTTP 409)")
    void testEventCreation_RejectedWhenConflictExists() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        // Pre-existing event
        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(interviewerCalendar)
                .title("Client Presentation")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(interviewer)
                .build());

        // Recruiter attempts to book conflicting event with interviewer
        CreateCalendarEventRequest createReq = CreateCalendarEventRequest.builder()
                .title("Technical Interview Round 1")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(start)
                .endTime(end)
                .isAllDay(false)
                .timezone("UTC")
                .participants(List.of(
                        CalendarParticipantRequest.builder()
                                .userId(interviewer.getId())
                                .email(interviewer.getEmail())
                                .role(CalendarParticipantRole.INTERVIEWER)
                                .build()
                ))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + recruiterCalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.fieldErrors.conflictCategory").value("EVENT_OVERLAP"));
    }

    @Test
    @DisplayName("Booking Validation - Event update does NOT produce false self-conflict")
    void testEventUpdate_DoesNotSelfConflict() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(15).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusHours(1);

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(recruiterCalendar)
                .title("Hiring Strategy")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(recruiter)
                .build());

        // Update title and location without moving the time
        UpdateCalendarEventRequest updateReq = UpdateCalendarEventRequest.builder()
                .title("Hiring Strategy - Updated Room")
                .location("Conference Room B")
                .startTime(start)
                .endTime(end)
                .build();

        mockMvc.perform(put("/api/v1/calendar-events/" + event.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Hiring Strategy - Updated Room"));
    }

    // =========================================================================
    // 5. SECURITY & TENANT ISOLATION TESTS
    // =========================================================================

    @Test
    @DisplayName("Security - Regular candidate cannot modify recruiter's working hours")
    void testAuthorization_ModifyAnotherUserSchedule_Restricted() throws Exception {
        UpdateWorkingHoursRequest request = UpdateWorkingHoursRequest.builder()
                .timezone("UTC")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.MONDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(17, 0))
                                .build()
                ))
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours/" + recruiter.getId())
                        .header("Authorization", "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security - Tenant isolation prevents cross-company availability query")
    void testTenantIsolation_CrossCompanyAvailability_Blocked() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0);
        LocalDateTime end = start.plusHours(1);

        CheckConflictRequest checkReq = CheckConflictRequest.builder()
                .startTime(start)
                .endTime(end)
                .timezone("UTC")
                .participantUserIds(List.of(externalUser.getId())) // External company user
                .build();

        mockMvc.perform(post("/api/v1/availability/conflicts/check")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkReq)))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // 6. AVAILABLE SLOTS SEARCH TEST
    // =========================================================================

    @Test
    @DisplayName("Slot Search - Finds mutual free slots within date range")
    void testSearchAvailableSlots() throws Exception {
        LocalDate searchDate = LocalDate.now().plusDays(1);
        while (searchDate.getDayOfWeek() == DayOfWeek.SATURDAY || searchDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
            searchDate = searchDate.plusDays(1);
        }

        // Configure working hours for interviewer on this weekday
        workingHoursRepository.save(UserWorkingHours.builder()
                .user(interviewer)
                .dayOfWeek(searchDate.getDayOfWeek())
                .startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(12, 0))
                .isActive(true)
                .build());

        QueryAvailabilityRequest queryReq = QueryAvailabilityRequest.builder()
                .startDate(searchDate)
                .endDate(searchDate)
                .meetingDurationMinutes(30)
                .userIds(List.of(interviewer.getId()))
                .build();

        mockMvc.perform(post("/api/v1/availability/slots/search")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(queryReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }
}
