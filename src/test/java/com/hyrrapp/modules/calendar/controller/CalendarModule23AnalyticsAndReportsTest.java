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
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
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
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule23AnalyticsAndReportsTest {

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
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private CalendarReminderRepository reminderRepository;

    @Autowired
    private CalendarSyncHistoryRepository syncHistoryRepository;

    @Autowired
    private CalendarSyncConflictRepository syncConflictRepository;

    @Autowired
    private AutomationRuleRepository automationRuleRepository;

    @Autowired
    private AutomationExecutionRepository automationExecutionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User recruiter;
    private String recruiterToken;

    private User superAdmin;
    private String superAdminToken;

    private User otherRecruiter;
    private String otherRecruiterToken;

    private Company companyA;
    private Company companyB;

    private Calendar calendarA;
    private CalendarConnection connectionA;
    private User interviewerA;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Analytics Corp " + UUID.randomUUID())
                .domain("alpha-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Analytics Corp " + UUID.randomUUID())
                .domain("beta-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        recruiter = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Recruiter")
                .name("Alice Recruiter")
                .email("alice.m23." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());
        recruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        interviewerA = userRepository.save(User.builder()
                .firstName("Ian")
                .lastName("Interviewer")
                .name("Ian Interviewer")
                .email("ian.m23." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.INTERVIEWER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(interviewerA)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        calendarA = calendarRepository.save(Calendar.builder()
                .name("Alpha Recruitment Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .ownerUser(recruiter)
                .company(companyA)
                .timezone("UTC")
                .isActive(true)
                .build());

        connectionA = calendarConnectionRepository.save(CalendarConnection.builder()
                .user(recruiter)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId("alice.m23@gmail.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .build());

        otherRecruiter = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Competitor")
                .name("Bob Competitor")
                .email("bob.m23." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());
        otherRecruiterToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherRecruiter));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(otherRecruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        superAdmin = userRepository.save(User.builder()
                .firstName("Sam")
                .lastName("Admin")
                .name("Sam Admin")
                .email("sam.superadmin.m23." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
        superAdminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));
    }

    private Interview createInterview(Company comp, User interviewer, InterviewStatus status, LocalDateTime start, int durationMinutes) {
        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(recruiter)
                .companyName(comp.getName())
                .jobTitle("Software Engineer")
                .status(ApplicationStatus.APPLIED)
                .build());

        Interview interview = Interview.builder()
                .application(application)
                .interviewer(interviewer)
                .interviewerName(interviewer.getName())
                .interviewerEmail(interviewer.getEmail())
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .round(InterviewRound.TECHNICAL)
                .interviewTitle("Interview " + status.name())
                .scheduledAt(start)
                .durationMinutes(durationMinutes)
                .status(status)
                .build();

        return interviewRepository.save(interview);
    }

    @Test
    @DisplayName("23.1 - BI Overview calculates correct KPIs, rates, and lead times")
    void testBiOverview_CalculatesCorrectKpisAndRates() throws Exception {
        LocalDateTime now = LocalDateTime.now();

        // 5 interviews scheduled within the last 30 days
        // 1 Completed
        createInterview(companyA, interviewerA, InterviewStatus.COMPLETED, now.minusDays(5), 60);
        // 1 Cancelled
        createInterview(companyA, interviewerA, InterviewStatus.CANCELLED, now.minusDays(4), 60);
        // 1 Rescheduled
        createInterview(companyA, interviewerA, InterviewStatus.RESCHEDULED, now.minusDays(3), 60);
        // 1 No-Show
        createInterview(companyA, interviewerA, InterviewStatus.NO_SHOW, now.minusDays(2), 60);
        // 1 Scheduled
        createInterview(companyA, interviewerA, InterviewStatus.SCHEDULED, now.minusDays(1), 60);

        mockMvc.perform(get("/api/v1/calendar/analytics/overview")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalScheduled", is(5)))
                .andExpect(jsonPath("$.data.completedInterviews", is(1)))
                .andExpect(jsonPath("$.data.cancelledInterviews", is(1)))
                .andExpect(jsonPath("$.data.rescheduledInterviews", is(1)))
                .andExpect(jsonPath("$.data.noShowInterviews", is(1)))
                // noShowRate = (1 / (1 + 1)) * 100 = 50.0%
                .andExpect(jsonPath("$.data.noShowRate", is(50.0)))
                // cancellationRate = (1 / 5) * 100 = 20.0%
                .andExpect(jsonPath("$.data.cancellationRate", is(20.0)))
                // reschedulingRate = (1 / 5) * 100 = 20.0%
                .andExpect(jsonPath("$.data.reschedulingRate", is(20.0)))
                // completionRate = (1 / 5) * 100 = 20.0%
                .andExpect(jsonPath("$.data.completionRate", is(20.0)));
    }

    @Test
    @DisplayName("23.2 - BI Overview on empty dataset returns zero counts and zero rates without divide-by-zero errors")
    void testBiOverview_EmptyDatasetReturnsZeroNotError() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/analytics/overview")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "TODAY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalScheduled", is(0)))
                .andExpect(jsonPath("$.data.completedInterviews", is(0)))
                .andExpect(jsonPath("$.data.cancelledInterviews", is(0)))
                .andExpect(jsonPath("$.data.rescheduledInterviews", is(0)))
                .andExpect(jsonPath("$.data.noShowInterviews", is(0)))
                .andExpect(jsonPath("$.data.cancellationRate", is(0.0)))
                .andExpect(jsonPath("$.data.noShowRate", is(0.0)))
                .andExpect(jsonPath("$.data.completionRate", is(0.0)))
                .andExpect(jsonPath("$.data.reschedulingRate", is(0.0)))
                .andExpect(jsonPath("$.data.averageLeadTimeHours", is(0.0)));
    }

    @Test
    @DisplayName("23.3 - Interview trends API returns time-series points with status breakdown")
    void testInterviewTrends_GeneratesCorrectDailyBreakdown() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        createInterview(companyA, interviewerA, InterviewStatus.COMPLETED, now.minusDays(2), 60);
        createInterview(companyA, interviewerA, InterviewStatus.SCHEDULED, now.minusDays(1), 60);

        mockMvc.perform(get("/api/v1/calendar/analytics/trends")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_7_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", isA(List.class)))
                .andExpect(jsonPath("$.data.length()", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("23.4 - Interviewer workload calculates duration, counts, and workload share %")
    void testInterviewerWorkload_CalculatesDurationAndShare() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        createInterview(companyA, interviewerA, InterviewStatus.COMPLETED, now.minusDays(2), 120);
        createInterview(companyA, interviewerA, InterviewStatus.SCHEDULED, now.minusDays(1), 60);

        mockMvc.perform(get("/api/v1/calendar/analytics/workload")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].interviewerId", is(interviewerA.getId().intValue())))
                .andExpect(jsonPath("$.data[0].assignedInterviewsCount", is(2)))
                .andExpect(jsonPath("$.data[0].completedCount", is(1)))
                .andExpect(jsonPath("$.data[0].totalDurationHours", is(3.0)))
                .andExpect(jsonPath("$.data[0].workloadSharePercentage", is(100.0)));
    }

    @Test
    @DisplayName("23.5 - Efficiency metrics return lead time distribution, conflicts, and bottlenecks")
    void testEfficiencyMetrics_LeadTimeDistributionAndBottlenecks() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        createInterview(companyA, interviewerA, InterviewStatus.SCHEDULED, now.minusHours(5), 60);

        // Create sync conflicts
        syncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(connectionA)
                .user(recruiter)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("ext-1")
                .conflictType(ConflictType.TIME_MODIFIED)
                .conflictReason("Double booking resolved")
                .resolutionStatus(ConflictResolutionStatus.RESOLVED)
                .build());

        syncConflictRepository.save(CalendarSyncConflict.builder()
                .calendarConnection(connectionA)
                .user(recruiter)
                .provider(CalendarProvider.GOOGLE)
                .externalCalendarId("primary")
                .externalEventId("ext-2")
                .conflictType(ConflictType.EVENT_DELETED_EXTERNALLY)
                .conflictReason("Remote event missing")
                .resolutionStatus(ConflictResolutionStatus.PENDING)
                .build());

        mockMvc.perform(get("/api/v1/calendar/analytics/efficiency")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conflictsResolved", is(1)))
                .andExpect(jsonPath("$.data.conflictsPending", is(1)))
                .andExpect(jsonPath("$.data.averageLeadTimeHours", greaterThanOrEqualTo(0.0)));
    }

    @Test
    @DisplayName("23.6 - Operational health returns reminder delivery, sync health, and automation stats")
    void testOperationalHealth_RemindersSyncAndAutomationStats() throws Exception {
        LocalDateTime now = LocalDateTime.now();

        // Calendar Event
        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calendarA)
                .title("Reminder Event")
                .startTime(now.plusHours(2))
                .endTime(now.plusHours(3))
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .createdBy(recruiter)
                .build());

        // Reminder records
        reminderRepository.save(CalendarReminder.builder()
                .event(event)
                .user(recruiter)
                .status(CalendarReminderStatus.SENT)
                .remindAt(now.minusHours(1))
                .idempotencyKey(UUID.randomUUID().toString())
                .build());

        // Sync history
        syncHistoryRepository.save(CalendarSyncHistory.builder()
                .calendarConnection(connectionA)
                .user(recruiter)
                .direction("OUTBOUND")
                .status("SUCCESS")
                .startedAt(now.minusMinutes(30))
                .completedAt(now.minusMinutes(29))
                .build());

        // Automation rule & execution
        AutomationRule rule = automationRuleRepository.save(AutomationRule.builder()
                .name("Interview Auto Feedback Rule")
                .companyId(companyA.getId())
                .eventType(EventType.INTERVIEW_COMPLETED)
                .actionType(ActionType.TRIGGER_WEBHOOK)
                .actionConfig("{\"url\":\"https://webhook.site/test\"}")
                .enabled(true)
                .build());

        automationExecutionRepository.save(AutomationExecution.builder()
                .eventId(UUID.randomUUID().toString())
                .ruleId(rule.getId())
                .actionType(ActionType.TRIGGER_WEBHOOK)
                .companyId(companyA.getId())
                .status(ExecutionStatus.SUCCESS)
                .build());

        mockMvc.perform(get("/api/v1/calendar/analytics/operations")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sentReminders", is(1)))
                .andExpect(jsonPath("$.data.reminderDeliveryRate", is(100.0)))
                .andExpect(jsonPath("$.data.successfulSyncOperations", is(1)))
                .andExpect(jsonPath("$.data.totalAutomationExecutions", is(1)))
                .andExpect(jsonPath("$.data.automationSuccessRate", is(100.0)));
    }

    @Test
    @DisplayName("23.7 - Detailed report returns paginated drilldown rows")
    void testDetailedReport_PaginationAndFilters() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        createInterview(companyA, interviewerA, InterviewStatus.SCHEDULED, now.minusDays(2), 60);
        createInterview(companyA, interviewerA, InterviewStatus.COMPLETED, now.minusDays(1), 60);

        mockMvc.perform(get("/api/v1/calendar/analytics/reports")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.totalElements", is(2)))
                .andExpect(jsonPath("$.data.totalPages", is(1)));
    }

    @Test
    @DisplayName("23.8 - CSV export escapes formula injection (=, +, -, @) and attaches UTF-8 BOM")
    void testReportCsvExport_FormulaInjectionNeutralizationAndHeaders() throws Exception {
        LocalDateTime now = LocalDateTime.now();

        // Create an interview with potentially malicious candidate details and formula name
        User evilCandidate = userRepository.save(User.builder()
                .firstName("=cmd|'/C calc'!A0")
                .lastName("Dangerous")
                .name("=cmd|'/C calc'!A0")
                .email("+hack@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        JobApplication application = jobApplicationRepository.save(JobApplication.builder()
                .user(evilCandidate)
                .companyName(companyA.getName())
                .jobTitle("Security Researcher")
                .status(ApplicationStatus.APPLIED)
                .build());

        interviewRepository.save(Interview.builder()
                .application(application)
                .interviewer(interviewerA)
                .interviewerName(interviewerA.getName())
                .interviewerEmail(interviewerA.getEmail())
                .interviewType(InterviewType.TECHNICAL_ROUND)
                .round(InterviewRound.TECHNICAL)
                .interviewTitle("@Dangerous Title")
                .scheduledAt(now.minusDays(1))
                .durationMinutes(60)
                .status(InterviewStatus.SCHEDULED)
                .build());

        byte[] csvBytes = mockMvc.perform(get("/api/v1/calendar/analytics/export")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("calendar-analytics-report")))
                .andReturn().getResponse().getContentAsByteArray();

        // Verify UTF-8 BOM
        assertThat(csvBytes.length).isGreaterThan(3);
        assertThat(csvBytes[0]).isEqualTo((byte) 0xEF);
        assertThat(csvBytes[1]).isEqualTo((byte) 0xBB);
        assertThat(csvBytes[2]).isEqualTo((byte) 0xBF);

        String csvContent = new String(csvBytes, 3, csvBytes.length - 3, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csvContent).contains("Interview ID,Interview Title,Job Title");
        // Verify formula injection sanitization: prepended single quote (')
        assertThat(csvContent).contains("'=cmd|'/C calc'!A0");
        assertThat(csvContent).contains("'+hack@example.com");
        assertThat(csvContent).contains("'@Dangerous Title");
    }

    @Test
    @DisplayName("23.9 - Tenant isolation strictly blocks recruiter from accessing foreign company analytics")
    void testTenantIsolation_PreventsCrossCompanyAccess() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/analytics/overview")
                        .header("Authorization", "Bearer " + otherRecruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/calendar/analytics/export")
                        .header("Authorization", "Bearer " + otherRecruiterToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("23.10 - Super Admin can access platform-level aggregated analytics across companies")
    void testSuperAdmin_CanAccessPlatformLevelAggregate() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        createInterview(companyA, interviewerA, InterviewStatus.COMPLETED, now.minusDays(2), 60);
        createInterview(companyB, otherRecruiter, InterviewStatus.SCHEDULED, now.minusDays(1), 60);

        mockMvc.perform(get("/api/v1/calendar/analytics/overview")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalScheduled", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.completedInterviews", greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("23.11 - Metric Dictionary returns comprehensive business definitions and formulas")
    void testMetricDefinitions_ReturnsCompleteGlossary() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/analytics/metadata")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(10))))
                .andExpect(jsonPath("$.data[?(@.metricKey == 'TOTAL_SCHEDULED_INTERVIEWS')].formula").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.metricKey == 'NO_SHOW_RATE')].formula").value(hasItem(containsString("completed + no_show"))))
                .andExpect(jsonPath("$.data[?(@.metricKey == 'CANCELLATION_RATE')].formula").value(hasItem(containsString("cancelled / total_scheduled"))));
    }
}
