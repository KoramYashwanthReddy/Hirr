package com.hyrrapp.identity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.contract.identity.UserPrincipalDto;
import com.hyrrapp.identity.dto.*;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.entity.Role;
import com.hyrrapp.identity.repository.IdentityRefreshTokenRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import com.hyrrapp.identity.service.IdentityOtpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import javax.sql.DataSource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.mockito.ArgumentCaptor;
import java.sql.Connection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest(classes = IdentityServiceApplication.class)
@ActiveProfiles("test")
public class Module27IdentityServiceExtractionTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IdentityUserRepository userRepository;

    @Autowired
    private IdentityRefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private StringRedisTemplate redis;

    @MockitoBean
    private com.hyrrapp.identity.service.IdentityLoginRateLimiter loginRateLimiter;

    @MockitoBean
    private com.hyrrapp.common.security.CompromisedPasswordChecker compromisedPasswordChecker;

    private final Map<String, String> redisValues = new ConcurrentHashMap<>();

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private IdentityJwtTokenProvider tokenProvider;

    @Autowired
    private IdentityOtpService otpService;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        redisValues.clear();
        when(compromisedPasswordChecker.isCompromised(anyString())).thenReturn(false);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class)))
                .thenAnswer(call -> redisValues.putIfAbsent(call.getArgument(0), call.getArgument(1)) == null);
        org.mockito.Mockito.doAnswer(call -> { redisValues.put(call.getArgument(0), call.getArgument(1)); return null; })
                .when(values).set(anyString(), anyString(), any(java.time.Duration.class));
        when(values.getAndDelete(anyString())).thenAnswer(call -> redisValues.remove(call.getArgument(0)));
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("AC-23: Critical PostgreSQL Restriction - Confirm port 5432 was NOT contacted")
    void testDataSourceIsolation_Port5432NotContacted() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String url = connection.getMetaData().getURL();
            assertThat(url).contains("jdbc:h2:mem:identity_db");
            assertThat(url).doesNotContain(":5432");
        }
    }

    @Test
    @DisplayName("AC-04 & AC-05: Identity Service runtime startup and health probes")
    void testServiceRuntimeHealthProbes() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("Phase 4: account failure counters are atomic, lock at five, and reset after expiry/success")
    void testAccountLockoutStateTransitions() {
        IdentityUser user = userRepository.save(IdentityUser.builder()
                .email("lockout@example.test").firstName("Lock").lastName("Out")
                .password(passwordEncoder.encode("initial-password-value"))
                .role(Role.USER).active(true).status("ACTIVE").build());
        java.time.LocalDateTime now = java.time.LocalDateTime.now();

        for (int attempt = 1; attempt <= 4; attempt++) {
            userRepository.recordFailedAuthentication(user.getId(), now, now.plusMinutes(15));
        }
        IdentityUser beforeThreshold = userRepository.findById(user.getId()).orElseThrow();
        assertThat(beforeThreshold.getFailedAuthCount()).isEqualTo(4);
        assertThat(beforeThreshold.getLockedUntil()).isNull();

        userRepository.recordFailedAuthentication(user.getId(), now, now.plusMinutes(15));
        IdentityUser locked = userRepository.findById(user.getId()).orElseThrow();
        assertThat(locked.getFailedAuthCount()).isEqualTo(5);
        assertThat(locked.getLockedUntil()).isAfter(now);

        locked.setLockedUntil(now.minusSeconds(1));
        locked.setFailedAuthCount(5);
        userRepository.saveAndFlush(locked);
        userRepository.recordFailedAuthentication(user.getId(), now, now.plusMinutes(15));
        IdentityUser afterExpiry = userRepository.findById(user.getId()).orElseThrow();
        assertThat(afterExpiry.getFailedAuthCount()).isEqualTo(1);
        assertThat(afterExpiry.getLockedUntil()).isNull();

        userRepository.recordSuccessfulAuthentication(user.getId(), now);
        IdentityUser successful = userRepository.findById(user.getId()).orElseThrow();
        assertThat(successful.getFailedAuthCount()).isZero();
        assertThat(successful.getLockedUntil()).isNull();
        assertThat(successful.getLastAuthenticatedAt()).isNotNull();
    }

    @Test
    @DisplayName("AC-10: User Registration - Successful creation and password hashing")
    void testUserRegistration_Success() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .email("test.candidate@example.com")
                .emailVerificationToken(verifiedEmailProof("test.candidate@example.com"))
                .password("CorrectHorseBattery7!")
                .firstName("Alice")
                .lastName("Smith")
                .build();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("test.candidate@example.com"))
                .andExpect(jsonPath("$.data.role").value("USER"));

        IdentityUser saved = userRepository.findByEmail("test.candidate@example.com").orElse(null);
        assertThat(saved).isNotNull();
        assertThat(saved.getPassword()).isNotEqualTo("CorrectHorseBattery7!");
        assertThat(passwordEncoder.matches("CorrectHorseBattery7!", saved.getPassword())).isTrue();
    }

    @Test
    @DisplayName("AC-10: User Registration - Duplicate email rejected")
    void testUserRegistration_DuplicateEmailRejected() throws Exception {
        RegisterRequest request = RegisterRequest.builder()
                .email("duplicate@example.com")
                .emailVerificationToken(verifiedEmailProof("duplicate@example.com"))
                .password("CorrectHorseBattery7!")
                .firstName("Bob")
                .lastName("Jones")
                .build();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Second registration must fail with 409 Conflict
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("AC-10: User Login - Successful authentication with JWT and Refresh Token")
    void testUserLogin_Success() throws Exception {
        userRepository.save(IdentityUser.builder()
                .email("login.user@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Charlie")
                .lastName("Brown")
                .role(Role.USER)
                .active(true)
                .build());

        LoginRequest loginRequest = LoginRequest.builder()
                .email("login.user@example.com")
                .password("SecurePass123!")
                .build();

        var loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andReturn();
        assertThat(loginResult.getResponse().getHeader("Set-Cookie")).contains("HYRR_REFRESH_TOKEN=")
                .contains("HttpOnly").contains("SameSite=Strict");
        String responseBody = loginResult.getResponse().getContentAsString();

        AuthResponse authResponse = objectMapper.readValue(
                objectMapper.readTree(responseBody).get("data").toString(),
                AuthResponse.class
        );

        assertThat(tokenProvider.validateToken(authResponse.getAccessToken())).isTrue();
        assertThat(tokenProvider.getUsernameFromToken(authResponse.getAccessToken())).isEqualTo("login.user@example.com");
    }

    @Test
    @DisplayName("AC-10: User Login - Invalid credentials rejected")
    void testUserLogin_InvalidCredentials() throws Exception {
        userRepository.save(IdentityUser.builder()
                .email("valid.user@example.com")
                .password(passwordEncoder.encode("CorrectPassword123!"))
                .firstName("Dave")
                .lastName("Miller")
                .role(Role.USER)
                .active(true)
                .build());

        LoginRequest wrongPass = LoginRequest.builder()
                .email("valid.user@example.com")
                .password("WrongPassword999!")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wrongPass)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Phase 4: invalid login attempts commit lockout state without revealing account status")
    void testFailedLoginsCommitLockoutAndReturnUniformUnauthorized() throws Exception {
        IdentityUser account = userRepository.save(IdentityUser.builder()
                .email("lockout-flow@example.test")
                .password(passwordEncoder.encode("KnownCorrectPassword123!"))
                .firstName("Lockout").lastName("Flow").role(Role.USER).active(true).build());
        LoginRequest invalid = LoginRequest.builder()
                .email("lockout-flow@example.test").password("IncorrectPassword123!").build();

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(invalid)))
                    .andExpect(status().isUnauthorized());
        }
        IdentityUser locked = userRepository.findById(account.getId()).orElseThrow();
        assertThat(locked.getFailedAuthCount()).isEqualTo(5);
        assertThat(locked.getLockedUntil()).isAfter(java.time.LocalDateTime.now());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isUnauthorized());
        assertThat(userRepository.findById(account.getId()).orElseThrow().getFailedAuthCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("AC-11: Token Refresh and Rotation")
    void testRefreshTokenRotation_Success() throws Exception {
        userRepository.save(IdentityUser.builder()
                .email("refresh.user@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .firstName("Eve")
                .lastName("Taylor")
                .role(Role.USER)
                .active(true)
                .build());

        LoginRequest loginRequest = LoginRequest.builder()
                .email("refresh.user@example.com")
                .password("Password123!")
                .build();

        var loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();

        String rawRefreshToken = cookieValue(loginResult.getResponse().getHeader("Set-Cookie"));

        RefreshTokenRequest refreshReq = RefreshTokenRequest.builder()
                .refreshToken(rawRefreshToken)
                .build();

        var refreshResult = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andReturn();

        String successorToken = cookieValue(refreshResult.getResponse().getHeader("Set-Cookie"));
        assertThat(successorToken).isNotEqualTo(rawRefreshToken);

        // Replay attack detection: Attempting to use the old (rotated) token must be rejected!
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshReq)))
                .andExpect(status().isUnauthorized());
    }

    private String cookieValue(String setCookieHeader) {
        assertThat(setCookieHeader).startsWith("HYRR_REFRESH_TOKEN=");
        int valueStart = "HYRR_REFRESH_TOKEN=".length();
        int valueEnd = setCookieHeader.indexOf(';', valueStart);
        return setCookieHeader.substring(valueStart, valueEnd);
    }

    @Test
    @DisplayName("AC-11: Access token carries and enforces issuer and audience")
    void testAccessTokenIssuerAndAudienceContract() throws Exception {
        IdentityUser user = userRepository.save(IdentityUser.builder()
                .email("claims.user@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .firstName("Claims")
                .lastName("User")
                .role(Role.USER)
                .active(true)
                .build());

        String refreshToken = refreshTokenRepository.save(com.hyrrapp.identity.entity.IdentityRefreshToken.builder()
                .user(user)
                .tokenHash("unused-" + user.getId())
                .expiresAt(java.time.Instant.now().plusSeconds(300))
                .revoked(false)
                .createdAt(java.time.Instant.now())
                .build()).getId().toString();

        String accessToken = tokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.identity.security.IdentityUserPrincipal.create(user),
                Long.valueOf(refreshToken));

        assertThat(tokenProvider.validateToken(accessToken)).isTrue();
        assertThat(tokenProvider.getClaimsFromToken(accessToken).getIssuer()).isEqualTo("hyrrapp");
        assertThat(tokenProvider.getClaimsFromToken(accessToken).getAudience()).contains("hyrrapp-api");
    }

    @Test
    @DisplayName("AC-12: Password Reset Lifecycle - Forgot password and reset")
    void testPasswordResetLifecycle() throws Exception {
        userRepository.save(IdentityUser.builder()
                .email("reset.user@example.com")
                .password(passwordEncoder.encode("OldPassword123!"))
                .firstName("Frank")
                .lastName("Sinatra")
                .role(Role.USER)
                .active(true)
                .build());

        ForgotPasswordRequest forgotReq = ForgotPasswordRequest.builder()
                .email("reset.user@example.com")
                .build();

        String forgotContent = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resetToken").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(objectMapper.readTree(forgotContent).path("data").path("message").asText())
                .contains("If an account exists");
        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        String body = messageCaptor.getValue().getText();
        int tokenMarker = body.indexOf("#token=");
        int markerLength = 7;
        if (tokenMarker < 0) {
            tokenMarker = body.indexOf("?token=");
            markerLength = 7;
        }
        assertThat(tokenMarker).isGreaterThanOrEqualTo(0);
        String resetToken = body.substring(tokenMarker + markerLength).split("\\s", 2)[0];

        ResetPasswordRequest resetReq = ResetPasswordRequest.builder()
                .email("reset.user@example.com")
                .token(resetToken)
                .newPassword("NewSuperSecretPassword456!")
                .build();

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Verify login works with new password
        LoginRequest newLogin = LoginRequest.builder()
                .email("reset.user@example.com")
                .password("NewSuperSecretPassword456!")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newLogin)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-13: Internal S2S Identity Lookups - Authorized and Unauthorized Calls")
    void testInternalServiceLookups() throws Exception {
        IdentityUser user = userRepository.save(IdentityUser.builder()
                .email("internal.lookup@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .firstName("Grace")
                .lastName("Hopper")
                .role(Role.ADMIN)
                .active(true)
                .build());

        // 1. Anonymous request without internal headers must be rejected (401/403)
        mockMvc.perform(get("/internal/v1/identity/users/" + user.getId()))
                .andExpect(status().isForbidden());

        // 2. Request with invalid key must be rejected (401/403)
        mockMvc.perform(get("/internal/v1/identity/users/" + user.getId())
                        .header(InternalTenantContext.HEADER_INTERNAL_KEY, "invalid-key")
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-monolith"))
                .andExpect(status().isForbidden());

        // 3. Request with valid key and authorized caller service must succeed
        String responseContent = mockMvc.perform(get("/internal/v1/identity/users/" + user.getId())
                        .header(InternalTenantContext.HEADER_INTERNAL_KEY, "internal-service-secret-key-min-32-chars-long")
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-monolith"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("internal.lookup@example.com"))
                .andExpect(jsonPath("$.data.userId").value(user.getId()))
                .andExpect(jsonPath("$.data.roles[0]").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();

        UserPrincipalDto principal = objectMapper.readValue(
                objectMapper.readTree(responseContent).get("data").toString(),
                UserPrincipalDto.class
        );
        assertThat(principal.getEmail()).isEqualTo("internal.lookup@example.com");
    }

    @Test
    @DisplayName("AC-11: Token Validation Enforcement - Rejection of Malformed and Invalid Signatures")
    void testTokenValidationSecurity() {
        // Null and blank tokens
        assertThat(tokenProvider.validateToken(null)).isFalse();
        assertThat(tokenProvider.validateToken("   ")).isFalse();

        // Malformed token
        assertThat(tokenProvider.validateToken("eyJhbGciOiJIUzI1NiJ9.invalid.signature")).isFalse();
    }

    private String verifiedEmailProof(String email) {
        otpService.sendEmailVerificationCode(email);
        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(sent.capture());
        var code = java.util.regex.Pattern.compile("\\b[0-9]{6}\\b").matcher(sent.getValue().getText());
        assertThat(code.find()).isTrue();
        String proof = otpService.verifyEmailCode(email, code.group()).getVerificationToken();
        assertThat(proof).isNotBlank();
        return proof;
    }
}
