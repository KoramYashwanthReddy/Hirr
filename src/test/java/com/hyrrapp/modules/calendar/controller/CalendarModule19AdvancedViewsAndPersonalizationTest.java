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
import com.hyrrapp.modules.calendar.dto.UpdateCalendarPreferenceRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.preference.entity.WeekStartDay;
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
import org.springframework.web.context.WebApplicationContext;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * HIRRAPP CALENDAR — MODULE 19
 * Advanced Calendar Views & Personalization Automated Integration & Acceptance Test Suite.
 */
@SpringBootTest
@ActiveProfiles("test")
public class CalendarModule19AdvancedViewsAndPersonalizationTest {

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
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarUserPreferenceRepository preferenceRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiterA;
    private User interviewerA;
    private User candidateUser;
    private User recruiterB;

    private Company companyA;
    private Company companyB;

    private Calendar companyCalendarA;
    private JobApplication applicationA;

    private String recruiterAToken;
    private String interviewerAToken;
    private String candidateToken;
    private String recruiterBToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // Cleanup
        preferenceRepository.deleteAll();
        calendarParticipantRepository.deleteAll();
        calendarEventRepository.deleteAll();
        interviewRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        calendarRepository.deleteAll();
        companyMemberRepository.deleteAll();

        // 1. Companies
        companyA = companyRepository.save(Company.builder()
                .name("Alpha Corp " + suffix)
                .domain("alpha-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Corp " + suffix)
                .domain("beta-" + suffix + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        // 2. Users
        recruiterA = userRepository.save(User.builder()
                .name("Alice Recruiter")
                .email("alice-" + suffix + "@alpha.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        interviewerA = userRepository.save(User.builder()
                .name("Ian Interviewer")
                .email("ian-" + suffix + "@alpha.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Charlie Candidate")
                .email("charlie-" + suffix + "@gmail.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());

        recruiterB = userRepository.save(User.builder()
                .name("Bob Beta")
                .email("bob-" + suffix + "@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        // 3. Company Memberships
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 4. Job Application
        applicationA = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateUser)
                .companyName(companyA.getName())
                .jobTitle("Principal Backend Architect")
                .status(ApplicationStatus.INTERVIEW)
                .build());

        // 5. Calendar
        companyCalendarA = calendarRepository.save(Calendar.builder()
                .name("Alpha Main Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(recruiterA)
                .timezone("UTC")
                .color("#2563EB")
                .isPrimary(true)
                .isActive(true)
                .build());

        // 6. Auth Tokens
        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));
        interviewerAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(interviewerA));
        candidateToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        recruiterBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterB));
    }

    // =========================================================================
    // SECTION 1: PERSONALIZED CALENDAR USER PREFERENCES
    // =========================================================================

    @Test
    @DisplayName("Module 19.1: GET preferences returns defaults and creates preference record for user")
    void testGetDefaultPreferences() throws Exception {
        mockMvc.perform(get("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultView").value("MONTH"))
                .andExpect(jsonPath("$.data.weekStartDay").value("MONDAY"))
                .andExpect(jsonPath("$.data.showWeekends").value(true))
                .andExpect(jsonPath("$.data.compactDensity").value(false))
                .andExpect(jsonPath("$.data.highlightConflicts").value(true))
                .andExpect(jsonPath("$.data.workingHoursStart").value("09:00"))
                .andExpect(jsonPath("$.data.workingHoursEnd").value("17:00"));

        assertThat(preferenceRepository.findByUserId(recruiterA.getId())).isPresent();
    }

    @Test
    @DisplayName("Module 19.2: PUT preferences updates full configuration and persists across requests")
    void testUpdatePreferencesFull() throws Exception {
        UpdateCalendarPreferenceRequest req = UpdateCalendarPreferenceRequest.builder()
                .defaultView(CalendarViewType.WEEK)
                .weekStartDay(WeekStartDay.SUNDAY)
                .timezone("America/New_York")
                .defaultLandingDate(LandingDateBehavior.LAST_VIEWED)
                .workingHoursStart(LocalTime.of(8, 30))
                .workingHoursEnd(LocalTime.of(17, 30))
                .showWeekends(false)
                .compactDensity(true)
                .highlightConflicts(true)
                .showDeclinedEvents(false)
                .build();

        mockMvc.perform(put("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultView").value("WEEK"))
                .andExpect(jsonPath("$.data.weekStartDay").value("SUNDAY"))
                .andExpect(jsonPath("$.data.timezone").value("America/New_York"))
                .andExpect(jsonPath("$.data.compactDensity").value(true))
                .andExpect(jsonPath("$.data.showWeekends").value(false));

        // Verify persistence on subsequent GET
        mockMvc.perform(get("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultView").value("WEEK"))
                .andExpect(jsonPath("$.data.compactDensity").value(true));
    }

