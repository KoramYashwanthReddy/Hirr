package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.OAuthConnectResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarOAuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarOAuthServiceImpl implements CalendarOAuthService {
    private static final String STATE_PREFIX = "hirr:auth:calendar_oauth_state:";
    private static final Duration STATE_TTL = Duration.ofMinutes(10);

    private final UserRepository userRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final StringRedisTemplate redis;
    private final CalendarProviderRegistry calendarProviderRegistry;
    private final TokenEncryptionService tokenEncryptionService;

    @Override
    @Transactional
    public OAuthConnectResponse initiateOAuth(CalendarProvider provider, String userEmail) {
        if (provider == null) {
            throw new BadRequestException("Calendar provider is required");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + userEmail));

        String stateString = UUID.randomUUID().toString();
        try {
            Boolean stored = redis.opsForValue().setIfAbsent(STATE_PREFIX + stateString,
                    user.getId() + ":" + provider.name(), STATE_TTL);
            if (!Boolean.TRUE.equals(stored)) throw new ServiceUnavailableException("Calendar OAuth state storage is unavailable");
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("Calendar OAuth state storage is unavailable", ex);
        }

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(provider);
        String authorizationUrl = providerService.buildAuthorizationUrl(stateString, null);

        log.info("OAuth connection initiated for user ID: {}, provider: {}", user.getId(), provider);

        return OAuthConnectResponse.builder()
                .authorizationUrl(authorizationUrl)
                .state(stateString)
                .provider(provider)
                .build();
    }

    @Override
    @Transactional
    public CalendarConnectionResponse handleCallback(CalendarProvider provider, String code, String state) {
        if (code == null || code.isBlank()) {
            throw new BadRequestException("Authorization code is required");
        }
        if (state == null || state.isBlank()) {
            throw new BadRequestException("OAuth state is required");
        }

        String stored;
        try {
            stored = redis.opsForValue().getAndDelete(STATE_PREFIX + state.trim());
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("Calendar OAuth state storage is unavailable", ex);
        }
        if (stored == null) throw new BadRequestException("Invalid, expired, or already used OAuth state parameter");
        String[] parts = stored.split(":", 2);
        if (parts.length != 2) throw new BadRequestException("Invalid OAuth state parameter");
        if (provider == null || !parts[1].equals(provider.name())) {
            throw new BadRequestException("OAuth provider mismatch");
        }
        Long userId;
        try { userId = Long.valueOf(parts[0]); }
        catch (NumberFormatException ex) { throw new BadRequestException("Invalid OAuth state parameter"); }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("OAuth account is no longer available"));
        CalendarProviderService providerService = calendarProviderRegistry.getProvider(provider);
        OAuthTokenResult tokenResult = providerService.exchangeAuthorizationCode(code, null);

        CalendarConnection connection = calendarConnectionRepository
                .findByUserIdAndProvider(user.getId(), provider)
                .orElseGet(() -> CalendarConnection.builder()
                        .user(user)
                        .provider(provider)
                        .selectedCalendarId("primary")
                        .selectedCalendarName("Primary Calendar")
                        .build());

        connection.setStatus(CalendarConnectionStatus.CONNECTED);
        connection.setProviderAccountId(tokenResult.getProviderAccountId());
        connection.setAccessToken(tokenEncryptionService.encrypt(tokenResult.getAccessToken()));
        connection.setRefreshToken(tokenEncryptionService.encrypt(tokenResult.getRefreshToken()));

        if (tokenResult.getExpiresInSeconds() != null) {
            connection.setTokenExpiresAt(LocalDateTime.now().plusSeconds(tokenResult.getExpiresInSeconds()));
        }

        CalendarConnection saved = calendarConnectionRepository.save(connection);
        log.info("Calendar connection established successfully for user ID: {}, provider: {}", user.getId(), provider);

        return CalendarMapper.toConnectionResponse(saved);
    }
}
