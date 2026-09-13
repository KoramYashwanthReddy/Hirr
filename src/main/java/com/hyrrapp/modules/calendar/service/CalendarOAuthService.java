package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.OAuthConnectResponse;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;

public interface CalendarOAuthService {

    OAuthConnectResponse initiateOAuth(CalendarProvider provider, String userEmail);

    CalendarConnectionResponse handleCallback(CalendarProvider provider, String code, String state);
}
