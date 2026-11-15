package com.hyrrapp.modules.support.businesshours.service.impl;

import com.hyrrapp.modules.support.businesshours.dto.*;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import com.hyrrapp.modules.support.businesshours.service.BusinessTimeCalculationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessTimeCalculationServiceImpl implements BusinessTimeCalculationService {

    private final BusinessScheduleService businessScheduleService;

    @Override
    public boolean isBusinessTime(Instant instant, String scheduleId) {
        if (instant == null) return false;
        BusinessScheduleDto schedule = resolveSchedule(scheduleId);
        if (schedule == null || schedule.getOperatingPeriods().isEmpty()) {
            return true; // 24x7 if no specific operating schedule
        }

        ZoneId zoneId = ZoneId.of(schedule.getTimezone());
        ZonedDateTime zdt = instant.atZone(zoneId);

        if (isHoliday(zdt.toLocalDate(), schedule.getHolidayCalendarId())) {
            return false;
        }

        List<OperatingPeriodDto> periods = getPeriodsForDay(schedule, zdt.getDayOfWeek());
        if (periods.isEmpty()) {
            return false;
        }

        LocalTime time = zdt.toLocalTime();
        for (OperatingPeriodDto period : periods) {
            if (!time.isBefore(period.getStartTime()) && time.isBefore(period.getEndTime())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Instant getNextBusinessTime(Instant instant, String scheduleId) {
        if (instant == null) return null;
        if (isBusinessTime(instant, scheduleId)) {
            return instant;
        }

        BusinessScheduleDto schedule = resolveSchedule(scheduleId);
        if (schedule == null || schedule.getOperatingPeriods().isEmpty()) {
            return instant;
        }

        ZoneId zoneId = ZoneId.of(schedule.getTimezone());
        ZonedDateTime zdt = instant.atZone(zoneId);
        LocalDate date = zdt.toLocalDate();
        LocalTime time = zdt.toLocalTime();

        // Check remaining periods on the same day if not holiday
        if (!isHoliday(date, schedule.getHolidayCalendarId())) {
            List<OperatingPeriodDto> periods = getPeriodsForDay(schedule, zdt.getDayOfWeek());
            for (OperatingPeriodDto period : periods) {
                if (time.isBefore(period.getStartTime())) {
                    return date.atTime(period.getStartTime()).atZone(zoneId).toInstant();
                }
            }
        }

        // Search subsequent days (up to 365 days)
        for (int i = 1; i <= 365; i++) {
            LocalDate nextDate = date.plusDays(i);
            if (isHoliday(nextDate, schedule.getHolidayCalendarId())) {
                continue;
            }
            List<OperatingPeriodDto> periods = getPeriodsForDay(schedule, nextDate.getDayOfWeek());
            if (!periods.isEmpty()) {
                OperatingPeriodDto firstPeriod = periods.get(0);
                return nextDate.atTime(firstPeriod.getStartTime()).atZone(zoneId).toInstant();
            }
        }

        return instant;
    }

    @Override
    public long calculateBusinessMinutesBetween(Instant start, Instant end, String scheduleId) {
        if (start == null || end == null || !end.isAfter(start)) {
            return 0L;
        }

        BusinessScheduleDto schedule = resolveSchedule(scheduleId);
        if (schedule == null || schedule.getOperatingPeriods().isEmpty()) {
            return Duration.between(start, end).toMinutes();
        }

        ZoneId zoneId = ZoneId.of(schedule.getTimezone());
        ZonedDateTime startZdt = start.atZone(zoneId);
        ZonedDateTime endZdt = end.atZone(zoneId);

        LocalDate startDate = startZdt.toLocalDate();
        LocalDate endDate = endZdt.toLocalDate();

        long totalMinutes = 0L;

        LocalDate curDate = startDate;
        while (!curDate.isAfter(endDate)) {
            if (!isHoliday(curDate, schedule.getHolidayCalendarId())) {
                List<OperatingPeriodDto> periods = getPeriodsForDay(schedule, curDate.getDayOfWeek());
                for (OperatingPeriodDto period : periods) {
                    ZonedDateTime periodStart = curDate.atTime(period.getStartTime()).atZone(zoneId);
                    ZonedDateTime periodEnd = curDate.atTime(period.getEndTime()).atZone(zoneId);

                    ZonedDateTime effectiveStart = periodStart.isAfter(startZdt) ? periodStart : startZdt;
                    ZonedDateTime effectiveEnd = periodEnd.isBefore(endZdt) ? periodEnd : endZdt;

                    if (effectiveEnd.isAfter(effectiveStart)) {
                        totalMinutes += Duration.between(effectiveStart, effectiveEnd).toMinutes();
                    }
                }
            }
            curDate = curDate.plusDays(1);
        }

        return totalMinutes;
    }

    @Override
    public Instant addBusinessMinutes(Instant start, long businessMinutes, String scheduleId) {
        if (start == null) return null;
        if (businessMinutes <= 0) return start;

        BusinessScheduleDto schedule = resolveSchedule(scheduleId);
        if (schedule == null || schedule.getOperatingPeriods().isEmpty()) {
            return start.plus(businessMinutes, ChronoUnit.MINUTES);
        }

        ZoneId zoneId = ZoneId.of(schedule.getTimezone());
        Instant effectiveStart = isBusinessTime(start, scheduleId) ? start : getNextBusinessTime(start, scheduleId);

        ZonedDateTime current = effectiveStart.atZone(zoneId);
        long remaining = businessMinutes;

        for (int d = 0; d <= 365; d++) {
            LocalDate date = current.toLocalDate();
            if (isHoliday(date, schedule.getHolidayCalendarId())) {
                current = date.plusDays(1).atStartOfDay(zoneId);
                continue;
            }

            List<OperatingPeriodDto> periods = getPeriodsForDay(schedule, date.getDayOfWeek());
            for (OperatingPeriodDto period : periods) {
                ZonedDateTime pStart = date.atTime(period.getStartTime()).atZone(zoneId);
                ZonedDateTime pEnd = date.atTime(period.getEndTime()).atZone(zoneId);

                if (!current.isBefore(pEnd)) {
                    continue;
                }

                ZonedDateTime cursor = current.isAfter(pStart) ? current : pStart;
                long available = Duration.between(cursor, pEnd).toMinutes();

                if (remaining <= available) {
                    return cursor.plusMinutes(remaining).toInstant();
                } else {
                    remaining -= available;
                    current = pEnd;
                }
            }

            current = date.plusDays(1).atStartOfDay(zoneId);
        }

        log.warn("addBusinessMinutes reached 365-day boundary for schedule: {}", schedule.getId());
        return effectiveStart.plus(businessMinutes, ChronoUnit.MINUTES);
    }

    @Override
    public BusinessTimeCalculationResultDto previewCalculation(BusinessTimeCalculationRequest request) {
        if (request == null || request.getStartTime() == null) {
            throw new IllegalArgumentException("StartTime is required for preview calculation");
        }

        BusinessScheduleDto schedule = resolveSchedule(request.getScheduleId());
        String scheduleId = schedule != null ? schedule.getId() : "SCHED-24X7";
        String scheduleName = schedule != null ? schedule.getName() : "Continuous 24x7";
        String timezone = schedule != null ? schedule.getTimezone() : "UTC";

        Instant start = request.getStartTime();
        Instant end;
        long businessMins;

        if (request.getTargetMinutes() != null && request.getTargetMinutes() > 0) {
            businessMins = request.getTargetMinutes();
            end = addBusinessMinutes(start, businessMins, scheduleId);
        } else if (request.getEndTime() != null) {
            end = request.getEndTime();
            businessMins = calculateBusinessMinutesBetween(start, end, scheduleId);
        } else {
            end = start;
            businessMins = 0;
        }

        long calendarMins = Duration.between(start, end).toMinutes();
        boolean inBiz = isBusinessTime(start, scheduleId);
        Instant nextOpening = inBiz ? start : getNextBusinessTime(start, scheduleId);

        return BusinessTimeCalculationResultDto.builder()
                .scheduleId(scheduleId)
                .scheduleName(scheduleName)
                .timezone(timezone)
                .startTime(start)
                .calculatedEndTime(end)
                .totalCalendarMinutes(calendarMins)
                .totalBusinessMinutes(businessMins)
                .isStartTimeInBusinessHours(inBiz)
                .nextBusinessOpening(nextOpening)
                .build();
    }

    private BusinessScheduleDto resolveSchedule(String scheduleId) {
        if (scheduleId != null && !scheduleId.isBlank()) {
            Optional<BusinessScheduleDto> s = businessScheduleService.getScheduleById(scheduleId);
            if (s.isPresent()) {
                return s.get();
            }
        }
        return businessScheduleService.getDefaultSchedule(null).orElse(null);
    }

    private boolean isHoliday(LocalDate date, String holidayCalendarId) {
        if (holidayCalendarId == null || holidayCalendarId.isBlank()) {
            return false;
        }
        Optional<HolidayCalendarDto> calOpt = businessScheduleService.getHolidayCalendarById(holidayCalendarId);
        if (calOpt.isEmpty()) {
            return false;
        }
        HolidayCalendarDto cal = calOpt.get();
        if (cal.getStatus() != ScheduleStatus.ACTIVE) {
            return false;
        }

        for (HolidayEntryDto h : cal.getHolidays()) {
            if (h.getHolidayDate().equals(date)) {
                return true;
            }
            if (h.isRecurringAnnual() &&
                    h.getHolidayDate().getMonth() == date.getMonth() &&
                    h.getHolidayDate().getDayOfMonth() == date.getDayOfMonth()) {
                return true;
            }
        }
        return false;
    }

    private List<OperatingPeriodDto> getPeriodsForDay(BusinessScheduleDto schedule, DayOfWeek dow) {
        if (schedule.getOperatingPeriods() == null) return Collections.emptyList();
        return schedule.getOperatingPeriods().stream()
                .filter(p -> p.getDayOfWeek() == dow)
                .sorted(Comparator.comparing(OperatingPeriodDto::getStartTime))
                .collect(Collectors.toList());
    }
}

