package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.superadmin.entity.Company;

import java.time.LocalDateTime;
import java.util.List;

public interface CalendarRecurrenceService {

    record CalculatedOccurrence(
            int index,
            LocalDateTime startTime,
            LocalDateTime endTime,
            boolean isHolidayAdjusted,
            String holidayName,
            java.time.LocalDate originalDate,
            String adjustmentReason
    ) {}

    List<CalculatedOccurrence> calculateOccurrences(CalendarEvent masterEvent, Company company);

    RecurrencePreviewResponse previewRecurrence(RecurrencePreviewRequest request, String actorEmail);

    List<CompanyHolidayDto> getCompanyHolidays(Long companyId, Integer year, String actorEmail);

    CompanyHolidayDto createCompanyHoliday(Long companyId, CreateCompanyHolidayRequest request, String actorEmail);

    void deleteCompanyHoliday(Long holidayId, String actorEmail);

    CompanySchedulingPolicyDto getCompanySchedulingPolicy(Long companyId, String actorEmail);

    CompanySchedulingPolicyDto updateCompanySchedulingPolicy(Long companyId, UpdateCompanySchedulingPolicyRequest request, String actorEmail);

    String buildRrule(CalendarEvent event);
}
