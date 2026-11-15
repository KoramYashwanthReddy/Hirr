package com.hyrrapp.modules.support.businesshours.service;

import com.hyrrapp.modules.support.businesshours.dto.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BusinessScheduleService {

    List<BusinessScheduleDto> listSchedules(String tenantId);

    Optional<BusinessScheduleDto> getScheduleById(String id);

    Optional<BusinessScheduleDto> getDefaultSchedule(String tenantId);

    BusinessScheduleDto createSchedule(CreateScheduleRequest request, String actor);

    BusinessScheduleDto updateSchedule(String id, UpdateScheduleRequest request, String actor);

    BusinessScheduleDto activateSchedule(String id, String actor);

    BusinessScheduleDto deactivateSchedule(String id, String actor);

    List<HolidayCalendarDto> listHolidayCalendars(String tenantId);

    Optional<HolidayCalendarDto> getHolidayCalendarById(String id);

    HolidayCalendarDto createHolidayCalendar(CreateCalendarRequest request, String actor);

    HolidayCalendarDto updateHolidayCalendar(String id, UpdateCalendarRequest request, String actor);

    HolidayCalendarDto addHoliday(String calendarId, AddHolidayRequest request, String actor);

    HolidayCalendarDto removeHoliday(String calendarId, String holidayId, String actor);
}

