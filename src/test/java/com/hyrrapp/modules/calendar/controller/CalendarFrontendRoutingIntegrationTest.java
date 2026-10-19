package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CalendarFrontendRoutingIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private MockMvc mockMvc;
    private String userToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        User user = userRepository.findByEmail("test.user.mod4@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .name("Module Four User")
                        .firstName("Module")
                        .lastName("Four")
                        .email("test.user.mod4@hyrrapp.com")
                        .password(passwordEncoder.encode("Password@123"))
                        .role(Role.USER)
                        .active(true)
                        .enabled(true)
                        .build()));

        UserPrincipal principal = UserPrincipal.create(user);
        userToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Shared calendar CSS and JS static resources are served with 200 OK")
    void testSharedCalendarAssetsServed() throws Exception {
        mockMvc.perform(get("/css/calendar/shared-calendar.css"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/calendar/calendar-view.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/calendar/calendar-client.js"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 1: SUPER_ADMIN calendar page loads with 200 OK")
    void testSuperAdminCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/superadmin/calendar/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 2: ADMIN main console and calendar view handler load with 200 OK")
    void testAdminCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/admin/index.html"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/app/admin/calendar/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 3: COMPANY_OWNER calendar page loads with 200 OK")
    void testCompanyOwnerCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/company-owner/calendar/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 4: COMPANY_ADMIN calendar page loads with 200 OK")
    void testCompanyAdminCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/company-admin/calendar/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 5: RECRUITER calendar page loads with 200 OK")
    void testRecruiterCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/recruiter/calendar/calendar.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 6: HIRING_MANAGER calendar page loads with 200 OK")
    void testHiringManagerCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/hiring-manager/calendar/index.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 7: INTERVIEWER calendar page loads with 200 OK")
    void testInterviewerCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/interviewer/calendar/calendar.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Role 8: USER calendar page loads with 200 OK")
    void testUserCalendarRoute() throws Exception {
        mockMvc.perform(get("/app/user/calendar/calendar.html"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("All 8 navigation files have active calendar entries and routes")
    void testNavigationRegistrationAcrossAllEightRoles() throws Exception {
        // 1. Super Admin
        String saSidebar = Files.readString(Paths.get("src/main/resources/static/app/superadmin/components/sidebar/sidebar.js"));
        assertThat(saSidebar).contains("/app/superadmin/calendar/");
        assertThat(saSidebar).contains("isCalendar");

        // 2. Admin
        String adminSidebar = Files.readString(Paths.get("src/main/resources/static/app/admin/navigation/sidebar.html"));
        assertThat(adminSidebar).contains("data-view=\"calendar\"");
        assertThat(adminSidebar).contains("data-route=\"/app/admin/calendar\"");

        // 3. Company Owner
        String coSidebar = Files.readString(Paths.get("src/main/resources/static/app/company-owner/layout/sidebar/sidebar.html"));
        assertThat(coSidebar).contains("/app/company-owner/calendar/");

        // 4. Company Admin
        String caSidebar = Files.readString(Paths.get("src/main/resources/static/app/company-admin/layout/sidebar/sidebar.html"));
        assertThat(caSidebar).contains("/app/company-admin/calendar/");

        // 5. Recruiter
        String rcSidebar = Files.readString(Paths.get("src/main/resources/static/app/recruiter/layout/sidebar/sidebar.js"));
        assertThat(rcSidebar).contains("/app/recruiter/calendar/calendar.html");

        // 6. Hiring Manager
        String hmDashboard = Files.readString(Paths.get("src/main/resources/static/app/hiring-manager/dashboard/index.html"));
        assertThat(hmDashboard).contains("/app/hiring-manager/calendar/");

        // 7. Interviewer
        String ivSidebar = Files.readString(Paths.get("src/main/resources/static/app/interviewer/layout/sidebar/sidebar.js"));
        assertThat(ivSidebar).contains("/app/interviewer/calendar/calendar.html");

        // 8. User
        String usrSidebar = Files.readString(Paths.get("src/main/resources/static/app/user/layout/sidebar/sidebar.js"));
        assertThat(usrSidebar).contains("/app/user/calendar/calendar.html");
    }

    @Test
    @DisplayName("Calendar API endpoints respond correctly to authenticated client")
    void testCalendarApiIntegration() throws Exception {
        mockMvc.perform(get("/api/v1/calendars")
                        .header("Authorization", userToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/calendars/events")
                        .header("Authorization", userToken))
                .andExpect(status().isOk());
    }
}
