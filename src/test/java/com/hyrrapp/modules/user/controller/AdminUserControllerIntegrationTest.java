package com.hyrrapp.modules.user.controller;

import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AdminUserControllerIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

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

    private User createUser(String name, String email, String password, Role role, boolean active) {
        User user = User.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(active)
                .build();
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Should list all users when accessed by ADMIN")
    void testGetAllUsersAsAdmin() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        createUser("User One", "user1@example.com", "Pass12345", Role.USER, true);
        createUser("User Two", "user2@example.com", "Pass12345", Role.USER, true);

        String adminToken = generateToken(admin);

        mockMvc.perform(get("/api/admin/users?page=0&size=10")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[0].password").doesNotExist());
    }

    @Test
    @DisplayName("Should return 403 Forbidden when normal USER accesses GET /api/admin/users")
    void testGetAllUsersAsUserForbidden() throws Exception {
        User user = createUser("Regular User", "user@example.com", "Pass12345", Role.USER, true);
        String userToken = generateToken(user);

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return user details when accessed by ADMIN")
    void testGetUserByIdAsAdmin() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        User target = createUser("Target User", "target@example.com", "Pass12345", Role.USER, true);

        String adminToken = generateToken(admin);

        mockMvc.perform(get("/api/admin/users/" + target.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(target.getId()))
                .andExpect(jsonPath("$.data.name").value("Target User"))
                .andExpect(jsonPath("$.data.email").value("target@example.com"))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("Should return 404 Not Found when ADMIN requests non-existent user ID")
    void testGetUserByIdNotFound() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        String adminToken = generateToken(admin);

        mockMvc.perform(get("/api/admin/users/9999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return 403 Forbidden when USER accesses GET /api/admin/users/{id}")
    void testGetUserByIdAsUserForbidden() throws Exception {
        User user = createUser("Regular User", "user@example.com", "Pass12345", Role.USER, true);
        String userToken = generateToken(user);

        mockMvc.perform(get("/api/admin/users/" + user.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should allow ADMIN to deactivate and reactivate another user")
    void testUpdateUserStatusFlow() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        User user = createUser("Regular User", "user@example.com", "Pass12345", Role.USER, true);

        String adminToken = generateToken(admin);

        // 1. Deactivate user
        UpdateUserStatusRequest deactivateReq = UpdateUserStatusRequest.builder().active(false).build();
        mockMvc.perform(put("/api/admin/users/" + user.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deactivateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // 2. Verify deactivated user cannot log in
        LoginRequest loginRequest = LoginRequest.builder()
                .email("user@example.com")
                .password("Pass12345")
                .build();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized());

        // 3. Reactivate user
        UpdateUserStatusRequest activateReq = UpdateUserStatusRequest.builder().active(true).build();
        mockMvc.perform(put("/api/admin/users/" + user.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(activateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));

        // 4. Verify reactivated user can log in again
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isString());
    }

    @Test
    @DisplayName("Should prevent ADMIN from deactivating their own account")
    void testAdminCannotDeactivateSelf() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        String adminToken = generateToken(admin);

        UpdateUserStatusRequest deactivateReq = UpdateUserStatusRequest.builder().active(false).build();

        mockMvc.perform(put("/api/admin/users/" + admin.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deactivateReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("You cannot deactivate your own account"));

        User checkAdmin = userRepository.findById(admin.getId()).orElse(null);
        assertThat(checkAdmin).isNotNull();
        assertThat(checkAdmin.isActive()).isTrue();
    }

    @Test
    @DisplayName("Should allow ADMIN to delete another user")
    void testDeleteUserAsAdmin() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        User user = createUser("Regular User", "user@example.com", "Pass12345", Role.USER, true);
        String adminToken = generateToken(admin);

        mockMvc.perform(delete("/api/admin/users/" + user.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        User deletedUser = userRepository.findById(user.getId()).orElse(null);
        assertThat(deletedUser).isNotNull();
        assertThat(deletedUser.isDeleted()).isTrue();
    }

    @Test
    @DisplayName("Should prevent ADMIN from deleting their own account")
    void testAdminCannotDeleteSelf() throws Exception {
        User admin = createUser("Admin User", "admin@example.com", "AdminPass123", Role.ADMIN, true);
        String adminToken = generateToken(admin);

        mockMvc.perform(delete("/api/admin/users/" + admin.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("You cannot delete your own account"));

        assertThat(userRepository.findById(admin.getId())).isPresent();
    }

    @Test
    @DisplayName("Should return 403 Forbidden when USER attempts to delete another user")
    void testDeleteUserAsUserForbidden() throws Exception {
        User user1 = createUser("User 1", "user1@example.com", "Pass12345", Role.USER, true);
        User user2 = createUser("User 2", "user2@example.com", "Pass12345", Role.USER, true);

        String user1Token = generateToken(user1);

        mockMvc.perform(delete("/api/admin/users/" + user2.getId())
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isForbidden());

        assertThat(userRepository.findById(user2.getId())).isPresent();
    }
}
