package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.calendar.dto.CalendarAnalyticsSummaryDto;
import com.hyrrapp.modules.calendar.dto.CalendarAuditFilterRequest;
import com.hyrrapp.modules.calendar.dto.CalendarAuditLogDto;
import com.hyrrapp.modules.calendar.dto.CalendarIntegrationHealthDto;

import java.time.LocalDateTime;

public interface CalendarAdminService {

    CalendarAnalyticsSummaryDto getCalendarAnalytics(
            String timeRange,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Long companyId,
            String currentUserEmail
    );

    PageResponse<CalendarAuditLogDto> searchAuditLogs(
            CalendarAuditFilterRequest filter,
            String currentUserEmail
    );

    CalendarAuditLogDto getAuditLogDetail(
            Long id,
            String currentUserEmail
    );

    CalendarIntegrationHealthDto getIntegrationHealth(
            Long companyId,
            String currentUserEmail
    );

    byte[] exportAnalyticsCsv(
            String timeRange,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Long companyId,
            String currentUserEmail
    );

    byte[] exportAuditLogsCsv(
            CalendarAuditFilterRequest filter,
            String currentUserEmail
    );
}
