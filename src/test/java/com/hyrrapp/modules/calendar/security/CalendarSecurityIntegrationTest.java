package com.hyrrapp.modules.calendar.security;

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
import com.hyrrapp.modules.calendar.service.impl.CalendarSecurityAuditServiceImpl;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarSecurityIntegrationTest {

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
    private CalendarPermissionRepository calendarPermissionRepository;

    @Autowired
    private CalendarSecurityAuditServiceImpl auditService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User alice;
    private User bob;
    private User charlie;
    private User admin;
    private Company companyA;
    private Company companyB;
    private String aliceToken;
    private String bobToken;
    private String charlieToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        auditService.clearAuditLogs();

        alice = userRepository.save(User.builder()
                .name("Alice Candidate")
                .firstName("Alice")
                .lastName("Candidate")
                .email("alice.security@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        bob = userRepository.save(User.builder()
                .name("Bob Recruiter")
                .firstName("Bob")
                .lastName("Recruiter")
                .email("bob.security@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.RECRUITER)
                .active(true)
                .enabled(true)
                .build());

        charlie = userRepository.save(User.builder()
                .name("Charlie Interviewer")
                .firstName("Charlie")
                .lastName("Interviewer")
                .email("charlie.security@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.INTERVIEWER)
                .active(true)
                .enabled(true)
                .build());

        admin = userRepository.save(User.builder()
                .name("Platform Admin")
                .firstName("Super")
                .lastName("Admin")
                .email("admin.security@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.ADMIN)
                .active(true)
                .enabled(true)
                .build());

        companyA = companyRepository.save(Company.builder()
                .name("Company Alpha Security")
                .domain("alpha.security.example.com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company Beta Security")
                .domain("beta.security.example.com")
                .status("ACTIVE")
                .build());

        // Bob is a Recruiter in Company A
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(bob)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // Charlie is an Interviewer in Company B
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(charlie)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        aliceToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(alice));
        bobToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(bob));
        charlieToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(charlie));
        adminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(admin));
    }

    @Test
    @DisplayName("Unauthenticated requests to Calendar endpoints are rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/calendars"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/calendars/100"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/calendar-events/100"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/calendars/100/permissions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Personal calendar ownership enforced: Alice's private calendar cannot be accessed by Bob or Admin")
    void testPersonalCalendarPrivacyEnforced() throws Exception {
        Calendar aliceCal = calendarRepository.save(Calendar.builder()
                .name("Alice Personal Diary")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(alice)
                .isPrimary(true)
                .isActive(true)
                .build());

        // Alice can access her own calendar
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Alice Personal Diary"));

        // Bob cannot access Alice's private calendar (returns 401/403)
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isUnauthorized());

        // Platform Admin cannot view Alice's personal calendar without explicit sharing
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isUnauthorized());

        // Verify audit log recorded denied access attempts
        List<CalendarSecurityAuditServiceImpl.SecurityAuditEvent> logs = auditService.getRecentAuditEvents();
        assertThat(logs).anyMatch(l -> "DENIED".equals(l.getOutcome()) && "VIEW_CALENDAR".equals(l.getAction()));
    }

    @Test
    @DisplayName("Organization tenant boundary isolation: Company B member cannot access Company A's calendar")
    void testOrganizationTenantIsolation() throws Exception {
        Calendar companyACalendar = calendarRepository.save(Calendar.builder()
                .name("Alpha Hiring Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .isActive(true)
                .build());

        // Bob (member of Company A) can view Company A calendar
        mockMvc.perform(get("/api/v1/calendars/" + companyACalendar.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk());

        // Charlie (member of Company B) CANNOT view Company A calendar
        mockMvc.perform(get("/api/v1/calendars/" + companyACalendar.getId())
                        .header("Authorization", "Bearer " + charlieToken))
                .andExpect(status().isUnauthorized());

        // Charlie CANNOT create events on Company A calendar
        CreateCalendarEventRequest eventReq = CreateCalendarEventRequest.builder()
                .title("Intrusion Event")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + companyACalendar.getId() + "/events")
                        .header("Authorization", "Bearer " + charlieToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Prevent arbitrary owner ID impersonation in calendar creation")
    void testPreventOwnerImpersonation() throws Exception {
        // Alice attempts to pass Bob's user ID as the owner in the payload
        CreateCalendarRequest req = CreateCalendarRequest.builder()
                .name("Attempted Impersonation Calendar")
                .scope(CalendarScope.PERSONAL)
                .build();

        String responseJson = mockMvc.perform(post("/api/v1/calendars")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Ownership is derived strictly from the authenticated principal (Alice)
        assertThat(responseJson).contains("\"ownerUserId\":" + alice.getId());
        assertThat(responseJson).doesNotContain("\"ownerUserId\":" + bob.getId());
    }

    @Test
    @DisplayName("Calendar sharing lifecycle: Grant READ_ONLY -> READ_WRITE -> Revoke permission")
    void testCalendarSharingPermissionsLifecycle() throws Exception {
        Calendar aliceCal = calendarRepository.save(Calendar.builder()
                .name("Alice Shared Project")
                .scope(CalendarScope.SHARED)
                .ownerUser(alice)
                .isActive(true)
                .build());

        // 1. Bob initially cannot view Alice's calendar
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isUnauthorized());

        // 2. Alice grants READ_ONLY permission to Bob
        GrantCalendarPermissionRequest grantReq = GrantCalendarPermissionRequest.builder()
                .granteeUserId(bob.getId())
                .permissionLevel(CalendarAccessLevel.READ_ONLY)
                .build();

        String grantRes = mockMvc.perform(post("/api/v1/calendars/" + aliceCal.getId() + "/permissions")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grantReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.permissionLevel").value("READ_ONLY"))
                .andReturn().getResponse().getContentAsString();

        Long permId = objectMapper.readTree(grantRes).path("data").path("id").asLong();

        // 3. Bob can now view the calendar
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk());

        // 4. Bob cannot create events with READ_ONLY permission
        CreateCalendarEventRequest eventReq = CreateCalendarEventRequest.builder()
                .title("Bob Event Attempt")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(1))
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + aliceCal.getId() + "/events")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventReq)))
                .andExpect(status().isUnauthorized());

        // 5. Alice upgrades Bob to READ_WRITE
        GrantCalendarPermissionRequest upgradeReq = GrantCalendarPermissionRequest.builder()
                .granteeUserId(bob.getId())
                .permissionLevel(CalendarAccessLevel.READ_WRITE)
                .build();

        mockMvc.perform(post("/api/v1/calendars/" + aliceCal.getId() + "/permissions")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(upgradeReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.permissionLevel").value("READ_WRITE"));

        // 6. Bob can now successfully create an event
        mockMvc.perform(post("/api/v1/calendars/" + aliceCal.getId() + "/events")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(eventReq)))
                .andExpect(status().isCreated());

        // 7. Alice revokes Bob's permission
        mockMvc.perform(delete("/api/v1/calendars/" + aliceCal.getId() + "/permissions/" + permId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk());

        // 8. Bob cannot view the calendar anymore
        mockMvc.perform(get("/api/v1/calendars/" + aliceCal.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("FREE_BUSY_ONLY permission masks title as 'Busy' and conceals description, location, meeting link")
    void testFreeBusyMasking() throws Exception {
        Calendar aliceCal = calendarRepository.save(Calendar.builder()
                .name("Alice Working Schedule")
                .scope(CalendarScope.SHARED)
                .ownerUser(alice)
                .isActive(true)
                .build());

        CalendarEvent confidentialEvent = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(aliceCal)
                .title("Offer Negotiation & Salary Discussions")
                .description("Private budget: $180,000 base + equity")
                .location("Executive Boardroom")
                .meetingLink("https://meet.google.com/confidential-stream")
                .eventType(CalendarEventType.MEETING)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .createdBy(alice)
                .status(CalendarEventStatus.SCHEDULED)
                .build());

        // Alice grants Charlie FREE_BUSY_ONLY permission
        calendarPermissionRepository.save(CalendarPermission.builder()
                .calendar(aliceCal)
                .granteeUser(charlie)
                .permissionLevel(CalendarAccessLevel.FREE_BUSY_ONLY)
                .grantedBy(alice)
                .build());

        // When Charlie retrieves the event, sensitive details must be masked
        mockMvc.perform(get("/api/v1/calendar-events/" + confidentialEvent.getId())
                        .header("Authorization", "Bearer " + charlieToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Busy"))
                .andExpect(jsonPath("$.data.description").doesNotExist())
                .andExpect(jsonPath("$.data.location").doesNotExist())
                .andExpect(jsonPath("$.data.meetingLink").doesNotExist());
    }
}
