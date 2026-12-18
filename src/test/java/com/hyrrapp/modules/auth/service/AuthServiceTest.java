package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import com.hyrrapp.common.iam.repository.UserSecurityProfileRepository;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.LoginRequest;
import com.hyrrapp.modules.auth.dto.RegisterRequest;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.service.RedisPasswordResetStore;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RedisPasswordResetStore passwordResetStore;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private com.hyrrapp.modules.email.service.EmailCommunicationService emailCommunicationService;

    @Mock
    private UserSecurityProfileRepository userSecurityProfileRepository;

    @Mock
    private com.hyrrapp.modules.automation.service.TransactionalOutboxService transactionalOutboxService;

    @InjectMocks
    private AuthServiceImpl authService;

    private User sampleUser;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "transactionalOutboxService", transactionalOutboxService);
        sampleUser = User.builder()
                .id(1L)
                .firstName("Jane")
                .lastName("Doe")
                .email("jane.doe@example.com")
                .password("encoded_password")
                .role(Role.USER)
                .enabled(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should successfully register a new user with Role.USER")
    void testRegisterSuccess() {
        RegisterRequest request = RegisterRequest.builder()
                .firstName("Jane")
                .lastName("Doe")
                .email("jane.doe@example.com")
                .password("Password123")
                .build();

        when(userRepository.existsByEmail("jane.doe@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123")).thenReturn("encoded_password");
        when(userRepository.save(any(User.class))).thenReturn(sampleUser);

        UserResponse response = authService.register(request);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(response.getRole()).isEqualTo(Role.USER);

        verify(userRepository).save(any(User.class));
        verify(transactionalOutboxService).recordEvent(
                org.mockito.ArgumentMatchers.eq(com.hyrrapp.modules.automation.enums.EventType.PROFILE_INITIALIZATION_REQUESTED),
                org.mockito.ArgumentMatchers.eq("USER"), org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.<Map<String, Object>>argThat(payload ->
                        "jane.doe@example.com".equals(payload.get("email"))
                                && "Jane".equals(payload.get("firstName"))
                                && "Doe".equals(payload.get("lastName"))));
    }

    @Test
    @DisplayName("Repeated failed logins lock the account and prevent further password attempts")
    void testFailedLoginLockout() {
        LoginRequest request = new LoginRequest(sampleUser.getEmail(), "wrong-password");
        UserSecurityProfileEntity profile = UserSecurityProfileEntity.builder()
                .userId(sampleUser.getId())
                .failedLoginCount(0)
                .build();

        when(userRepository.findByEmail(sampleUser.getEmail())).thenReturn(Optional.of(sampleUser));
        when(userSecurityProfileRepository.findByUserId(sampleUser.getId())).thenReturn(Optional.of(profile));
        when(userSecurityProfileRepository.findByUserIdForUpdate(sampleUser.getId())).thenReturn(Optional.of(profile));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThatThrownBy(() -> authService.login(request))
                    .isInstanceOf(BadCredentialsException.class);
        }

        assertThat(profile.getFailedLoginCount()).isEqualTo(5);
        assertThat(profile.getLockedUntil()).isNotNull();
        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(LockedException.class);
    }

    @Test
    @DisplayName("Should throw DuplicateResourceException if email already registered")
    void testRegisterDuplicateEmail() {
        RegisterRequest request = RegisterRequest.builder()
                .firstName("Jane")
                .lastName("Doe")
                .email("jane.doe@example.com")
                .password("Password123")
                .build();

        when(userRepository.existsByEmail("jane.doe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Should login successfully and return JWT AuthResponse")
    void testLoginSuccess() {
        LoginRequest request = LoginRequest.builder()
                .email("jane.doe@example.com")
                .password("Password123")
                .build();

        UserPrincipal principal = UserPrincipal.create(sampleUser);
        Authentication authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(userRepository.findById(1L)).thenReturn(Optional.of(sampleUser));
        when(tokenProvider.generateToken(authentication)).thenReturn("mock.jwt.token");
        when(tokenProvider.getExpirationMs()).thenReturn(900000L);

        AuthResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("mock.jwt.token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getExpiresIn()).isEqualTo(900000L);
        assertThat(response.getUser().getEmail()).isEqualTo("jane.doe@example.com");
        verify(tokenBlacklistService, never()).clearRevocationsForUser(anyString());
    }

    @Test
    @DisplayName("Should throw BadCredentialsException on invalid login credentials")
    void testLoginInvalidCredentials() {
        LoginRequest request = LoginRequest.builder()
                .email("jane.doe@example.com")
                .password("WrongPassword")
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    @DisplayName("Should retrieve current user profile by email")
    void testGetCurrentUserSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        UserResponse response = authService.getCurrentUser("jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("jane.doe@example.com");
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user is not found")
    void testGetCurrentUserNotFound() {
        when(userRepository.findByEmail("nonexistent@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser("nonexistent@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should process forgotPassword without disclosing recovery credentials")
    void testForgotPasswordSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleUser));
        when(passwordResetStore.issue(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(0L), anyString()))
                .thenReturn(true);

        com.hyrrapp.modules.auth.dto.ForgotPasswordRequest request = new com.hyrrapp.modules.auth.dto.ForgotPasswordRequest("jane.doe@example.com");
        com.hyrrapp.modules.auth.dto.ForgotPasswordResponse response = authService.forgotPassword(request);

        assertThat(response).isNotNull();
        assertThat(response.getMessage()).contains("If an account exists");
        assertThat(response.getResetToken()).isNull();
        verify(passwordResetStore).issue(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(0L),
                org.mockito.ArgumentMatchers.argThat(hash -> hash.length() == 64));
        verify(emailCommunicationService).sendEmail(any());
    }

    @Test
    @DisplayName("Should successfully reset password with valid token")
    void testResetPasswordSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sampleUser));
        when(passwordResetStore.issue(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(0L), anyString()))
                .thenReturn(true);
        when(passwordEncoder.encode("NewSecretPassword123")).thenReturn("new_encoded_password");

        com.hyrrapp.modules.auth.dto.ForgotPasswordRequest forgotReq = new com.hyrrapp.modules.auth.dto.ForgotPasswordRequest("jane.doe@example.com");
        authService.forgotPassword(forgotReq);

        com.hyrrapp.modules.auth.dto.ResetPasswordRequest resetReq = new com.hyrrapp.modules.auth.dto.ResetPasswordRequest(
                "jane.doe@example.com",
                "one-time-secret-from-email",
                "NewSecretPassword123"
        );

        // Seed the repository lookup with the hash of the token captured from the delivered email URL.
        ArgumentCaptor<com.hyrrapp.modules.email.dto.SendEmailRequest> emailCaptor =
                ArgumentCaptor.forClass(com.hyrrapp.modules.email.dto.SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(emailCaptor.capture());
        String resetLink = String.valueOf(emailCaptor.getValue().getTemplateVariables().get("resetLink"));
        String rawToken = resetLink.substring(resetLink.indexOf("token=") + 6);
        resetReq.setToken(rawToken);
        when(passwordResetStore.consume(anyString())).thenReturn(new RedisPasswordResetStore.Credential(1L, 0L));

        authService.resetPassword(resetReq);

        verify(passwordEncoder).encode("NewSecretPassword123");
        verify(userRepository).save(sampleUser);
        assertThat(sampleUser.getCredentialVersion()).isEqualTo(1L);
        verify(passwordResetStore).consume(anyString());
    }
}
