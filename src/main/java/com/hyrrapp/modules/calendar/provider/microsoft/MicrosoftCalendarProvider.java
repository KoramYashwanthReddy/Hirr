package com.hyrrapp.modules.calendar.provider.microsoft;

import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class MicrosoftCalendarProvider implements CalendarProviderService {

    private final CalendarProperties calendarProperties;

    private static final String MS_AUTH_BASE = "https://login.microsoftonline.com/%s/oauth2/v2.0/authorize";
    private static final String MS_CALENDAR_SCOPE = "Calendars.ReadWrite offline_access";

    @Override
    public CalendarProvider getProviderType() {
        return CalendarProvider.MICROSOFT;
    }

    @Override
    public String buildAuthorizationUrl(String state, String redirectUri) {
        String clientId = calendarProperties.getMicrosoft().getClientId();
        String tenant = calendarProperties.getMicrosoft().getTenantId();
        String effectiveRedirect = redirectUri != null && !redirectUri.isBlank()
                ? redirectUri
                : calendarProperties.getMicrosoft().getRedirectUri();

        String endpoint = String.format(MS_AUTH_BASE, tenant != null && !tenant.isBlank() ? tenant : "common");

        return String.format("%s?client_id=%s&response_type=code&scope=%s&response_mode=query&state=%s&redirect_uri=%s",
                endpoint,
                URLEncoder.encode(clientId, StandardCharsets.UTF_8),
                URLEncoder.encode(MS_CALENDAR_SCOPE, StandardCharsets.UTF_8),
                URLEncoder.encode(state, StandardCharsets.UTF_8),
                URLEncoder.encode(effectiveRedirect, StandardCharsets.UTF_8));
    }

    @Override
    public OAuthTokenResult exchangeAuthorizationCode(String code, String redirectUri) {
        log.info("MicrosoftCalendarProvider: Exchanging authorization code for tokens");
        return OAuthTokenResult.builder()
                .accessToken("mock-ms-access-token-" + UUID.randomUUID())
                .refreshToken("mock-ms-refresh-token-" + UUID.randomUUID())
                .expiresInSeconds(3600L)
                .providerAccountId("ms-user@outlook.com")
                .build();
    }

    @Override
    public OAuthTokenResult refreshAccessToken(String refreshToken) {
        log.info("MicrosoftCalendarProvider: Refreshing access token");
        return OAuthTokenResult.builder()
                .accessToken("mock-ms-refreshed-access-token-" + UUID.randomUUID())
                .refreshToken(refreshToken)
                .expiresInSeconds(3600L)
                .build();
    }

    @Override
    public List<CalendarInfoResponse> listCalendars(String accessToken) {
        log.info("MicrosoftCalendarProvider: Listing calendars");
        return List.of(
                CalendarInfoResponse.builder()
                        .id("primary")
                        .name("Calendar")
                        .primary(true)
                        .timeZone("UTC")
                        .description("Default Outlook Calendar")
                        .build()
        );
    }

    @Override
    public String createEvent(String accessToken, String calendarId, CalendarEventPayload eventPayload) {
        String externalEventId = "ms-" + UUID.randomUUID();
        log.info("MicrosoftCalendarProvider: Created event '{}' in calendar '{}' (Event ID: {})",
                eventPayload.getTitle(), calendarId, externalEventId);
        return externalEventId;
    }

    @Override
    public boolean updateEvent(String accessToken, String calendarId, String externalEventId, CalendarEventPayload eventPayload) {
        log.info("MicrosoftCalendarProvider: Updated event ID '{}' in calendar '{}'", externalEventId, calendarId);
        return true;
    }

    @Override
    public boolean deleteEvent(String accessToken, String calendarId, String externalEventId) {
        log.info("MicrosoftCalendarProvider: Deleted event ID '{}' in calendar '{}'", externalEventId, calendarId);
        return true;
    }
}
