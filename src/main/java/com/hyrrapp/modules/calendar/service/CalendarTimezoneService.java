package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.calendar.dto.SupportedTimezoneDto;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionRequest;
import com.hyrrapp.modules.calendar.dto.TimezoneConversionResponse;
import com.hyrrapp.modules.calendar.dto.UpdateTimezoneRequest;
import com.hyrrapp.modules.calendar.dto.UserTimezoneDto;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public interface CalendarTimezoneService {

    UserTimezoneDto getUserTimezone(User currentUser);

    UserTimezoneDto updateUserTimezone(User currentUser, UpdateTimezoneRequest request);

    List<SupportedTimezoneDto> getSupportedTimezones();

    TimezoneConversionResponse convertTimezone(TimezoneConversionRequest request);

    ZoneId resolveUserZoneId(User user);

    LocalDateTime toUtc(LocalDateTime localDateTime, String zoneIdString);

    LocalDateTime fromUtc(LocalDateTime utcDateTime, String targetZoneIdString);

    boolean isValidTimezone(String zoneIdString);
}
