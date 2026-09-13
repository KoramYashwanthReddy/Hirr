package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.OAuthConnectResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.OAuthState;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.OAuthStateRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarOAuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarOAuthServiceImpl implements CalendarOAuthService {

    private final UserRepository userRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final OAuthStateRepository oauthStateRepository;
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
        OAuthState oauthState = OAuthState.builder()
                .state(stateString)
                .user(user)
                .provider(provider)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .used(false)
                .build();

        oauthStateRepository.save(oauthState);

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

        OAuthState oauthState = oauthStateRepository.findByState(state)
                .orElseThrow(() -> new BadRequestException("Invalid OAuth state parameter"));

        if (oauthState.isUsed()) {
            throw new BadRequestException("OAuth state has already been used");
        }
        if (oauthState.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("OAuth state has expired");
        }
        if (oauthState.getProvider() != provider) {
            throw new BadRequestException("OAuth provider mismatch");
        }

        oauthState.setUsed(true);
        oauthStateRepository.save(oauthState);

        User user = oauthState.getUser();
        CalendarProviderService providerService = calendarProviderRegistry.getProvider(provider);
        OAuthTokenResult tokenResult = providerService.exchangeAuthorizationCode(code, oauthState.getRedirectUri());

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