    @Test
    @DisplayName("Module 19.3: PATCH preferences performs partial update without altering other fields")
    void testPatchPreferencesPartial() throws Exception {
        // Initialize with default
        mockMvc.perform(get("/api/v1/calendars/preferences")
                .header("Authorization", "Bearer " + recruiterAToken));

        UpdateCalendarPreferenceRequest patchReq = UpdateCalendarPreferenceRequest.builder()
                .defaultView(CalendarViewType.TIMELINE)
                .compactDensity(true)
                .build();

        mockMvc.perform(patch("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(patchReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultView").value("TIMELINE"))
                .andExpect(jsonPath("$.data.compactDensity").value(true))
                .andExpect(jsonPath("$.data.weekStartDay").value("MONDAY")); // untouched
    }

    @Test
    @DisplayName("Module 19.4: RESET preferences restores platform defaults")
    void testResetPreferences() throws Exception {
        UpdateCalendarPreferenceRequest req = UpdateCalendarPreferenceRequest.builder()
                .defaultView(CalendarViewType.AGENDA)
                .compactDensity(true)
                .build();

        mockMvc.perform(put("/api/v1/calendars/preferences")
                .header("Authorization", "Bearer " + recruiterAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));

        mockMvc.perform(post("/api/v1/calendars/preferences/reset")
                        .header("Authorization", "Bearer " + recruiterAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultView").value("MONTH"))
                .andExpect(jsonPath("$.data.compactDensity").value(false));
    }

    @Test
    @DisplayName("Module 19.5: Preference validation rejects invalid timezone and invalid working hours")
    void testPreferenceValidationErrors() throws Exception {
        UpdateCalendarPreferenceRequest invalidTz = UpdateCalendarPreferenceRequest.builder()
                .timezone("Invalid/Nowhere_City")
                .build();

        mockMvc.perform(put("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidTz)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid timezone identifier")));

        UpdateCalendarPreferenceRequest invalidHours = UpdateCalendarPreferenceRequest.builder()
                .workingHoursStart(LocalTime.of(18, 0))
                .workingHoursEnd(LocalTime.of(9, 0))
                .build();

        mockMvc.perform(put("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidHours)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Working hours end time must be after start time")));
    }

    @Test
    @DisplayName("Module 19.6: User isolation ensures User A cannot view or modify User B's preferences")
    void testPreferenceUserIsolation() throws Exception {
        UpdateCalendarPreferenceRequest reqA = UpdateCalendarPreferenceRequest.builder()
                .defaultView(CalendarViewType.DAY)
                .compactDensity(true)
                .build();

        mockMvc.perform(put("/api/v1/calendars/preferences")
                .header("Authorization", "Bearer " + recruiterAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reqA)));

