package com.hyrrapp.modules.search.controller;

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

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class ApplicationSearchControllerIntegrationTest {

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
    @DisplayName("Should search applications with multiple simultaneous filters, sorting, and pagination")
    void testComplexApplicationSearch() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        // App 1: Matches
        jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Amazon Web Services")
                .jobTitle("Senior Java Developer")
                .location("Seattle, WA")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("175000.00"))
                .appliedDate(LocalDate.of(2026, 8, 15))
                .status(ApplicationStatus.INTERVIEW)
                .notes("Strong background in Spring Boot")
                .build());

        // App 2: Different status
        jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Google")
                .jobTitle("Java Engineer")
                .location("Mountain View, CA")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("190000.00"))
                .appliedDate(LocalDate.of(2026, 8, 20))
                .status(ApplicationStatus.APPLIED)
                .build());

        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + token)
                        .param("keyword", "spring")
                        .param("status", "INTERVIEW")
                        .param("company", "amazon")
                        .param("location", "seattle")
                        .param("employmentType", "FULL_TIME")
                        .param("fromDate", "2026-08-01")
                        .param("toDate", "2026-08-31")
                        .param("minSalary", "150000")
                        .param("maxSalary", "180000")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "salary")
                        .param("sortDirection", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Amazon Web Services"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    @DisplayName("Should return empty content when no applications match search")
    void testEmptySearchMatches() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Netflix")
                .jobTitle("Backend Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + token)
                        .param("keyword", "Frontend"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @DisplayName("Strict User Isolation: User A search NEVER returns User B applications")
    void testUserIsolationInSearch() throws Exception {
        User userA = createUser("User A", "usera@example.com", "Password123", Role.USER);
        User userB = createUser("User B", "userb@example.com", "Password123", Role.USER);

        String tokenA = generateToken(userA);

        // User B has a Java Developer application
        jobApplicationRepository.save(JobApplication.builder()
                .user(userB)
                .companyName("Oracle")
                .jobTitle("Java Architect")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.INTERVIEW)
                .build());

        // User A has no applications
        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + tokenA)
                        .param("keyword", "Java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @DisplayName("Should reject invalid search parameters with 400 Bad Request")
    void testSearchValidationErrors() throws Exception {
        User user = createUser("Alice", "alice@example.com", "Password123", Role.USER);
        String token = generateToken(user);

        // Invalid sort field
        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + token)
                        .param("sortBy", "password"))
                .andExpect(status().isBadRequest());

        // Invalid date range
        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + token)
                        .param("fromDate", "2026-09-10")
                        .param("toDate", "2026-09-01"))
                .andExpect(status().isBadRequest());

        // Invalid size
        mockMvc.perform(get("/api/applications/search")
                        .header("Authorization", "Bearer " + token)
                        .param("size", "100"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Unauthenticated search returns 401 Unauthorized")
    void testUnauthenticatedSearch() throws Exception {
        mockMvc.perform(get("/api/applications/search"))
                .andExpect(status().isUnauthorized());
    }
}
