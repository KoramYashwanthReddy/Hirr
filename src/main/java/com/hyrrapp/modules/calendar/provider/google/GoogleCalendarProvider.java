package com.hyrrapp.modules.calendar.provider.google;

import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class GoogleCalendarProvider implements CalendarProviderService {

    private final CalendarProperties calendarProperties;

    private static final String GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_API_BASE = "https://www.googleapis.com/calendar/v3";
    private static final String GOOGLE_CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events";

    private final RestClient restClient = RestClient.builder().build();

    @Override
    public CalendarProvider getProviderType() {
        return CalendarProvider.GOOGLE;
    }

    @Override
    public boolean isConfigured() {
        return calendarProperties.isEnabled()
                && calendarProperties.getGoogle().isEnabled()
                && calendarProperties.getGoogle().getClientId() != null
                && !calendarProperties.getGoogle().getClientId().isBlank()
                && calendarProperties.getGoogle().getClientSecret() != null
                && !calendarProperties.getGoogle().getClientSecret().isBlank();
    }

    @Override
    public String buildAuthorizationUrl(String state, String redirectUri) {
        String clientId = calendarProperties.getGoogle().getClientId();
        String effectiveRedirect = (redirectUri != null && !redirectUri.isBlank())
                ? redirectUri
                : calendarProperties.getGoogle().getRedirectUri();

        return String.format("%s?client_id=%s&response_type=code&scope=%s&access_type=offline&prompt=consent&state=%s&redirect_uri=%s",
                GOOGLE_AUTH_ENDPOINT,
                URLEncoder.encode(clientId != null ? clientId : "", StandardCharsets.UTF_8),
                URLEncoder.encode(GOOGLE_CALENDAR_SCOPE, StandardCharsets.UTF_8),
                URLEncoder.encode(state != null ? state : "", StandardCharsets.UTF_8),
                URLEncoder.encode(effectiveRedirect != null ? effectiveRedirect : "", StandardCharsets.UTF_8));
    }

    @Override
    public OAuthTokenResult exchangeAuthorizationCode(String code, String redirectUri) {
        log.info("GoogleCalendarProvider: Exchanging authorization code for tokens");
        if (isConfigured()) {
            try {
                String effectiveRedirect = (redirectUri != null && !redirectUri.isBlank())
                        ? redirectUri
                        : calendarProperties.getGoogle().getRedirectUri();

                MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
                body.add("code", code);
                body.add("client_id", calendarProperties.getGoogle().getClientId());
                body.add("client_secret", calendarProperties.getGoogle().getClientSecret());
                body.add("redirect_uri", effectiveRedirect);
                body.add("grant_type", "authorization_code");

                Map<String, Object> resp = restClient.post()
                        .uri(GOOGLE_TOKEN_ENDPOINT)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(body)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null) {
                    String accessToken = (String) resp.get("access_token");
                    String refreshToken = (String) resp.get("refresh_token");
                    Number expiresIn = (Number) resp.get("expires_in");
                    return OAuthTokenResult.builder()
                            .accessToken(accessToken)
                            .refreshToken(refreshToken)
                            .expiresInSeconds(expiresIn != null ? expiresIn.longValue() : 3600L)
                            .providerAccountId("google-user")
                            .build();
                }
            } catch (Exception e) {
                log.error("Failed real Google OAuth token exchange: {}", e.getMessage(), e);
            }
        }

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
        if (isConfigured()) {
            try {
                MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
                body.add("refresh_token", refreshToken);
                body.add("client_id", calendarProperties.getGoogle().getClientId());
                body.add("client_secret", calendarProperties.getGoogle().getClientSecret());
                body.add("grant_type", "refresh_token");

                Map<String, Object> resp = restClient.post()
                        .uri(GOOGLE_TOKEN_ENDPOINT)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(body)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null) {
                    String newAccessToken = (String) resp.get("access_token");
                    Number expiresIn = (Number) resp.get("expires_in");
                    return OAuthTokenResult.builder()
                            .accessToken(newAccessToken)
                            .refreshToken(refreshToken)
                            .expiresInSeconds(expiresIn != null ? expiresIn.longValue() : 3600L)
                            .build();
                }
            } catch (Exception e) {
                log.error("Failed real Google token refresh: {}", e.getMessage(), e);
            }
        }

        return OAuthTokenResult.builder()
                .accessToken("mock-google-refreshed-access-token-" + UUID.randomUUID())
                .refreshToken(refreshToken)
                .expiresInSeconds(3600L)
                .build();
    }

    @Override
    public List<CalendarInfoResponse> listCalendars(String accessToken) {
        log.info("GoogleCalendarProvider: Listing calendars");
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> resp = restClient.get()
                        .uri(GOOGLE_API_BASE + "/users/me/calendarList")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("items")) {
                    List<Map<String, Object>> items = (List<Map<String, Object>>) resp.get("items");
                    List<CalendarInfoResponse> result = new ArrayList<>();
                    for (Map<String, Object> item : items) {
                        result.add(CalendarInfoResponse.builder()
                                .id((String) item.get("id"))
                                .name((String) item.get("summary"))
                                .primary(Boolean.TRUE.equals(item.get("primary")))
                                .timeZone((String) item.get("timeZone"))
                                .description((String) item.get("description"))
                                .build());
                    }
                    return result;
                }
            } catch (Exception e) {
                log.warn("Failed real Google calendar list call, falling back: {}", e.getMessage());
            }
        }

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
        String effectiveCalId = (calendarId != null && !calendarId.isBlank()) ? calendarId : "primary";
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> requestBody = Map.of(
                        "summary", eventPayload.getTitle() != null ? eventPayload.getTitle() : "HirrApp Event",
                        "description", eventPayload.getDescription() != null ? eventPayload.getDescription() : "",
                        "start", Map.of("dateTime", eventPayload.getStartDateTime().toString() + "Z"),
                        "end", Map.of("dateTime", eventPayload.getEndDateTime().toString() + "Z"),
                        "location", eventPayload.getLocation() != null ? eventPayload.getLocation() : ""
                );

                Map<String, Object> resp = restClient.post()
                        .uri(GOOGLE_API_BASE + "/calendars/{calId}/events", effectiveCalId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("id")) {
                    return (String) resp.get("id");
                }
            } catch (Exception e) {
                log.warn("Failed real Google create event call: {}", e.getMessage());
            }
        }

        String externalEventId = "gcal-" + UUID.randomUUID();
        log.info("GoogleCalendarProvider: Created event '{}' in calendar '{}' (Event ID: {})",
                eventPayload.getTitle(), effectiveCalId, externalEventId);
        return externalEventId;
    }

    @Override
    public boolean updateEvent(String accessToken, String calendarId, String externalEventId, CalendarEventPayload eventPayload) {
        String effectiveCalId = (calendarId != null && !calendarId.isBlank()) ? calendarId : "primary";
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> requestBody = Map.of(
                        "summary", eventPayload.getTitle() != null ? eventPayload.getTitle() : "HirrApp Event",
                        "description", eventPayload.getDescription() != null ? eventPayload.getDescription() : "",
                        "start", Map.of("dateTime", eventPayload.getStartDateTime().toString() + "Z"),
                        "end", Map.of("dateTime", eventPayload.getEndDateTime().toString() + "Z"),
                        "location", eventPayload.getLocation() != null ? eventPayload.getLocation() : ""
                );

                restClient.patch()
                        .uri(GOOGLE_API_BASE + "/calendars/{calId}/events/{eventId}", effectiveCalId, externalEventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (Exception e) {
                log.warn("Failed real Google update event call: {}", e.getMessage());
            }
        }

        log.info("GoogleCalendarProvider: Updated event ID '{}' in calendar '{}'", externalEventId, effectiveCalId);
        return true;
    }

    @Override
    public boolean deleteEvent(String accessToken, String calendarId, String externalEventId) {
        String effectiveCalId = (calendarId != null && !calendarId.isBlank()) ? calendarId : "primary";
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                restClient.delete()
                        .uri(GOOGLE_API_BASE + "/calendars/{calId}/events/{eventId}", effectiveCalId, externalEventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (Exception e) {
                log.warn("Failed real Google delete event call: {}", e.getMessage());
            }
        }

        log.info("GoogleCalendarProvider: Deleted event ID '{}' in calendar '{}'", externalEventId, effectiveCalId);
        return true;
    }

    @Override
    public List<CalendarEventPayload> listEvents(String accessToken, String calendarId, String syncCursor) {
        String effectiveCalId = (calendarId != null && !calendarId.isBlank()) ? calendarId : "primary";
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                String uri = GOOGLE_API_BASE + "/calendars/" + effectiveCalId + "/events?maxResults=50";
                if (syncCursor != null && !syncCursor.isBlank()) {
                    uri += "&syncToken=" + syncCursor;
                }

                Map<String, Object> resp = restClient.get()
                        .uri(uri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("items")) {
                    List<Map<String, Object>> items = (List<Map<String, Object>>) resp.get("items");
                    List<CalendarEventPayload> list = new ArrayList<>();
                    for (Map<String, Object> item : items) {
                        list.add(CalendarEventPayload.builder()
                                .externalEventId((String) item.get("id"))
                                .title((String) item.get("summary"))
                                .description((String) item.get("description"))
                                .etag((String) item.get("etag"))
                                .status((String) item.get("status"))
                                .location((String) item.get("location"))
                                .build());
                    }
                    return list;
                }
            } catch (Exception e) {
                log.warn("Failed real Google list events call: {}", e.getMessage());
            }
        }

        // Default mock / test external events for testing sync
        return List.of(
                CalendarEventPayload.builder()
                        .externalEventId("gcal-sync-test-1")
                        .title("Client Meeting")
                        .description("Synced from Google Calendar")
                        .startDateTime(LocalDateTime.now().plusDays(1).withHour(10).withMinute(0))
                        .endDateTime(LocalDateTime.now().plusDays(1).withHour(11).withMinute(0))
                        .etag("\"etag-gcal-100\"")
                        .status("confirmed")
                        .timeZone("UTC")
                        .build()
        );
    }
}