        // Recruiter B checks preferences -> should still be default MONTH and compactDensity=false
        mockMvc.perform(get("/api/v1/calendars/preferences")
                        .header("Authorization", "Bearer " + recruiterBToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultView").value("MONTH"))
                .andExpect(jsonPath("$.data.compactDensity").value(false));
    }

    @Test
    @DisplayName("Module 19.7: Unauthenticated preference access is denied (401)")
    void testPreferenceUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/v1/calendars/preferences"))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // SECTION 2: ADVANCED VIEWS, MULTI-FACET FILTERING & SEARCH
    // =========================================================================

    @Test
    @DisplayName("Module 19.8: Unified events endpoint filters by round, meetingMode, status, and search query")
    void testUnifiedEventsAdvancedFiltering() throws Exception {
        LocalDateTime baseTime = LocalDate.now().atTime(10, 0);

        Interview interview1 = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(baseTime)
                .durationMinutes(60)
                .interviewer(interviewerA)
                .build());

        Interview interview2 = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.HR)
                .interviewType(InterviewType.PHONE)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(baseTime.plusHours(2))
                .durationMinutes(60)
                .interviewer(recruiterA)
                .build());

        CalendarEvent ev1 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Senior Backend System Design Interview")
                .description("Distributed systems architecture round")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .interview(interview1)
                .meetingMode(MeetingMode.VIDEO)
                .location("Google Meet")
                .startTime(baseTime)
                .endTime(baseTime.plusHours(1))
                .createdBy(recruiterA)
                .build());

        CalendarEvent ev2 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("HR Behavioral Screening")
                .description("Culture and behavioral fit interview")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.SCHEDULED)
                .interview(interview2)
                .meetingMode(MeetingMode.PHONE)
                .location("Phone Call")
                .startTime(baseTime.plusHours(2))
                .endTime(baseTime.plusHours(3))
                .createdBy(recruiterA)
                .build());

        String startStr = LocalDate.now().minusDays(1).atStartOfDay().toString();
        String endStr = LocalDate.now().plusDays(2).atTime(23, 59).toString();

        // 1. Query all
        mockMvc.perform(get("/api/v1/calendars/views/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", startStr)
                        .param("endDate", endStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        // 2. Filter by interview round
        mockMvc.perform(get("/api/v1/calendars/views/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", startStr)
                        .param("endDate", endStr)
                        .param("interviewRound", "TECHNICAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].title").value("Senior Backend System Design Interview"));

        // 3. Filter by meeting mode
        mockMvc.perform(get("/api/v1/calendars/views/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", startStr)
                        .param("endDate", endStr)
                        .param("meetingMode", "PHONE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].interviewRound").value("HR"));

        // 4. Filter by status
        mockMvc.perform(get("/api/v1/calendars/views/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", startStr)
                        .param("endDate", endStr)
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].status").value("CONFIRMED"));

        // 5. Search query substring
        mockMvc.perform(get("/api/v1/calendars/views/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", startStr)
                        .param("endDate", endStr)
                        .param("search", "distributed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].title").value("Senior Backend System Design Interview"));
    }

    @Test
    @DisplayName("Module 19.9: Dedicated calendar search endpoint executes paginated parameterized query")
    void testCalendarSearchEndpoint() throws Exception {
        LocalDateTime baseTime = LocalDate.now().atTime(14, 0);

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Lead Frontend React Deep Dive")
                .description("React performance, hydration, virtual DOM")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .startTime(baseTime)
                .endTime(baseTime.plusHours(1))
                .createdBy(recruiterA)
                .build());

        mockMvc.perform(get("/api/v1/calendars/views/search")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("q", "hydration")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Lead Frontend React Deep Dive"));

        // Empty search handles safely
        mockMvc.perform(get("/api/v1/calendars/views/search")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("q", "")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // =========================================================================
    // SECTION 3: TIMELINE & TEAM WORKLOAD MATRIX
    // =========================================================================

    @Test
    @DisplayName("Module 19.10: Team Workload matrix computes interviewer workload and detects overlaps")
    void testTeamWorkloadAndConflictDetection() throws Exception {
        LocalDate today = LocalDate.now();
        LocalDateTime t1 = today.atTime(10, 0);
        LocalDateTime t2 = today.atTime(10, 30); // Overlaps with t1 (10:00 - 11:00)

        // Event 1 assigned to Interviewer A
        CalendarEvent ev1 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Technical Interview - Round 1")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .startTime(t1)
                .endTime(t1.plusHours(1))
                .createdBy(recruiterA)
                .build());

        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(ev1)
                .user(interviewerA)
                .email(interviewerA.getEmail())
                .name(interviewerA.getName())
                .role(CalendarParticipantRole.INTERVIEWER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        // Event 2 also overlapping on Interviewer A
        CalendarEvent ev2 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Portfolio Review - Architecture")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .startTime(t2)
                .endTime(t2.plusHours(1))
                .createdBy(recruiterA)
                .build());

        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(ev2)
                .user(interviewerA)
                .email(interviewerA.getEmail())
                .name(interviewerA.getName())
                .role(CalendarParticipantRole.INTERVIEWER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        mockMvc.perform(get("/api/v1/calendars/views/workload")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("companyId", companyA.getId().toString())
                        .param("startDate", today.atStartOfDay().toString())
                        .param("endDate", today.plusDays(7).atTime(23, 59).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewers", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.totalInterviewsScheduled").value(greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.conflictCount").value(greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("Module 19.11: Team Workload matrix rejects Candidate (USER) role access (403)")
    void testTeamWorkloadCandidateAccessBlocked() throws Exception {
        mockMvc.perform(get("/api/v1/calendars/views/workload")
                        .header("Authorization", "Bearer " + candidateToken)
                        .param("companyId", companyA.getId().toString())
                        .param("startDate", LocalDate.now().atStartOfDay().toString())
                        .param("endDate", LocalDate.now().plusDays(7).atTime(23, 59).toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Module 19.12: Team Workload matrix enforces strict tenant isolation against other companies (403)")
    void testTeamWorkloadCrossCompanyTenantIsolation() throws Exception {
        // Recruiter B from Company B attempts to access Company A's team workload
        mockMvc.perform(get("/api/v1/calendars/views/workload")
                        .header("Authorization", "Bearer " + recruiterBToken)
                        .param("companyId", companyA.getId().toString())
                        .param("startDate", LocalDate.now().atStartOfDay().toString())
                        .param("endDate", LocalDate.now().plusDays(7).atTime(23, 59).toString()))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // SECTION 4: BACKWARD COMPATIBILITY & FRONTEND ASSET VERIFICATION
    // =========================================================================

    @Test
    @DisplayName("Module 19.13: Backwards-compatible /api/v1/calendars/events accepts search and round filters")
    void testCalendarCoreEventsBackwardCompatibility() throws Exception {
        LocalDateTime baseTime = LocalDate.now().atTime(11, 0);

        Interview interviewCoding = interviewRepository.save(Interview.builder()
                .application(applicationA)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(baseTime)
                .durationMinutes(60)
                .interviewer(recruiterA)
                .build());

        calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendarA)
                .title("Core Coding Challenge")
                .description("Data structures live coding session")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .interview(interviewCoding)
                .meetingMode(MeetingMode.VIDEO)
                .startTime(baseTime)
                .endTime(baseTime.plusHours(1))
                .createdBy(recruiterA)
                .build());

        mockMvc.perform(get("/api/v1/calendars/events")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("startDate", LocalDate.now().minusDays(1).atStartOfDay().toString())
                        .param("endDate", LocalDate.now().plusDays(1).atTime(23, 59).toString())
                        .param("search", "Coding")
                        .param("interviewRound", "TECHNICAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].title").value("Core Coding Challenge"));
    }

    @Test
    @DisplayName("Module 19.14: Frontend assets contain timeline, preferences modal, and keyboard accessibility")
    void testFrontendAssetIntegrity() throws Exception {
        File clientJs = new File("src/main/resources/static/js/calendar/calendar-client.js");
        File viewJs = new File("src/main/resources/static/js/calendar/calendar-view.js");
        File css = new File("src/main/resources/static/css/calendar/shared-calendar.css");

        assertThat(clientJs).exists();
        assertThat(viewJs).exists();
        assertThat(css).exists();

        String clientJsContent = Files.readString(clientJs.toPath());
        String viewJsContent = Files.readString(viewJs.toPath());
        String cssContent = Files.readString(css.toPath());

        // Client methods
        assertThat(clientJsContent).contains("getCalendarPreferences");
        assertThat(clientJsContent).contains("updateCalendarPreferences");
        assertThat(clientJsContent).contains("getTeamWorkload");
        assertThat(clientJsContent).contains("searchCalendarEvents");

        // View logic
        assertThat(viewJsContent).contains("renderTimelineView");
        assertThat(viewJsContent).contains("openPreferencesModal");
        assertThat(viewJsContent).contains("renderTeamWorkloadGrid");
        assertThat(viewJsContent).contains("setupKeyboardListeners");
        assertThat(viewJsContent).contains("hyrr-cal-compact");

        // CSS
        assertThat(cssContent).contains(".hyrr-cal-compact");
        assertThat(cssContent).contains(".hyrr-cal-timeline-container");
        assertThat(cssContent).contains(".hyrr-pref-modal-card");
        assertThat(cssContent).contains(".hyrr-workload-summary-bar");
    }
}
