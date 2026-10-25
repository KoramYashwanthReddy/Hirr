package com.hyrrapp.modules.user.controller;

import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.ChangePasswordRequest;
import com.hyrrapp.modules.user.dto.UpdateUserRequest;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class UserControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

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
        userSkillRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String createAndAuthenticateUser(String name, String email, String password, Role role, boolean active) {
        User user = User.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(active)
                .build();
        user = userRepository.save(user);

        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Should retrieve own profile on GET /api/users/me")
    void testGetOwnProfileSuccess() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "Password123", Role.USER, true);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Alice Johnson"))
                .andExpect(jsonPath("$.data.email").value("alice@example.com"))
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.password").doesNotExist());
    }

    @Test
    @DisplayName("Should return 401 Unauthorized on GET /api/users/me when unauthenticated")
    void testGetOwnProfileUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Should return 401 Unauthorized on GET /api/users/me when user is deactivated")
    void testGetOwnProfileDeactivatedUser() throws Exception {
        String token = createAndAuthenticateUser("Disabled User", "disabled@example.com", "Password123", Role.USER, false);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should update own profile name and email on PUT /api/users/me")
    void testUpdateOwnProfileSuccess() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "Password123", Role.USER, true);

        UpdateUserRequest updateRequest = UpdateUserRequest.builder()
                .name("Alice Smith")
                .email("alice.smith@example.com")
                .build();

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Alice Smith"))
                .andExpect(jsonPath("$.data.email").value("alice.smith@example.com"));

        User updatedUser = userRepository.findByEmail("alice.smith@example.com").orElse(null);
        assertThat(updatedUser).isNotNull();
        assertThat(updatedUser.getName()).isEqualTo("Alice Smith");
        assertThat(updatedUser.getRole()).isEqualTo(Role.USER);
        assertThat(updatedUser.isActive()).isTrue();
    }

    @Test
    @DisplayName("Should reject profile update with 409 Conflict if email is already taken")
    void testUpdateOwnProfileDuplicateEmail() throws Exception {
        createAndAuthenticateUser("Existing User", "existing@example.com", "Password123", Role.USER, true);
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "Password123", Role.USER, true);

        UpdateUserRequest updateRequest = UpdateUserRequest.builder()
                .name("Alice Updated")
                .email("existing@example.com")
                .build();

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("User with email 'existing@example.com' already exists"));
    }

    @Test
    @DisplayName("Should reject profile update with 400 Bad Request on invalid fields")
    void testUpdateOwnProfileValidationFailure() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "Password123", Role.USER, true);

        UpdateUserRequest updateRequest = UpdateUserRequest.builder()
                .name("N".repeat(101))
                .email("invalid-email-format")
                .build();

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    @DisplayName("Should successfully change password and allow new password authentication")
    void testChangePasswordSuccess() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "OldPassword123", Role.USER, true);

        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("OldPassword123")
                .newPassword("BrandNewPassword456")
                .build();

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Password changed successfully"));

        // Verify old password no longer authenticates
        LoginRequest oldLogin = LoginRequest.builder()
                .email("alice@example.com")
                .password("OldPassword123")
                .build();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(oldLogin)))
                .andExpect(status().isUnauthorized());

        // Verify new password authenticates successfully
        LoginRequest newLogin = LoginRequest.builder()
                .email("alice@example.com")
                .password("BrandNewPassword456")
                .build();
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isString());
    }

    @Test
    @DisplayName("Should reject password change on wrong current password")
    void testChangePasswordWrongCurrentPassword() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "RealPassword123", Role.USER, true);

        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("WrongPassword123")
                .newPassword("BrandNewPassword456")
                .build();

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid current password"));
    }

    @Test
    @DisplayName("Should reject password change when new password is identical to current")
    void testChangePasswordIdenticalNewPassword() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "SamePassword123", Role.USER, true);

        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("SamePassword123")
                .newPassword("SamePassword123")
                .build();

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("New password cannot be the same as the current password"));
    }

    @Test
    @DisplayName("Should reject password change when new password is less than 8 characters")
    void testChangePasswordShortNewPassword() throws Exception {
        String token = createAndAuthenticateUser("Alice Johnson", "alice@example.com", "OldPassword123", Role.USER, true);

        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("OldPassword123")
                .newPassword("short")
                .build();

        mockMvc.perform(put("/api/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.validationErrors.newPassword").exists());
    }
}
