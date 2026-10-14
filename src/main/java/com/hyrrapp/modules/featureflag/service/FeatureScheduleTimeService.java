package com.hyrrapp.modules.featureflag.service;

import java.time.Instant;
import java.time.ZoneId;

public interface FeatureScheduleTimeService {

    ZoneId validateAndResolveZoneId(String timezone);

    Instant resolveScheduledInstant(Instant directInstant, String localDateTimeStr, String timezone);

    void validateFutureTime(Instant scheduledTime, String timezone);

    String formatForTimezone(Instant instant, String timezone);
}
