package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.OAuthConnectResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.OAuthState;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.OAuthStateRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.impl.CalendarOAuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarOAuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CalendarConnectionRepository calendarConnectionRepository;

    @Mock
    private OAuthStateRepository oauthStateRepository;

    @Mock
    private CalendarProviderRegistry calendarProviderRegistry;

    @Mock
    private TokenEncryptionService tokenEncryptionService;

    @Mock
    private CalendarProviderService googleProviderService;

    @InjectMocks
    private CalendarOAuthServiceImpl calendarOAuthService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .email("alice@example.com")
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("initiateOAuth: should save OAuthState and return authorization URL")
    void testInitiateOAuthSuccess() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(googleProviderService.buildAuthorizationUrl(any(), any())).thenReturn("https://accounts.google.com/auth");

        OAuthConnectResponse response = calendarOAuthService.initiateOAuth(CalendarProvider.GOOGLE, "alice@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getAuthorizationUrl()).isEqualTo("https://accounts.google.com/auth");
        assertThat(response.getProvider()).isEqualTo(CalendarProvider.GOOGLE);
        assertThat(response.getState()).isNotBlank();
        verify(oauthStateRepository).save(any(OAuthState.class));
    }

    @Test
    @DisplayName("initiateOAuth: should throw ResourceNotFoundException when user does not exist")
    void testInitiateOAuthUserNotFound() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> calendarOAuthService.initiateOAuth(CalendarProvider.GOOGLE, "unknown@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("handleCallback: should exchange code, encrypt tokens, and persist CONNECTED status")
    void testHandleCallbackSuccess() {
        OAuthState state = OAuthState.builder()
                .state("valid-state-123")
                .user(testUser)
                .provider(CalendarProvider.GOOGLE)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .used(false)
                .build();

        OAuthTokenResult tokenResult = OAuthTokenResult.builder()
                .accessToken("raw-access-token")
                .refreshToken("raw-refresh-token")
                .expiresInSeconds(3600L)
                .providerAccountId("alice@gmail.com")
                .build();

        when(oauthStateRepository.findByState("valid-state-123")).thenReturn(Optional.of(state));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(googleProviderService.exchangeAuthorizationCode(eq("valid-code-456"), any())).thenReturn(tokenResult);
        when(tokenEncryptionService.encrypt("raw-access-token")).thenReturn("enc-access-token");
        when(tokenEncryptionService.encrypt("raw-refresh-token")).thenReturn("enc-refresh-token");
        when(calendarConnectionRepository.findByUserIdAndProvider(1L, CalendarProvider.GOOGLE)).thenReturn(Optional.empty());

        when(calendarConnectionRepository.save(any(CalendarConnection.class))).thenAnswer(inv -> {
            CalendarConnection conn = inv.getArgument(0);
            conn.setId(10L);
            return conn;
        });

        CalendarConnectionResponse response = calendarOAuthService.handleCallback(CalendarProvider.GOOGLE, "valid-code-456", "valid-state-123");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getProvider()).isEqualTo(CalendarProvider.GOOGLE);
        assertThat(response.getStatus()).isEqualTo(CalendarConnectionStatus.CONNECTED);
        assertThat(response.getProviderAccountId()).isEqualTo("alice@gmail.com");
        assertThat(state.isUsed()).isTrue();
    }

    @Test
    @DisplayName("handleCallback: should throw BadRequestException when state is invalid or expired")
    void testHandleCallbackExpiredState() {
        OAuthState state = OAuthState.builder()
                .state("expired-state")
                .user(testUser)
                .provider(CalendarProvider.GOOGLE)
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .used(false)
                .build();

        when(oauthStateRepository.findByState("expired-state")).thenReturn(Optional.of(state));

        assertThatThrownBy(() -> calendarOAuthService.handleCallback(CalendarProvider.GOOGLE, "code", "expired-state"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("handleCallback: should throw BadRequestException when state has already been used")
    void testHandleCallbackReusedState() {
        OAuthState state = OAuthState.builder()
                .state("used-state")
                .user(testUser)
                .provider(CalendarProvider.GOOGLE)
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .used(true)
                .build();

        when(oauthStateRepository.findByState("used-state")).thenReturn(Optional.of(state));

        assertThatThrownBy(() -> calendarOAuthService.handleCallback(CalendarProvider.GOOGLE, "code", "used-state"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been used");
    }
}
