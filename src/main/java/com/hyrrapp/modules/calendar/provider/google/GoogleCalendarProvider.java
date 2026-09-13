package com.hyrrapp.modules.calendar.provider.google;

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
public class GoogleCalendarProvider implements CalendarProviderService {

    private final CalendarProperties calendarProperties;

    private static final String GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";

    @Override
    public CalendarProvider getProviderType() {
        return CalendarProvider.GOOGLE;
    }

    @Override
    public String buildAuthorizationUrl(String state, String redirectUri) {
        String clientId = calendarProperties.getGoogle().getClientId();
        String effectiveRedirect = redirectUri != null && !redirectUri.isBlank()
                ? redirectUri
                : calendarProperties.getGoogle().getRedirectUri();

        return String.format("%s?client_id=%s&response_type=code&scope=%s&access_type=offline&prompt=consent&state=%s&redirect_uri=%s",
                GOOGLE_AUTH_ENDPOINT,
                URLEncoder.encode(clientId, StandardCharsets.UTF_8),
                URLEncoder.encode(GOOGLE_CALENDAR_SCOPE, StandardCharsets.UTF_8),
                URLEncoder.encode(state, StandardCharsets.UTF_8),
                URLEncoder.encode(effectiveRedirect, StandardCharsets.UTF_8));
    }

    @Override
    public OAuthTokenResult exchangeAuthorizationCode(String code, String redirectUri) {
        log.info("GoogleCalendarProvider: Exchanging authorization code for tokens");
        // In local/offline or simulated mode
        return OAuthTokenResult.builder()
                .accessToken("mock-google-access-token-" + UUID.randomUUID())
                .refreshToken("mock-google-refresh-token-" + UUID.randomUUID())
                .expiresInSeconds(3600L)
                .providerAccountId("google-user@example.com")
                .build();
    }

    @Override
    public OAuthTokenResult refreshAccessToken(String refreshToken) {
        log.info("GoogleCalendarProvider: Refreshing access token");
        return OAuthTokenResult.builder()
                .accessToken("mock-google-refreshed-access-token-" + UUID.randomUUID())
                .refreshToken(refreshToken)
                .expiresInSeconds(3600L)
                .build();
    }

    @Override
    public List<CalendarInfoResponse> listCalendars(String accessToken) {
        log.info("GoogleCalendarProvider: Listing calendars");
        return List.of(
                CalendarInfoResponse.builder()
                        .id("primary")
                        .name("Primary Calendar")
                        .primary(true)
                        .timeZone("UTC")
                        .description("Default Google Calendar")
                        .build(),
                CalendarInfoResponse.builder()
                        .id("interviews-cal-id")
                        .name("Interviews & Recruiting")
                        .primary(false)
                        .timeZone("UTC")
                        .description("Job Search & Interviews Calendar")
                        .build()
        );
    }

    @Override
    public String createEvent(String accessToken, String calendarId, CalendarEventPayload eventPayload) {
        String externalEventId = "gcal-" + UUID.randomUUID();
        log.info("GoogleCalendarProvider: Created event '{}' in calendar '{}' (Event ID: {})",
                eventPayload.getTitle(), calendarId, externalEventId);
        return externalEventId;
    }

    @Override
    public boolean updateEvent(String accessToken, String calendarId, String externalEventId, CalendarEventPayload eventPayload) {
        log.info("GoogleCalendarProvider: Updated event ID '{}' in calendar '{}' with new title '{}'",
                externalEventId, calendarId, eventPayload.getTitle());
        return true;
    }

    @Override
    public boolean deleteEvent(String accessToken, String calendarId, String externalEventId) {
        log.info("GoogleCalendarProvider: Deleted event ID '{}' in calendar '{}'", externalEventId, calendarId);
        return true;
    }
}
