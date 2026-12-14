package com.hyrrapp.modules.auth.controller;

import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.RegisterRequest;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import org.mockito.ArgumentCaptor;

@SpringBootTest
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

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

    @MockitoBean
    private com.hyrrapp.modules.email.service.EmailCommunicationService emailCommunicationService;

    @MockitoBean
    private com.hyrrapp.modules.auth.service.EmailVerificationProofService emailVerificationProofService;

    @MockitoBean
    private com.hyrrapp.modules.auth.service.RedisPasswordResetStore passwordResetStore;

    private final java.util.Map<String, com.hyrrapp.modules.auth.service.RedisPasswordResetStore.Credential> resetTokens = new java.util.HashMap<>();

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
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
        resetTokens.clear();
        org.mockito.Mockito.when(emailVerificationProofService.isValid(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        org.mockito.Mockito.when(passwordResetStore.issue(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> {
                    resetTokens.put(call.getArgument(2), new com.hyrrapp.modules.auth.service.RedisPasswordResetStore.Credential(call.getArgument(0), call.getArgument(1)));
                    return true;
                });
        org.mockito.Mockito.when(passwordResetStore.consume(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> resetTokens.remove(call.getArgument(0)));
    }

    @Test
    @DisplayName("Should successfully register a new user and assign Role.USER")
    void testRegisterSuccess() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .firstName("Alex")
                .lastName("Taylor")
                .email("alex.taylor@example.com")
                .password("SecurePassword123!")
                .emailVerificationToken("verified-test-proof")
                .build();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("alex.taylor@example.com"))
                .andExpect(jsonPath("$.data.firstName").value("Alex"))
                .andExpect(jsonPath("$.data.lastName").value("Taylor"))
                .andExpect(jsonPath("$.data.role").value("USER"));

        User savedUser = userRepository.findByEmail("alex.taylor@example.com").orElse(null);
        assertThat(savedUser).isNotNull();
        assertThat(savedUser.getRole()).isEqualTo(Role.USER);
        assertThat(passwordEncoder.matches("SecurePassword123!", savedUser.getPassword())).isTrue();
    }

    @Test
    @DisplayName("Should fail registration on duplicate email with 409 Conflict")
    void testRegisterDuplicateEmail() throws Exception {
        User existingUser = User.builder()
                .firstName("Existing")
                .lastName("User")
                .email("duplicate@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .enabled(true)
                .build();
        userRepository.save(existingUser);

        RegisterRequest request = RegisterRequest.builder()
                .firstName("Another")
                .lastName("User")
                .email("duplicate@example.com")
                .password("AnotherPassword123!")
                .emailVerificationToken("verified-test-proof")
                .build();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("User with email 'duplicate@example.com' already exists"));
    }

    @Test
    @DisplayName("Should fail registration with 400 Bad Request on invalid fields")
    void testRegisterValidationFailure() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .firstName("")
                .lastName("")
                .email("invalid-email")
                .password("123") // too short
                .build();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }

    @Test
    @DisplayName("Should login successfully and return JWT Bearer token")
    void testLoginSuccess() throws Exception {
        User user = User.builder()
                .firstName("Sam")
                .lastName("Smith")
                .email("sam.smith@example.com")
                .password(passwordEncoder.encode("MySecret123"))
                .role(Role.USER)
                .enabled(true)
                .build();
        userRepository.save(user);

        LoginRequest request = LoginRequest.builder()
                .email("sam.smith@example.com")
                .password("MySecret123")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.user.email").value("sam.smith@example.com"))
                .andExpect(jsonPath("$.data.user.role").value("USER"));
    }

    @Test
    @DisplayName("Should fail login with 401 Unauthorized on invalid password")
    void testLoginInvalidPassword() throws Exception {
        User user = User.builder()
                .firstName("Sam")
                .lastName("Smith")
                .email("sam.smith@example.com")
                .password(passwordEncoder.encode("MySecret123"))
                .role(Role.USER)
                .enabled(true)
                .build();
        userRepository.save(user);

        LoginRequest request = LoginRequest.builder()
                .email("sam.smith@example.com")
                .password("WrongPassword")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Should retrieve authenticated user profile on GET /api/auth/me")
    void testGetCurrentUserWithValidToken() throws Exception {
        User user = User.builder()
                .firstName("Morgan")
                .lastName("Freeman")
                .email("morgan@example.com")
                .password(passwordEncoder.encode("ActorPass123"))
                .role(Role.USER)
                .enabled(true)
                .build();
        userRepository.save(user);

        LoginRequest loginRequest = LoginRequest.builder()
                .email("morgan@example.com")
                .password("ActorPass123")
                .build();

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode rootNode = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = rootNode.path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("morgan@example.com"))
                .andExpect(jsonPath("$.data.firstName").value("Morgan"))
                .andExpect(jsonPath("$.data.lastName").value("Freeman"))
                .andExpect(jsonPath("$.data.role").value("USER"));
    }

    @Test
    @DisplayName("Should reject GET /api/auth/me with 401 when no token is provided")
    void testGetCurrentUserWithoutToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Should process forgot-password and reset-password successfully")
    void testForgotPasswordAndResetPasswordFlow() throws Exception {
        User user = User.builder()
                .firstName("Reset")
                .lastName("User")
                .email("reset.user@example.com")
                .password(passwordEncoder.encode("OldPassword123"))
                .role(Role.USER)
                .enabled(true)
                .build();
        userRepository.save(user);

        com.hyrrapp.modules.auth.dto.ForgotPasswordRequest forgotReq = new com.hyrrapp.modules.auth.dto.ForgotPasswordRequest("reset.user@example.com");

        MvcResult forgotResult = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resetToken").doesNotExist())
                .andReturn();

        assertThat(objectMapper.readTree(forgotResult.getResponse().getContentAsString())
                .path("data").path("message").asText()).contains("If an account exists");
        ArgumentCaptor<com.hyrrapp.modules.email.dto.SendEmailRequest> emailCaptor =
                ArgumentCaptor.forClass(com.hyrrapp.modules.email.dto.SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(emailCaptor.capture());
        String resetLink = String.valueOf(emailCaptor.getValue().getTemplateVariables().get("resetLink"));
        String token = resetLink.substring(resetLink.indexOf("token=") + 6);

        com.hyrrapp.modules.auth.dto.ResetPasswordRequest resetReq = new com.hyrrapp.modules.auth.dto.ResetPasswordRequest(
                "reset.user@example.com",
                token,
                "NewSecretPassword123"
        );

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        User updatedUser = userRepository.findByEmail("reset.user@example.com").orElseThrow();
        assertThat(passwordEncoder.matches("NewSecretPassword123", updatedUser.getPassword())).isTrue();
    }
}
