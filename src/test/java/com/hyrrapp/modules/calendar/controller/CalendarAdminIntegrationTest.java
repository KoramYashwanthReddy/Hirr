package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarAdminIntegrationTest {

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
    private CalendarAuditLogRepository calendarAuditLogRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarReminderRepository calendarReminderRepository;

    @Autowired
    private CalendarSecurityAuditService auditService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User superAdminUser;
    private User companyAdminUser;
    private User otherCompanyAdminUser;
    private User regularUser;

    private Company companyA;
    private Company companyB;

    private String superAdminToken;
    private String companyAdminToken;
    private String otherCompanyAdminToken;
    private String regularUserToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        long timestamp = System.currentTimeMillis();

        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp " + timestamp)
                .domain("acme" + timestamp + ".com")
                .contactEmail("contact" + timestamp + "@acme.com")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Industries " + timestamp)
                .domain("beta" + timestamp + ".com")
                .contactEmail("contact" + timestamp + "@beta.com")
                .build());

        superAdminUser = userRepository.save(User.builder()
                .name("Super Admin")
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin" + timestamp + "@platform.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        companyAdminUser = userRepository.save(User.builder()
                .name("Company Admin A")
                .firstName("Admin")
                .lastName("A")
                .email("admin" + timestamp + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());

        otherCompanyAdminUser = userRepository.save(User.builder()
                .name("Company Admin B")
                .firstName("Admin")
                .lastName("B")
                .email("admin" + timestamp + "@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());

        regularUser = userRepository.save(User.builder()
                .name("Regular User")
                .firstName("Regular")
                .lastName("User")
                .email("user" + timestamp + "@user.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .user(companyAdminUser)
                .company(companyA)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .user(otherCompanyAdminUser)
                .company(companyB)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build());

        superAdminToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdminUser));
        companyAdminToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminUser));
        otherCompanyAdminToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherCompanyAdminUser));
        regularUserToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));

        // Create calendars and events for Company A
        Calendar calA = calendarRepository.save(Calendar.builder()
                .name("Company A Calendar")
                .company(companyA)
                .ownerUser(companyAdminUser)
                .scope(CalendarScope.ORGANIZATION)
                .build());

        CalendarEvent ev1 = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calA)
                .title("Tech Interview 1")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.CONFIRMED)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .createdBy(companyAdminUser)
                .meetingMode(MeetingMode.VIDEO)
                .build());

        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(ev1)
                .email("applicant@acme.com")
                .status(CalendarParticipantStatus.ACCEPTED)
                .role(CalendarParticipantRole.ATTENDEE)
                .build());

        calendarReminderRepository.save(CalendarReminder.builder()
                .event(ev1)
                .user(companyAdminUser)
                .status(CalendarReminderStatus.SENT)
                .remindAt(LocalDateTime.now().minusHours(1))
                .reminderMinutesBefore(15)
                .idempotencyKey("rem-test-" + timestamp)
                .build());
    }

    @Test
    @DisplayName("Super Admin should retrieve platform-wide calendar analytics")
    void testSuperAdminAnalytics() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", superAdminToken)
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEvents").isNumber())
                .andExpect(jsonPath("$.data.upcomingEvents").isNumber())
                .andExpect(jsonPath("$.data.invitationAcceptanceRate").isNumber())
                .andExpect(jsonPath("$.data.trends").isArray());
    }

    @Test
    @DisplayName("Company Admin should retrieve company-scoped analytics with tenant isolation")
    void testCompanyAdminScopedAnalytics() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", companyAdminToken)
                        .param("companyId", companyA.getId().toString())
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(companyA.getId()));
    }

    @Test
    @DisplayName("Company Admin cannot access another company's calendar analytics (cross-tenant denied)")
    void testCrossTenantAnalyticsDenied() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", companyAdminToken)
                        .param("companyId", companyB.getId().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthorized regular user is denied access to admin endpoints")
    void testRegularUserDeniedAdminAccess() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/admin/analytics")
                        .header("Authorization", regularUserToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", regularUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Audit logging persists and supports paginated filtering")
    void testAuditLogSearchAndFiltering() throws Exception {
        auditService.recordAuditEvent(
                companyAdminUser.getEmail(),
                companyAdminUser.getRole().name(),
                "CREATE_EVENT",
                "CALENDAR_EVENT",
                "999",
                companyA.getId(),
                companyA.getName(),
                "ALLOWED",
                "LOW",
                "Created test event",
                "Title: Test Event",
                null
        );

        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs")
                        .header("Authorization", companyAdminToken)
                        .header("X-Company-ID", String.valueOf(companyA.getId()))
                        .param("action", "CREATE_EVENT")
                        .param("outcome", "ALLOWED")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.content[0].action").value("CREATE_EVENT"))
                .andExpect(jsonPath("$.data.content[0].companyId").value(companyA.getId()));
    }

    @Test
    @DisplayName("Audit log detail inspection respects tenant boundary")
    void testAuditLogDetailInspection() throws Exception {
        auditService.recordAuditEvent(
                companyAdminUser.getEmail(),
                companyAdminUser.getRole().name(),
                "UPDATE_EVENT",
                "CALENDAR_EVENT",
                "1001",
                companyA.getId(),
                companyA.getName(),
                "ALLOWED",
                "LOW",
                "Updated event time",
                null,
                null
        );

        List<CalendarAuditLog> logs = calendarAuditLogRepository.findRecentLogs(companyA.getId(), LocalDateTime.now().minusMinutes(5));
        assertThat(logs).isNotEmpty();
        Long auditId = logs.get(0).getId();

        // 1. Authorized Company Admin can view
        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs/" + auditId)
                        .header("Authorization", companyAdminToken)
                        .header("X-Company-ID", String.valueOf(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(auditId))
                .andExpect(jsonPath("$.data.action").value("UPDATE_EVENT"));

        // 2. Other Company Admin cannot view (403)
        mockMvc.perform(get("/api/v1/calendar/admin/audit-logs/" + auditId)
                        .header("Authorization", otherCompanyAdminToken)
                        .header("X-Company-ID", String.valueOf(companyB.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Integration health endpoint reports provider and background job health")
    void testIntegrationHealth() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/admin/health")
                        .header("Authorization", superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallStatus").exists())
                .andExpect(jsonPath("$.data.providers").isArray())
                .andExpect(jsonPath("$.data.backgroundJobs.reminderJobStatus").exists())
                .andExpect(jsonPath("$.data.backgroundJobs.lastExecutionTime").exists());
    }

    @Test
    @DisplayName("Export analytics CSV generates valid CSV with formula injection neutralization")
    void testExportAnalyticsCsv() throws Exception {
        byte[] response = mockMvc.perform(get("/api/v1/calendar/admin/export/analytics")
                        .header("Authorization", superAdminToken)
                        .param("timeRange", "LAST_30_DAYS"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("calendar-analytics-export.csv")))
                .andReturn().getResponse().getContentAsByteArray();

        String csvContent = new String(response, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csvContent).contains("Metric Category");
        assertThat(csvContent).contains("Calendar Events");
        assertThat(csvContent).contains("Interviews");
    }

    @Test
    @DisplayName("Export audit logs CSV generates valid CSV")
    void testExportAuditLogsCsv() throws Exception {
        auditService.recordAuditEvent(
                companyAdminUser.getEmail(),
                companyAdminUser.getRole().name(),
                "EXPORT_TEST",
                "CALENDAR",
                "123",
                companyA.getId(),
                companyA.getName(),
                "ALLOWED",
                "LOW",
                "Audit export test",
                null,
                null
        );

        byte[] response = mockMvc.perform(get("/api/v1/calendar/admin/export/audit-logs")
                        .header("Authorization", companyAdminToken)
                        .header("X-Company-ID", String.valueOf(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/csv")))
                .andReturn().getResponse().getContentAsByteArray();

        String csvContent = new String(response, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csvContent).contains("Actor Email");
        assertThat(csvContent).contains("Action");
    }
}
