package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.CalendarRetentionCleanupResultDto;
import com.hyrrapp.modules.calendar.dto.CalendarSecuritySettingsDto;
import com.hyrrapp.modules.calendar.dto.ValidateUrlRequest;
import com.hyrrapp.modules.calendar.dto.ValidateUrlResponse;

public interface CalendarSecurityService {

    CalendarSecuritySettingsDto getSecuritySettings(Long companyId, String currentUserEmail);

    CalendarSecuritySettingsDto updateSecuritySettings(Long companyId, CalendarSecuritySettingsDto dto, String currentUserEmail);

    CalendarRetentionCleanupResultDto runDataRetentionCleanup(Long companyId, String currentUserEmail);

    ValidateUrlResponse validateUrl(ValidateUrlRequest request, String currentUserEmail);
}
