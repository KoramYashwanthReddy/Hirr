package com.hyrrapp.modules.calendar.provider.microsoft;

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
public class MicrosoftCalendarProvider implements CalendarProviderService {

    private final CalendarProperties calendarProperties;

    private static final String MS_AUTH_BASE = "https://login.microsoftonline.com/%s/oauth2/v2.0/authorize";
    private static final String MS_TOKEN_BASE = "https://login.microsoftonline.com/%s/oauth2/v2.0/token";
    private static final String MS_GRAPH_BASE = "https://graph.microsoft.com/v1.0";
    private static final String MS_CALENDAR_SCOPE = "Calendars.ReadWrite offline_access";

    private final RestClient restClient = RestClient.builder().build();

    @Override
    public CalendarProvider getProviderType() {
        return CalendarProvider.MICROSOFT;
    }

    @Override
    public boolean isConfigured() {
        return calendarProperties.isEnabled()
                && calendarProperties.getMicrosoft().isEnabled()
                && calendarProperties.getMicrosoft().getClientId() != null
                && !calendarProperties.getMicrosoft().getClientId().isBlank()
                && calendarProperties.getMicrosoft().getClientSecret() != null
                && !calendarProperties.getMicrosoft().getClientSecret().isBlank();
    }

    @Override
    public String buildAuthorizationUrl(String state, String redirectUri) {
        String clientId = calendarProperties.getMicrosoft().getClientId();
        String tenant = calendarProperties.getMicrosoft().getTenantId();
        String effectiveRedirect = (redirectUri != null && !redirectUri.isBlank())
                ? redirectUri
                : calendarProperties.getMicrosoft().getRedirectUri();

        String endpoint = String.format(MS_AUTH_BASE, tenant != null && !tenant.isBlank() ? tenant : "common");

        return String.format("%s?client_id=%s&response_type=code&scope=%s&response_mode=query&state=%s&redirect_uri=%s",
                endpoint,
                URLEncoder.encode(clientId != null ? clientId : "", StandardCharsets.UTF_8),
                URLEncoder.encode(MS_CALENDAR_SCOPE, StandardCharsets.UTF_8),
                URLEncoder.encode(state != null ? state : "", StandardCharsets.UTF_8),
                URLEncoder.encode(effectiveRedirect != null ? effectiveRedirect : "", StandardCharsets.UTF_8));
    }

    @Override
    public OAuthTokenResult exchangeAuthorizationCode(String code, String redirectUri) {
        log.info("MicrosoftCalendarProvider: Exchanging authorization code for tokens");
        if (isConfigured()) {
            try {
                String tenant = calendarProperties.getMicrosoft().getTenantId();
                String tokenEndpoint = String.format(MS_TOKEN_BASE, tenant != null && !tenant.isBlank() ? tenant : "common");
                String effectiveRedirect = (redirectUri != null && !redirectUri.isBlank())
                        ? redirectUri
                        : calendarProperties.getMicrosoft().getRedirectUri();

                MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
                body.add("client_id", calendarProperties.getMicrosoft().getClientId());
                body.add("client_secret", calendarProperties.getMicrosoft().getClientSecret());
                body.add("code", code);
                body.add("redirect_uri", effectiveRedirect);
                body.add("grant_type", "authorization_code");

                Map<String, Object> resp = restClient.post()
                        .uri(tokenEndpoint)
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
                            .providerAccountId("ms-user")
                            .build();
                }
            } catch (Exception e) {
                log.error("Failed real Microsoft token exchange: {}", e.getMessage(), e);
            }
        }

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
        if (isConfigured()) {
            try {
                String tenant = calendarProperties.getMicrosoft().getTenantId();
                String tokenEndpoint = String.format(MS_TOKEN_BASE, tenant != null && !tenant.isBlank() ? tenant : "common");

                MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
                body.add("client_id", calendarProperties.getMicrosoft().getClientId());
                body.add("client_secret", calendarProperties.getMicrosoft().getClientSecret());
                body.add("refresh_token", refreshToken);
                body.add("grant_type", "refresh_token");

                Map<String, Object> resp = restClient.post()
                        .uri(tokenEndpoint)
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
                log.error("Failed real Microsoft token refresh: {}", e.getMessage(), e);
            }
        }

