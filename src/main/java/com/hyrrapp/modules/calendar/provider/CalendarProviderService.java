package com.hyrrapp.modules.calendar.provider;

import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;

import java.util.List;

public interface CalendarProviderService {

    CalendarProvider getProviderType();

    boolean isConfigured();

    String buildAuthorizationUrl(String state, String redirectUri);

    OAuthTokenResult exchangeAuthorizationCode(String code, String redirectUri);

    OAuthTokenResult refreshAccessToken(String refreshToken);

    List<CalendarInfoResponse> listCalendars(String accessToken);

    String createEvent(String accessToken, String calendarId, CalendarEventPayload eventPayload);

    boolean updateEvent(String accessToken, String calendarId, String externalEventId, CalendarEventPayload eventPayload);

    boolean deleteEvent(String accessToken, String calendarId, String externalEventId);

    List<CalendarEventPayload> listEvents(String accessToken, String calendarId, String syncCursor);
}
