package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.dto.OAuthUserInfo;
import com.hyrrapp.modules.auth.entity.ExternalIdentity;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.ExternalIdentityRepository;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.service.impl.OAuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OAuthServiceTest {

    @Mock
    private OAuthStateService oAuthStateService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExternalIdentityRepository externalIdentityRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private OAuthProviderClient googleClient;

    private OAuthService oAuthService;

    @BeforeEach
    void setUp() {
        lenient().when(googleClient.getProvider()).thenReturn(OAuthProvider.GOOGLE);
        lenient().when(googleClient.isEnabled()).thenReturn(true);
        oAuthService = new OAuthServiceImpl(
                oAuthStateService,
                userRepository,
                externalIdentityRepository,
                passwordEncoder,
                tokenProvider,
                List.of(googleClient)
        );
    }

    @Test
    @DisplayName("OAuthService: Should generate authorization URL with state and PKCE")
    void testGetAuthUrlSuccess() {
        when(oAuthStateService.generateCodeVerifier()).thenReturn("verifier-123");
        when(oAuthStateService.generateCodeChallenge("verifier-123")).thenReturn("challenge-123");
        when(oAuthStateService.generateState(OAuthProvider.GOOGLE, "verifier-123", "browser-binding")).thenReturn("state-123");
        when(googleClient.buildAuthorizationUrl("state-123", "challenge-123")).thenReturn("https://accounts.google.com/o/oauth2/v2/auth?state=state-123");

        OAuthInitResponse response = oAuthService.getAuthUrl(OAuthProvider.GOOGLE, "browser-binding");

        assertThat(response).isNotNull();
        assertThat(response.getProvider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(response.getState()).isEqualTo("state-123");
        assertThat(response.getAuthUrl()).contains("https://accounts.google.com");
    }

    @Test
    @DisplayName("OAuthService: Should process callback and register new user when identity is unlinked")
    void testProcessCallbackNewUser() {
        String code = "auth-code";
        String state = "state-123";

        OAuthUserInfo userInfo = OAuthUserInfo.builder()
                .provider(OAuthProvider.GOOGLE)
                .subject("google-sub-999")
                .email("google.test@example.com")
                .emailVerified(true)
                .name("Google Tester")
                .firstName("Google")
                .lastName("Tester")
                .build();

        User newUser = User.builder()
                .id(100L)
                .name("Google Tester")
                .firstName("Google")
                .lastName("Tester")
                .email("google.test@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        when(oAuthStateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-binding")).thenReturn("verifier-123");
        when(googleClient.fetchUserInfo(code, "verifier-123")).thenReturn(userInfo);
        when(externalIdentityRepository.findByProviderAndProviderSubject(OAuthProvider.GOOGLE, "google-sub-999"))
                .thenReturn(Optional.empty());
        when(userRepository.existsByEmail("google.test@example.com")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("encoded-pass");
        when(userRepository.save(any(User.class))).thenReturn(newUser);
        when(tokenProvider.generateToken(any())).thenReturn("mocked-jwt-token");

        AuthResponse authResponse = oAuthService.processCallback(OAuthProvider.GOOGLE, code, state, null, "browser-binding");

        assertThat(authResponse).isNotNull();
        assertThat(authResponse.getAccessToken()).isEqualTo("mocked-jwt-token");
        assertThat(authResponse.getUser().getEmail()).isEqualTo("google.test@example.com");

        verify(externalIdentityRepository, times(1)).save(any(ExternalIdentity.class));
    }

    @Test
    @DisplayName("OAuthService: Should throw exception if invalid state is provided")
    void testProcessCallbackInvalidState() {
        when(oAuthStateService.validateAndConsumeState("bad-state", OAuthProvider.GOOGLE, "browser-binding"))
                .thenThrow(new BusinessException("Invalid or already consumed OAuth state parameter"));

        assertThatThrownBy(() -> oAuthService.processCallback(OAuthProvider.GOOGLE, "code", "bad-state", null, "browser-binding"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Invalid or already consumed OAuth state parameter");
    }

    @Test
    @DisplayName("OAuthService: Should link provider identity for authenticated user with matching verified email")
    void testLinkProviderSuccess() {
        User existingUser = User.builder()
                .id(42L)
                .email("user@example.com")
                .role(Role.USER)
                .active(true)
                .build();
        OAuthUserInfo userInfo = OAuthUserInfo.builder()
                .provider(OAuthProvider.GOOGLE)
                .subject("google-sub-42")
                .email("user@example.com")
                .emailVerified(true)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(existingUser));
        when(oAuthStateService.validateAndConsumeState("state-link", OAuthProvider.GOOGLE, "binding")).thenReturn("verifier");
        when(googleClient.fetchUserInfo("code-link", "verifier")).thenReturn(userInfo);
        when(externalIdentityRepository.findByProviderAndProviderSubject(OAuthProvider.GOOGLE, "google-sub-42"))
                .thenReturn(Optional.empty());

        oAuthService.linkProvider(42L, OAuthProvider.GOOGLE, "code-link", "state-link", "binding");

        verify(externalIdentityRepository, times(1)).save(any(ExternalIdentity.class));
    }

    @Test
    @DisplayName("OAuthService: Should reject linking provider identity when email does not match authenticated user")
    void testLinkProviderRejectsMismatchedEmail() {
        User existingUser = User.builder()
                .id(42L)
                .email("user@example.com")
                .role(Role.USER)
                .active(true)
                .build();
        OAuthUserInfo userInfo = OAuthUserInfo.builder()
                .provider(OAuthProvider.GOOGLE)
                .subject("google-sub-99")
                .email("other@example.com")
                .emailVerified(true)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(existingUser));
        when(oAuthStateService.validateAndConsumeState("state-link", OAuthProvider.GOOGLE, "binding")).thenReturn("verifier");
        when(googleClient.fetchUserInfo("code-link", "verifier")).thenReturn(userInfo);

        assertThatThrownBy(() -> oAuthService.linkProvider(42L, OAuthProvider.GOOGLE, "code-link", "state-link", "binding"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("must match your HirrApp account email");

        verify(externalIdentityRepository, never()).save(any(ExternalIdentity.class));
    }
}
