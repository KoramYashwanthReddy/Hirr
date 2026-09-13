package com.hyrrapp.modules.application.controller;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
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

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AdminJobApplicationControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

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
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String name, String email, String password, Role role) {
        User user = User.builder()
                .name(name)
                .email(email)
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
    @DisplayName("Should allow ADMIN to view applications across all users")
    void testAdminCanViewAllApplications() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN);
        User user1 = createUser("User One", "user1@example.com", "Pass12345", Role.USER);
        User user2 = createUser("User Two", "user2@example.com", "Pass12345", Role.USER);

        String adminToken = generateToken(admin);

        jobApplicationRepository.save(JobApplication.builder()
                .user(user1)
                .companyName("Company 1")
                .jobTitle("Role 1")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        jobApplicationRepository.save(JobApplication.builder()
                .user(user2)
                .companyName("Company 2")
                .jobTitle("Role 2")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        mockMvc.perform(get("/api/admin/applications?page=0&size=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.totalElements").value(2));
    }

    @Test
    @DisplayName("Should return 403 Forbidden when normal USER accesses GET /api/admin/applications")
    void testUserForbiddenOnAdminApplications() throws Exception {
        User user = createUser("Normal User", "user@example.com", "Pass12345", Role.USER);
        String userToken = generateToken(user);

        mockMvc.perform(get("/api/admin/applications")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when unauthenticated client accesses GET /api/admin/applications")
    void testUnauthenticatedOnAdminApplications() throws Exception {
        mockMvc.perform(get("/api/admin/applications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
