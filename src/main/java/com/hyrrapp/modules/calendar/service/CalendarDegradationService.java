package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.ProviderCircuitBreakerStateDto;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;

import java.util.Map;

public interface CalendarDegradationService {

    boolean canExecuteExternalCall(CalendarProvider provider);

    void recordSuccess(CalendarProvider provider);

    void recordFailure(CalendarProvider provider, String errorMessage);

    void resetCircuitBreaker(CalendarProvider provider);

    Map<CalendarProvider, ProviderCircuitBreakerStateDto> getCircuitBreakerStatuses();
}