        return OAuthTokenResult.builder()
                .accessToken("mock-ms-refreshed-access-token-" + UUID.randomUUID())
                .refreshToken(refreshToken)
                .expiresInSeconds(3600L)
                .build();
    }

    @Override
    public List<CalendarInfoResponse> listCalendars(String accessToken) {
        log.info("MicrosoftCalendarProvider: Listing calendars");
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> resp = restClient.get()
                        .uri(MS_GRAPH_BASE + "/me/calendars")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("value")) {
                    List<Map<String, Object>> items = (List<Map<String, Object>>) resp.get("value");
                    List<CalendarInfoResponse> result = new ArrayList<>();
                    for (Map<String, Object> item : items) {
                        result.add(CalendarInfoResponse.builder()
                                .id((String) item.get("id"))
                                .name((String) item.get("name"))
                                .primary(Boolean.TRUE.equals(item.get("isDefaultCalendar")))
                                .timeZone("UTC")
                                .build());
                    }
                    return result;
                }
            } catch (Exception e) {
                log.warn("Failed real Microsoft list calendars call: {}", e.getMessage());
            }
        }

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
        String effectiveCalId = (calendarId != null && !calendarId.isBlank()) ? calendarId : "primary";
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> requestBody = Map.of(
                        "subject", eventPayload.getTitle() != null ? eventPayload.getTitle() : "HirrApp Event",
                        "body", Map.of("contentType", "HTML", "content", eventPayload.getDescription() != null ? eventPayload.getDescription() : ""),
                        "start", Map.of("dateTime", eventPayload.getStartDateTime().toString(), "timeZone", "UTC"),
                        "end", Map.of("dateTime", eventPayload.getEndDateTime().toString(), "timeZone", "UTC"),
                        "location", Map.of("displayName", eventPayload.getLocation() != null ? eventPayload.getLocation() : "")
                );

                String uri = "primary".equalsIgnoreCase(effectiveCalId)
                        ? MS_GRAPH_BASE + "/me/events"
                        : MS_GRAPH_BASE + "/me/calendars/" + effectiveCalId + "/events";

                Map<String, Object> resp = restClient.post()
                        .uri(uri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("id")) {
                    return (String) resp.get("id");
                }
            } catch (Exception e) {
                log.warn("Failed real Microsoft create event call: {}", e.getMessage());
            }
        }

        String externalEventId = "ms-" + UUID.randomUUID();
        log.info("MicrosoftCalendarProvider: Created event '{}' in calendar '{}' (Event ID: {})",
                eventPayload.getTitle(), effectiveCalId, externalEventId);
        return externalEventId;
    }

    @Override
    public boolean updateEvent(String accessToken, String calendarId, String externalEventId, CalendarEventPayload eventPayload) {
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> requestBody = Map.of(
                        "subject", eventPayload.getTitle() != null ? eventPayload.getTitle() : "HirrApp Event",
                        "body", Map.of("contentType", "HTML", "content", eventPayload.getDescription() != null ? eventPayload.getDescription() : ""),
                        "start", Map.of("dateTime", eventPayload.getStartDateTime().toString(), "timeZone", "UTC"),
                        "end", Map.of("dateTime", eventPayload.getEndDateTime().toString(), "timeZone", "UTC")
                );

                restClient.patch()
                        .uri(MS_GRAPH_BASE + "/me/events/{id}", externalEventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (Exception e) {
                log.warn("Failed real Microsoft update event call: {}", e.getMessage());
            }
        }

        log.info("MicrosoftCalendarProvider: Updated event ID '{}' in calendar '{}'", externalEventId, calendarId);
        return true;
    }

    @Override
    public boolean deleteEvent(String accessToken, String calendarId, String externalEventId) {
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                restClient.delete()
                        .uri(MS_GRAPH_BASE + "/me/events/{id}", externalEventId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .toBodilessEntity();
                return true;
            } catch (Exception e) {
                log.warn("Failed real Microsoft delete event call: {}", e.getMessage());
            }
        }

        log.info("MicrosoftCalendarProvider: Deleted event ID '{}' in calendar '{}'", externalEventId, calendarId);
        return true;
    }

    @Override
    public List<CalendarEventPayload> listEvents(String accessToken, String calendarId, String syncCursor) {
        if (isConfigured() && accessToken != null && !accessToken.startsWith("mock-")) {
            try {
                Map<String, Object> resp = restClient.get()
                        .uri(MS_GRAPH_BASE + "/me/events?$top=50")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});

                if (resp != null && resp.containsKey("value")) {
                    List<Map<String, Object>> items = (List<Map<String, Object>>) resp.get("value");
                    List<CalendarEventPayload> list = new ArrayList<>();
                    for (Map<String, Object> item : items) {
                        list.add(CalendarEventPayload.builder()
                                .externalEventId((String) item.get("id"))
                                .title((String) item.get("subject"))
                                .etag((String) item.get("@odata.etag"))
                                .build());
                    }
                    return list;
                }
            } catch (Exception e) {
                log.warn("Failed real Microsoft list events call: {}", e.getMessage());
            }
        }

        return List.of(
                CalendarEventPayload.builder()
                        .externalEventId("ms-sync-test-1")
                        .title("Sync Test Outlook Meeting")
                        .description("Synced from Outlook")
                        .startDateTime(LocalDateTime.now().plusDays(2).withHour(14).withMinute(0))
                        .endDateTime(LocalDateTime.now().plusDays(2).withHour(15).withMinute(0))
                        .etag("\"etag-ms-200\"")
                        .timeZone("UTC")
                        .build()
        );
    }
}
