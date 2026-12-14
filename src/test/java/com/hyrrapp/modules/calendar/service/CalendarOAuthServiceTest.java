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
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.impl.CalendarOAuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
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
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> values;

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
    @DisplayName("initiateOAuth: should save Redis state and return authorization URL")
    void testInitiateOAuthSuccess() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(any(), eq("1:GOOGLE"), eq(Duration.ofMinutes(10)))).thenReturn(true);
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(googleProviderService.buildAuthorizationUrl(any(), any())).thenReturn("https://accounts.google.com/auth");

        OAuthConnectResponse response = calendarOAuthService.initiateOAuth(CalendarProvider.GOOGLE, "alice@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getAuthorizationUrl()).isEqualTo("https://accounts.google.com/auth");
        assertThat(response.getProvider()).isEqualTo(CalendarProvider.GOOGLE);
        assertThat(response.getState()).isNotBlank();
        verify(values).setIfAbsent(eq("hirr:auth:calendar_oauth_state:" + response.getState()),
                eq("1:GOOGLE"), eq(Duration.ofMinutes(10)));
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
        OAuthTokenResult tokenResult = OAuthTokenResult.builder()
                .accessToken("raw-access-token")
                .refreshToken("raw-refresh-token")
                .expiresInSeconds(3600L)
                .providerAccountId("alice@gmail.com")
                .build();

        when(redis.opsForValue()).thenReturn(values);
        when(values.getAndDelete("hirr:auth:calendar_oauth_state:valid-state-123")).thenReturn("1:GOOGLE");
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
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
        verify(values).getAndDelete("hirr:auth:calendar_oauth_state:valid-state-123");
    }

    @Test
    @DisplayName("handleCallback: should throw BadRequestException when state is invalid or expired")
    void testHandleCallbackExpiredState() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.getAndDelete("hirr:auth:calendar_oauth_state:expired-state")).thenReturn(null);

        assertThatThrownBy(() -> calendarOAuthService.handleCallback(CalendarProvider.GOOGLE, "code", "expired-state"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("handleCallback: should reject a consumed state")
    void testHandleCallbackReusedState() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.getAndDelete("hirr:auth:calendar_oauth_state:used-state")).thenReturn(null);

        assertThatThrownBy(() -> calendarOAuthService.handleCallback(CalendarProvider.GOOGLE, "code", "used-state"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already used");
    }
}
