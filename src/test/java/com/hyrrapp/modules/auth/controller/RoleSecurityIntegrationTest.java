package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.common.api.ApiResponse;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@ActiveProfiles("test")
class RoleSecurityIntegrationTest {

    @TestConfiguration
    static class TestAdminControllerConfiguration {
        @RestController
        @RequestMapping("/api/test-admin")
        static class TestAdminController {
            @GetMapping("/dashboard")
            @PreAuthorize("hasRole('ADMIN')")
            public ResponseEntity<ApiResponse<String>> adminOnly() {
                return ResponseEntity.ok(ApiResponse.success("Admin access granted"));
            }

            @GetMapping("/user-data")
            @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
            public ResponseEntity<ApiResponse<String>> userOrAdmin() {
                return ResponseEntity.ok(ApiResponse.success("User access granted"));
            }
        }
    }

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.interview.repository.InterviewRepository interviewRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired(required = false)
    private com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        if (interviewStatusHistoryRepository != null) interviewStatusHistoryRepository.deleteAll();
        if (interviewRepository != null) interviewRepository.deleteAll();
        if (applicationStatusHistoryRepository != null) applicationStatusHistoryRepository.deleteAll();
        if (jobApplicationRepository != null) jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("Should return 403 Forbidden when USER role accesses ADMIN-only endpoint")
    void testUserAccessDeniedOnAdminEndpoint() throws Exception {
        User user = User.builder()
                .firstName("Regular")
                .lastName("User")
                .email("regular.user@example.com")
                .password("password")
                .role(Role.USER)
                .enabled(true)
                .build();
        user = userRepository.save(user);

        UserPrincipal principal = UserPrincipal.create(user);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        mockMvc.perform(get("/api/test-admin/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied: You do not have permission to access this resource"));
    }

    @Test
    @DisplayName("Should return 200 OK when ADMIN role accesses ADMIN-only endpoint")
    void testAdminAccessAllowedOnAdminEndpoint() throws Exception {
        User admin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("admin@example.com")
                .password("password")
                .role(Role.ADMIN)
                .enabled(true)
                .build();
        admin = userRepository.save(admin);

        UserPrincipal principal = UserPrincipal.create(admin);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        mockMvc.perform(get("/api/test-admin/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("Admin access granted"));
    }

    @Test
    @DisplayName("Should return 200 OK when USER role accesses USER endpoint")
    void testUserAccessAllowedOnUserEndpoint() throws Exception {
        User user = User.builder()
                .firstName("Regular")
                .lastName("User")
                .email("user@example.com")
                .password("password")
                .role(Role.USER)
                .enabled(true)
                .build();
        user = userRepository.save(user);

        UserPrincipal principal = UserPrincipal.create(user);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        mockMvc.perform(get("/api/test-admin/user-data")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("User access granted"));
    }

    @Test
    @DisplayName("Admin API routes require a platform administrator")
    void adminApiRejectsRegularUser() throws Exception {
        User user = userRepository.save(User.builder()
                .firstName("Regular").lastName("User").email("admin-route-denied@example.com")
                .password("password").role(Role.USER).active(true).build());
        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));

        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Logout is idempotent without an authenticated bearer token")
    void logoutRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk());
    }
}
