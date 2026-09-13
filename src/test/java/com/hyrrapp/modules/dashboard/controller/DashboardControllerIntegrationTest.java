package com.hyrrapp.modules.dashboard.controller;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class DashboardControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        interviewStatusHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        applicationStatusHistoryRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String name, String email, String password, Role role) {
        User user = User.builder()
                .name(name)
                .email(email.trim().toLowerCase())
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(true)
                .build();
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Should return complete dashboard overview for authenticated user")
    void testGetDashboardOverview() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Amazon")
                .jobTitle("SDE II")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        interviewRepository.save(Interview.builder()
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .build());

        mockMvc.perform(get("/api/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.summary.totalApplications").value(1))
                .andExpect(jsonPath("$.data.summary.interviews").value(1))
                .andExpect(jsonPath("$.data.applications.totalApplications").value(1))
                .andExpect(jsonPath("$.data.interviews.totalInterviews").value(1))
                .andExpect(jsonPath("$.data.conversion.interviewApplications").value(1))
                .andExpect(jsonPath("$.data.upcomingInterviews.length()").value(1));
    }

    @Test
    @DisplayName("Should return all individual analytics endpoints accurately")
    void testIndividualAnalyticsEndpoints() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Netflix")
                .jobTitle("Senior Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.OFFER)
                .build());

        // 1. GET /api/dashboard/summary
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(1))
                .andExpect(jsonPath("$.data.offers").value(1));

        // 2. GET /api/dashboard/applications
        mockMvc.perform(get("/api/dashboard/applications").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(1))
                .andExpect(jsonPath("$.data.statusDistribution.OFFER").value(1));

        // 3. GET /api/dashboard/applications/status-distribution
        mockMvc.perform(get("/api/dashboard/applications/status-distribution").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("OFFER"));

        // 4. GET /api/dashboard/applications/trend
        mockMvc.perform(get("/api/dashboard/applications/trend?period=7d").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        // 5. GET /api/dashboard/conversion
        mockMvc.perform(get("/api/dashboard/conversion").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.offerRate").value(100.00));

        // 6. GET /api/dashboard/activity-summary
        mockMvc.perform(get("/api/dashboard/activity-summary").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicationsLast7Days").value(1));
    }

    @Test
    @DisplayName("Should reject unauthenticated dashboard access with 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Strict User Isolation: User A and User B dashboards are completely isolated")
    void testMultiUserDashboardIsolation() throws Exception {
        User userA = createUser("User A", "usera@example.com", "Password123", Role.USER);
        User userB = createUser("User B", "userb@example.com", "Password123", Role.USER);

        String tokenA = generateToken(userA);
        String tokenB = generateToken(userB);

        // User A has 1 application
        jobApplicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Company A")
                .jobTitle("Role A")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        // User B has 3 applications
        for (int i = 1; i <= 3; i++) {
            jobApplicationRepository.save(JobApplication.builder()
                    .user(userB)
                    .companyName("Company B " + i)
                    .jobTitle("Role B " + i)
                    .appliedDate(LocalDate.now())
                    .status(ApplicationStatus.INTERVIEW)
                    .build());
        }

        // Check User A summary -> totalApplications = 1
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(1));

        // Check User B summary -> totalApplications = 3
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(3));
    }

    @Test
    @DisplayName("Should validate query parameters and reject invalid values with 400 Bad Request")
    void testQueryParamValidations() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        // Invalid period
        mockMvc.perform(get("/api/dashboard/applications/trend?period=unknown")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid period: 'unknown'. Supported periods are: 7d, 30d, 90d, 1y"));

        // Invalid upcoming interview limit
        mockMvc.perform(get("/api/dashboard/interviews/upcoming?limit=0")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Invalid recent activity limit
        mockMvc.perform(get("/api/dashboard/recent-activity?limit=100")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }
}
