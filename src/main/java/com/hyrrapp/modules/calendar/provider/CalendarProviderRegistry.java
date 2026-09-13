package com.hyrrapp.modules.calendar.provider;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class CalendarProviderRegistry {

    private final Map<CalendarProvider, CalendarProviderService> providerMap = new EnumMap<>(CalendarProvider.class);

    public CalendarProviderRegistry(List<CalendarProviderService> providers) {
        if (providers != null) {
            for (CalendarProviderService provider : providers) {
                providerMap.put(provider.getProviderType(), provider);
            }
        }
    }

    public CalendarProviderService getProvider(CalendarProvider provider) {
        if (provider == null) {
            throw new BadRequestException("Calendar provider must not be null");
        }
        CalendarProviderService service = providerMap.get(provider);
        if (service == null) {
            throw new BadRequestException("Unsupported calendar provider: " + provider);
        }
        return service;
    }
}
