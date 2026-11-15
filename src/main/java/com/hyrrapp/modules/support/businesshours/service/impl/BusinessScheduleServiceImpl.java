package com.hyrrapp.modules.support.businesshours.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.support.businesshours.dto.*;
import com.hyrrapp.modules.support.businesshours.service.BusinessScheduleService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BusinessScheduleServiceImpl implements BusinessScheduleService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/business-hours-sla-clock-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, BusinessScheduleDto> scheduleMap = new ConcurrentHashMap<>();
    private final Map<String, HolidayCalendarDto> calendarMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                // Load seeded holiday calendars
                JsonNode calNode = root.path("holidayCalendars").path("seededCalendars");
                if (calNode.isArray()) {
                    for (JsonNode cItem : calNode) {
                        String id = cItem.path("id").asText();
                        String name = cItem.path("name").asText();
                        String timezone = cItem.path("timezone").asText("UTC");

                        HolidayCalendarDto cal = HolidayCalendarDto.builder()
                                .id(id)
                                .name(name)
                                .description("Seeded holiday calendar")
                                .timezone(timezone)
                                .status(ScheduleStatus.ACTIVE)
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .createdBy("SYSTEM")
                                .lastUpdatedBy("SYSTEM")
                                .holidays(new ArrayList<>())
                                .build();

                        if ("CAL-GLOBAL-2026".equals(id)) {
                            cal.getHolidays().add(HolidayEntryDto.builder()
                                    .id("HOL-GLOBAL-NEWYEAR")
                                    .holidayDate(LocalDate.of(2026, 1, 1))
                                    .name("New Year's Day")
                                    .recurringAnnual(true)
                                    .build());
                            cal.getHolidays().add(HolidayEntryDto.builder()
                                    .id("HOL-GLOBAL-XMAS")
                                    .holidayDate(LocalDate.of(2026, 12, 25))
                                    .name("Christmas Day")
                                    .recurringAnnual(true)
                                    .build());
                        } else if ("CAL-US-2026".equals(id)) {
                            cal.getHolidays().add(HolidayEntryDto.builder()
                                    .id("HOL-US-IND")
                                    .holidayDate(LocalDate.of(2026, 7, 4))
                                    .name("Independence Day")
                                    .recurringAnnual(true)
                                    .build());
                            cal.getHolidays().add(HolidayEntryDto.builder()
                                    .id("HOL-US-TG")
                                    .holidayDate(LocalDate.of(2026, 11, 26))
                                    .name("Thanksgiving Day")
                                    .recurringAnnual(false)
                                    .build());
                        }

                        calendarMap.put(id, cal);
                    }
                }

                // Load seeded schedules
                JsonNode schedNode = root.path("schedules").path("seededSchedules");
                if (schedNode.isArray()) {
                    for (JsonNode sItem : schedNode) {
                        String id = sItem.path("id").asText();
                        String name = sItem.path("name").asText();
                        String timezone = sItem.path("timezone").asText("UTC");
                        boolean isDefault = sItem.path("isDefault").asBoolean(false);
                        String holidayCalendarId = sItem.hasNonNull("holidayCalendarId") ? sItem.path("holidayCalendarId").asText() : null;

                        BusinessScheduleDto schedule = BusinessScheduleDto.builder()
                                .id(id)
                                .name(name)
                                .description("Seeded schedule")
                                .timezone(timezone)
                                .status(ScheduleStatus.ACTIVE)
                                .scope("GLOBAL")
                                .tenantId(null)
                                .isDefault(isDefault)
                                .holidayCalendarId(holidayCalendarId)
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .activatedAt(Instant.now())
                                .createdBy("SYSTEM")
                                .lastUpdatedBy("SYSTEM")
                                .operatingPeriods(new ArrayList<>())
                                .build();

                        if ("SCHED-GLOBAL-STANDARD".equals(id)) {
                            for (DayOfWeek dow : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
                                schedule.getOperatingPeriods().add(OperatingPeriodDto.builder()
                                        .id("OP-GLB-" + dow.name().substring(0, 3))
                                        .dayOfWeek(dow)
                                        .startTime(LocalTime.of(9, 0))
                                        .endTime(LocalTime.of(18, 0))
                                        .build());
                            }
                        } else if ("SCHED-24X7".equals(id)) {
                            for (DayOfWeek dow : DayOfWeek.values()) {
                                schedule.getOperatingPeriods().add(OperatingPeriodDto.builder()
                                        .id("OP-247-" + dow.name().substring(0, 3))
                                        .dayOfWeek(dow)
                                        .startTime(LocalTime.MIN)
                                        .endTime(LocalTime.MAX)
                                        .build());
                            }
                        } else if ("SCHED-US-STANDARD".equals(id)) {
                            for (DayOfWeek dow : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
                                schedule.getOperatingPeriods().add(OperatingPeriodDto.builder()
                                        .id("OP-US-" + dow.name().substring(0, 3))
                                        .dayOfWeek(dow)
                                        .startTime(LocalTime.of(9, 0))
                                        .endTime(LocalTime.of(17, 0))
                                        .build());
                            }
                        }

                        scheduleMap.put(id, schedule);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to load business hours catalog, using fallback", e);
            initFallback();
        }
    }

    private void initFallback() {
        HolidayCalendarDto globalCal = HolidayCalendarDto.builder()
                .id("CAL-GLOBAL-2026")
                .name("Global Standard Holidays 2026")
                .timezone("UTC")
                .status(ScheduleStatus.ACTIVE)
                .holidays(new ArrayList<>(List.of(
                        HolidayEntryDto.builder()
                                .id("HOL-GLOBAL-NEWYEAR")
                                .holidayDate(LocalDate.of(2026, 1, 1))
                                .name("New Year's Day")
                                .recurringAnnual(true)
                                .build(),
                        HolidayEntryDto.builder()
                                .id("HOL-GLOBAL-XMAS")
                                .holidayDate(LocalDate.of(2026, 12, 25))
                                .name("Christmas Day")
                                .recurringAnnual(true)
                                .build()
                )))
                .build();
        calendarMap.put(globalCal.getId(), globalCal);

        BusinessScheduleDto globalSched = BusinessScheduleDto.builder()
                .id("SCHED-GLOBAL-STANDARD")
                .name("Global Standard Business Hours (Mon-Fri 09:00-18:00 IST)")
                .timezone("Asia/Kolkata")
                .status(ScheduleStatus.ACTIVE)
                .scope("GLOBAL")
                .isDefault(true)
                .holidayCalendarId(globalCal.getId())
                .operatingPeriods(new ArrayList<>())
                .build();

        for (DayOfWeek dow : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            globalSched.getOperatingPeriods().add(OperatingPeriodDto.builder()
                    .id("OP-GLB-" + dow.name().substring(0, 3))
                    .dayOfWeek(dow)
                    .startTime(LocalTime.of(9, 0))
                    .endTime(LocalTime.of(18, 0))
                    .build());
        }
        scheduleMap.put(globalSched.getId(), globalSched);
    }

    @Override
    public List<BusinessScheduleDto> listSchedules(String tenantId) {
        return scheduleMap.values().stream()
                .filter(s -> tenantId == null || s.getTenantId() == null || s.getTenantId().equalsIgnoreCase(tenantId) || "GLOBAL".equalsIgnoreCase(s.getScope()))
                .sorted(Comparator.comparing(BusinessScheduleDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<BusinessScheduleDto> getScheduleById(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(scheduleMap.get(id));
    }

    @Override
    public Optional<BusinessScheduleDto> getDefaultSchedule(String tenantId) {
        if (tenantId != null && !tenantId.isBlank()) {
            Optional<BusinessScheduleDto> tenantDefault = scheduleMap.values().stream()
                    .filter(s -> s.isDefault() && tenantId.equalsIgnoreCase(s.getTenantId()) && s.getStatus() == ScheduleStatus.ACTIVE)
                    .findFirst();
            if (tenantDefault.isPresent()) {
                return tenantDefault;
            }
        }
        return scheduleMap.values().stream()
                .filter(s -> s.isDefault() && s.getTenantId() == null && s.getStatus() == ScheduleStatus.ACTIVE)
                .findFirst();
    }

    @Override
    public BusinessScheduleDto createSchedule(CreateScheduleRequest request, String actor) {
        if (request == null) {
            throw new IllegalArgumentException("Schedule request cannot be null");
        }
        String id = "SCHED-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();

        BusinessScheduleDto schedule = BusinessScheduleDto.builder()
                .id(id)
                .name(request.getName())
                .description(request.getDescription())
                .timezone(request.getTimezone() != null ? request.getTimezone() : "UTC")
                .status(ScheduleStatus.DRAFT)
                .scope(request.getScope() != null ? request.getScope().toUpperCase() : "GLOBAL")
                .tenantId(request.getTenantId())
                .isDefault(request.isDefault())
                .holidayCalendarId(request.getHolidayCalendarId())
                .operatingPeriods(request.getOperatingPeriods() != null ? new ArrayList<>(request.getOperatingPeriods()) : new ArrayList<>())
                .createdAt(now)
                .updatedAt(now)
                .createdBy(actor != null ? actor : "SYSTEM")
                .lastUpdatedBy(actor != null ? actor : "SYSTEM")
                .build();

        // Assign IDs to periods
        for (int i = 0; i < schedule.getOperatingPeriods().size(); i++) {
            OperatingPeriodDto period = schedule.getOperatingPeriods().get(i);
            if (period.getId() == null || period.getId().isBlank()) {
                period.setId("OP-" + schedule.getId() + "-" + (i + 1));
            }
        }

        schedule.validate();

        if (schedule.isDefault()) {
            unsetDefaultSchedules(schedule.getTenantId(), schedule.getId());
        }

        scheduleMap.put(schedule.getId(), schedule);
        log.info("Created business schedule: {} ({}) by {}", schedule.getName(), schedule.getId(), actor);
        return schedule;
    }

    @Override
    public BusinessScheduleDto updateSchedule(String id, UpdateScheduleRequest request, String actor) {
        BusinessScheduleDto schedule = scheduleMap.get(id);
        if (schedule == null) {
            throw new NoSuchElementException("Schedule not found: " + id);
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            schedule.setName(request.getName());
        }
        if (request.getDescription() != null) {
            schedule.setDescription(request.getDescription());
        }
        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            schedule.setTimezone(request.getTimezone());
        }
        if (request.getIsDefault() != null) {
            schedule.setDefault(request.getIsDefault());
            if (schedule.isDefault()) {
                unsetDefaultSchedules(schedule.getTenantId(), schedule.getId());
            }
        }
        if (request.getHolidayCalendarId() != null) {
            schedule.setHolidayCalendarId(request.getHolidayCalendarId());
        }
        if (request.getOperatingPeriods() != null) {
            schedule.setOperatingPeriods(new ArrayList<>(request.getOperatingPeriods()));
            for (int i = 0; i < schedule.getOperatingPeriods().size(); i++) {
                OperatingPeriodDto period = schedule.getOperatingPeriods().get(i);
                if (period.getId() == null || period.getId().isBlank()) {
                    period.setId("OP-" + schedule.getId() + "-" + (i + 1));
                }
            }
        }

        schedule.validate();
        schedule.setUpdatedAt(Instant.now());
        schedule.setLastUpdatedBy(actor != null ? actor : "SYSTEM");

        scheduleMap.put(schedule.getId(), schedule);
        log.info("Updated business schedule: {} by {}", schedule.getId(), actor);
        return schedule;
    }

    @Override
    public BusinessScheduleDto activateSchedule(String id, String actor) {
        BusinessScheduleDto schedule = scheduleMap.get(id);
        if (schedule == null) {
            throw new NoSuchElementException("Schedule not found: " + id);
        }
        schedule.setStatus(ScheduleStatus.ACTIVE);
        schedule.setActivatedAt(Instant.now());
        schedule.setUpdatedAt(Instant.now());
        schedule.setLastUpdatedBy(actor != null ? actor : "SYSTEM");
        return schedule;
    }

    @Override
    public BusinessScheduleDto deactivateSchedule(String id, String actor) {
        BusinessScheduleDto schedule = scheduleMap.get(id);
        if (schedule == null) {
            throw new NoSuchElementException("Schedule not found: " + id);
        }
        schedule.setStatus(ScheduleStatus.INACTIVE);
        schedule.setDeactivatedAt(Instant.now());
        schedule.setUpdatedAt(Instant.now());
        schedule.setLastUpdatedBy(actor != null ? actor : "SYSTEM");
        return schedule;
    }

    private void unsetDefaultSchedules(String tenantId, String exceptId) {
        for (BusinessScheduleDto s : scheduleMap.values()) {
            if (!s.getId().equals(exceptId) && Objects.equals(s.getTenantId(), tenantId)) {
                s.setDefault(false);
            }
        }
    }

    @Override
    public List<HolidayCalendarDto> listHolidayCalendars(String tenantId) {
        return calendarMap.values().stream()
                .filter(c -> tenantId == null || c.getTenantId() == null || c.getTenantId().equalsIgnoreCase(tenantId))
                .sorted(Comparator.comparing(HolidayCalendarDto::getName))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<HolidayCalendarDto> getHolidayCalendarById(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(calendarMap.get(id));
    }

    @Override
    public HolidayCalendarDto createHolidayCalendar(CreateCalendarRequest request, String actor) {
        if (request == null) {
            throw new IllegalArgumentException("Calendar request cannot be null");
        }
        String id = "CAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();

        HolidayCalendarDto calendar = HolidayCalendarDto.builder()
                .id(id)
                .name(request.getName())
                .description(request.getDescription())
                .timezone(request.getTimezone() != null ? request.getTimezone() : "UTC")
                .tenantId(request.getTenantId())
                .status(ScheduleStatus.ACTIVE)
                .holidays(request.getHolidays() != null ? new ArrayList<>(request.getHolidays()) : new ArrayList<>())
                .createdAt(now)
                .updatedAt(now)
                .createdBy(actor != null ? actor : "SYSTEM")
                .lastUpdatedBy(actor != null ? actor : "SYSTEM")
                .build();

        for (int i = 0; i < calendar.getHolidays().size(); i++) {
            HolidayEntryDto entry = calendar.getHolidays().get(i);
            if (entry.getId() == null || entry.getId().isBlank()) {
                entry.setId("HOL-" + calendar.getId() + "-" + (i + 1));
            }
            entry.validate();
        }

        calendar.validate();
        calendarMap.put(calendar.getId(), calendar);
        log.info("Created holiday calendar: {} ({}) by {}", calendar.getName(), calendar.getId(), actor);
        return calendar;
    }

    @Override
    public HolidayCalendarDto updateHolidayCalendar(String id, UpdateCalendarRequest request, String actor) {
        HolidayCalendarDto calendar = calendarMap.get(id);
        if (calendar == null) {
            throw new NoSuchElementException("Holiday calendar not found: " + id);
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            calendar.setName(request.getName());
        }
        if (request.getDescription() != null) {
            calendar.setDescription(request.getDescription());
        }
        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            calendar.setTimezone(request.getTimezone());
        }
        calendar.validate();
        calendar.setUpdatedAt(Instant.now());
        calendar.setLastUpdatedBy(actor != null ? actor : "SYSTEM");
        return calendar;
    }

    @Override
    public HolidayCalendarDto addHoliday(String calendarId, AddHolidayRequest request, String actor) {
        HolidayCalendarDto calendar = calendarMap.get(calendarId);
        if (calendar == null) {
            throw new NoSuchElementException("Holiday calendar not found: " + calendarId);
        }
        HolidayEntryDto entry = HolidayEntryDto.builder()
                .id("HOL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .holidayDate(request.getHolidayDate())
                .name(request.getName())
                .recurringAnnual(request.isRecurringAnnual())
                .build();
        entry.validate();

        calendar.getHolidays().add(entry);
        calendar.setUpdatedAt(Instant.now());
        calendar.setLastUpdatedBy(actor != null ? actor : "SYSTEM");
        return calendar;
    }

    @Override
    public HolidayCalendarDto removeHoliday(String calendarId, String holidayId, String actor) {
        HolidayCalendarDto calendar = calendarMap.get(calendarId);
        if (calendar == null) {
            throw new NoSuchElementException("Holiday calendar not found: " + calendarId);
        }
        boolean removed = calendar.getHolidays().removeIf(h -> h.getId().equals(holidayId));
        if (!removed) {
            throw new NoSuchElementException("Holiday entry not found: " + holidayId);
        }
        calendar.setUpdatedAt(Instant.now());
        calendar.setLastUpdatedBy(actor != null ? actor : "SYSTEM");
        return calendar;
    }
}

