package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CompanyHolidayRepository;
import com.hyrrapp.modules.calendar.repository.CompanySchedulingPolicyRepository;
import com.hyrrapp.modules.calendar.service.CalendarRecurrenceService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class CalendarRecurrenceServiceImpl implements CalendarRecurrenceService {

    private final CompanyHolidayRepository holidayRepository;
    private final CompanySchedulingPolicyRepository schedulingPolicyRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarSecurityAuditService auditService;

    private static final int MAX_OCCURRENCES_LIMIT = 52;

    @Override
    public List<CalculatedOccurrence> calculateOccurrences(CalendarEvent masterEvent, Company company) {
        if (masterEvent == null || masterEvent.getRecurrencePattern() == null || masterEvent.getRecurrencePattern() == RecurrencePattern.NONE) {
            return Collections.emptyList();
        }

        LocalDateTime masterStart = masterEvent.getStartTime();
        LocalDateTime masterEnd = masterEvent.getEndTime();
        Duration duration = Duration.between(masterStart, masterEnd);
        LocalTime startTimeOfDay = masterStart.toLocalTime();
        ZoneId zoneId = resolveZoneId(masterEvent.getTimezone());

        int interval = masterEvent.getRecurrenceInterval() != null && masterEvent.getRecurrenceInterval() > 0
                ? masterEvent.getRecurrenceInterval()
                : 1;

        int targetCount = masterEvent.getRecurrenceCount() != null && masterEvent.getRecurrenceCount() > 0
                ? Math.min(masterEvent.getRecurrenceCount(), MAX_OCCURRENCES_LIMIT)
                : (masterEvent.getRecurrenceEndDate() != null ? MAX_OCCURRENCES_LIMIT : 10);

        LocalDate endDateLimit = masterEvent.getRecurrenceEndDate() != null
                ? masterEvent.getRecurrenceEndDate().toLocalDate()
                : null;

        HolidayPolicy policy = masterEvent.getHolidayPolicy() != null
                ? masterEvent.getHolidayPolicy()
                : HolidayPolicy.SKIP_OCCURRENCE;

        Map<LocalDate, String> holidayMap = loadCompanyHolidaysMap(company);
        Set<DayOfWeek> workingDays = loadCompanyWorkingDays(company);

        List<CalculatedOccurrence> result = new ArrayList<>();
        int occurrenceIndex = 1;

        switch (masterEvent.getRecurrencePattern()) {
            case DAILY -> {
                boolean weekdaysOnly = isWeekdaysOnlyPattern(masterEvent.getRecurrenceDaysOfWeek());
                LocalDate curDate = masterStart.toLocalDate();
                while (result.size() < targetCount - 1) {
                    curDate = curDate.plusDays(interval);
                    if (endDateLimit != null && curDate.isAfter(endDateLimit)) {
                        break;
                    }
                    if (weekdaysOnly && (curDate.getDayOfWeek() == DayOfWeek.SATURDAY || curDate.getDayOfWeek() == DayOfWeek.SUNDAY)) {
                        continue;
                    }
                    processCandidateDate(curDate, startTimeOfDay, duration, zoneId, holidayMap, workingDays, policy, occurrenceIndex++, result);
                }
            }
            case WEEKLY -> {
                Set<DayOfWeek> daysOfWeek = parseDaysOfWeek(masterEvent.getRecurrenceDaysOfWeek(), masterStart.getDayOfWeek());
                List<DayOfWeek> sortedDays = new ArrayList<>(daysOfWeek);
                Collections.sort(sortedDays);

                LocalDate baseWeekStart = masterStart.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                int weekStep = 0;

                while (result.size() < targetCount - 1 && weekStep < MAX_OCCURRENCES_LIMIT) {
                    LocalDate currentWeekMonday = baseWeekStart.plusWeeks((long) weekStep * interval);
                    for (DayOfWeek dow : sortedDays) {
                        LocalDate candidateDate = currentWeekMonday.with(TemporalAdjusters.nextOrSame(dow));
                        if (!candidateDate.isAfter(masterStart.toLocalDate())) {
                            continue;
                        }
                        if (endDateLimit != null && candidateDate.isAfter(endDateLimit)) {
                            break;
                        }
                        processCandidateDate(candidateDate, startTimeOfDay, duration, zoneId, holidayMap, workingDays, policy, occurrenceIndex++, result);
                        if (result.size() >= targetCount - 1) {
                            break;
                        }
                    }
                    weekStep++;
                }
            }
            case MONTHLY -> {
                MonthlyPatternType mType = masterEvent.getMonthlyPatternType() != null
                        ? masterEvent.getMonthlyPatternType()
                        : MonthlyPatternType.DAY_OF_MONTH;

                YearMonth baseYearMonth = YearMonth.from(masterStart);
                int monthStep = 1;

                while (result.size() < targetCount - 1 && monthStep <= MAX_OCCURRENCES_LIMIT) {
                    YearMonth targetYm = baseYearMonth.plusMonths((long) monthStep * interval);
                    LocalDate candidateDate = calculateMonthlyDate(targetYm, mType, masterEvent, masterStart);

                    if (endDateLimit != null && candidateDate.isAfter(endDateLimit)) {
                        break;
                    }
                    if (candidateDate.isAfter(masterStart.toLocalDate())) {
                        processCandidateDate(candidateDate, startTimeOfDay, duration, zoneId, holidayMap, workingDays, policy, occurrenceIndex++, result);
                    }
                    monthStep++;
                }
            }
            case YEARLY -> {
                int yearStep = 1;
                int baseYear = masterStart.getYear();
                Month month = masterStart.getMonth();
                int day = masterStart.getDayOfMonth();

                while (result.size() < targetCount - 1 && yearStep <= MAX_OCCURRENCES_LIMIT) {
                    int targetYear = baseYear + (yearStep * interval);
                    LocalDate candidateDate;
                    if (month == Month.FEBRUARY && day == 29 && !Year.isLeap(targetYear)) {
                        candidateDate = LocalDate.of(targetYear, Month.FEBRUARY, 28);
                    } else {
                        candidateDate = LocalDate.of(targetYear, month, Math.min(day, Month.of(month.getValue()).length(Year.isLeap(targetYear))));
                    }

                    if (endDateLimit != null && candidateDate.isAfter(endDateLimit)) {
                        break;
                    }
                    processCandidateDate(candidateDate, startTimeOfDay, duration, zoneId, holidayMap, workingDays, policy, occurrenceIndex++, result);
                    yearStep++;
                }
            }
            default -> {}
        }

        return result;
    }

    private void processCandidateDate(
            LocalDate date,
            LocalTime startTime,
            Duration duration,
            ZoneId zoneId,
            Map<LocalDate, String> holidayMap,
            Set<DayOfWeek> workingDays,
            HolidayPolicy policy,
            int index,
            List<CalculatedOccurrence> result
    ) {
        boolean isHoliday = isHolidayOnDate(date, holidayMap);
        String holidayName = isHoliday ? getHolidayName(date, holidayMap) : null;

        if (isHoliday) {
            if (policy == HolidayPolicy.SKIP_OCCURRENCE) {
                log.debug("Skipping occurrence on holiday {} ({})", date, holidayName);
                return;
            } else if (policy == HolidayPolicy.REJECT) {
                throw new BadRequestException("Recurrence occurrence on " + date + " falls on company holiday '" + holidayName + "' (policy=REJECT)");
            } else if (policy == HolidayPolicy.NEXT_WORKING_DAY) {
                LocalDate original = date;
                LocalDate shifted = rollToNextWorkingDay(date, holidayMap, workingDays);
                LocalDateTime start = toZonedTime(shifted, startTime, zoneId);
                LocalDateTime end = start.plus(duration);
                result.add(new CalculatedOccurrence(index, start, end, true, holidayName, original, "Shifted to next working day due to holiday: " + holidayName));
                return;
            }
        }

        LocalDateTime start = toZonedTime(date, startTime, zoneId);
        LocalDateTime end = start.plus(duration);
        result.add(new CalculatedOccurrence(index, start, end, false, holidayName, date, null));
    }

    private LocalDate rollToNextWorkingDay(LocalDate date, Map<LocalDate, String> holidayMap, Set<DayOfWeek> workingDays) {
        LocalDate shifted = date.plusDays(1);
        while (!workingDays.contains(shifted.getDayOfWeek()) || isHolidayOnDate(shifted, holidayMap)) {
            shifted = shifted.plusDays(1);
        }
        return shifted;
    }

    private LocalDate calculateMonthlyDate(YearMonth ym, MonthlyPatternType type, CalendarEvent event, LocalDateTime masterStart) {
        switch (type) {
            case LAST_DAY -> {
                return ym.atEndOfMonth();
            }
            case ORDINAL_WEEKDAY -> {
                DayOfWeek dow = event.getMonthlyDayOfWeek() != null && !event.getMonthlyDayOfWeek().isBlank()
                        ? DayOfWeek.valueOf(event.getMonthlyDayOfWeek().toUpperCase())
                        : masterStart.getDayOfWeek();
                int ordinal = event.getMonthlyOrdinal() != null ? event.getMonthlyOrdinal() : 1;

                if (ordinal == -1) {
                    return ym.atEndOfMonth().with(TemporalAdjusters.previousOrSame(dow));
                } else {
                    return ym.atDay(1).with(TemporalAdjusters.dayOfWeekInMonth(ordinal, dow));
                }
            }
            case DAY_OF_MONTH -> {
                int targetDay = masterStart.getDayOfMonth();
                int maxDay = ym.lengthOfMonth();
                return ym.atDay(Math.min(targetDay, maxDay));
            }
            default -> {
                return ym.atDay(Math.min(masterStart.getDayOfMonth(), ym.lengthOfMonth()));
            }
        }
    }

    @Override
    public RecurrencePreviewResponse previewRecurrence(RecurrencePreviewRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        Company company = resolveUserCompany(actor);

        CalendarEvent dummyEvent = CalendarEvent.builder()
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .timezone(request.getTimezone() != null ? request.getTimezone() : "UTC")
                .recurrencePattern(request.getRecurrencePattern())
                .recurrenceInterval(request.getRecurrenceInterval())
                .recurrenceEndDate(request.getRecurrenceEndDate())
                .recurrenceCount(request.getRecurrenceCount())
                .recurrenceDaysOfWeek(request.getRecurrenceDaysOfWeek())
                .monthlyPatternType(request.getMonthlyPatternType())
                .monthlyOrdinal(request.getMonthlyOrdinal())
                .monthlyDayOfWeek(request.getMonthlyDayOfWeek())
                .holidayPolicy(request.getHolidayPolicy() != null ? request.getHolidayPolicy() : HolidayPolicy.SKIP_OCCURRENCE)
                .build();

        List<CalculatedOccurrence> occurrences = calculateOccurrences(dummyEvent, company);

        Map<LocalDate, String> holidayMap = loadCompanyHolidaysMap(company);
        Set<DayOfWeek> workingDays = loadCompanyWorkingDays(company);
        HolidayPolicy policy = request.getHolidayPolicy() != null ? request.getHolidayPolicy() : HolidayPolicy.SKIP_OCCURRENCE;

        LocalDate initialDate = request.getStartTime().toLocalDate();
        LocalDateTime initialStart = request.getStartTime();
        LocalDateTime initialEnd = request.getEndTime();
        boolean initialAdjusted = false;
        String initialHoliday = null;
        String initialReason = null;

        if (company != null && holidayMap.containsKey(initialDate)) {
            if (policy == HolidayPolicy.NEXT_WORKING_DAY) {
                LocalDate shifted = rollToNextWorkingDay(initialDate, holidayMap, workingDays);
                Duration dur = Duration.between(initialStart, initialEnd);
                initialStart = shifted.atTime(initialStart.toLocalTime());
                initialEnd = initialStart.plus(dur);
                initialAdjusted = true;
                initialHoliday = holidayMap.get(initialDate);
                initialReason = "Rolled forward from holiday " + initialHoliday;
            } else if (policy == HolidayPolicy.REJECT) {
                throw new BadRequestException("Start date falls on company holiday: " + holidayMap.get(initialDate));
            }
        }

        List<OccurrencePreviewDto> dtos = new ArrayList<>();
        dtos.add(OccurrencePreviewDto.builder()
                .occurrenceIndex(0)
                .startTime(initialStart)
                .endTime(initialEnd)
                .isHolidayAdjusted(initialAdjusted)
                .holidayName(initialHoliday)
                .originalDate(initialDate)
                .adjustmentReason(initialReason)
                .build());

        int adjustmentsCount = initialAdjusted ? 1 : 0;
        for (CalculatedOccurrence occ : occurrences) {
            if (occ.isHolidayAdjusted()) {
                adjustmentsCount++;
            }
            dtos.add(OccurrencePreviewDto.builder()
                    .occurrenceIndex(occ.index())
                    .startTime(occ.startTime())
                    .endTime(occ.endTime())
                    .isHolidayAdjusted(occ.isHolidayAdjusted())
                    .holidayName(occ.holidayName())
                    .originalDate(occ.originalDate())
                    .adjustmentReason(occ.adjustmentReason())
                    .build());
        }

        String rrule = buildRrule(dummyEvent);
        String desc = String.format("Repeats %s every %d period(s), total %d occurrence(s)",
                dummyEvent.getRecurrencePattern(),
                dummyEvent.getRecurrenceInterval() != null ? dummyEvent.getRecurrenceInterval() : 1,
                dtos.size());

        return RecurrencePreviewResponse.builder()
                .occurrences(dtos)
                .totalOccurrences(dtos.size())
                .holidayAdjustmentsCount(adjustmentsCount)
                .rrule(rrule)
                .description(desc)
                .build();
    }

    @Override
    public List<CompanyHolidayDto> getCompanyHolidays(Long companyId, Integer year, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        enforceCompanyAccess(companyId, actor);

        List<CompanyHoliday> holidays;
        if (year != null) {
            LocalDate start = LocalDate.of(year, 1, 1);
            LocalDate end = LocalDate.of(year, 12, 31);
            holidays = holidayRepository.findByCompanyIdAndHolidayDateBetweenOrderByHolidayDateAsc(companyId, start, end);
        } else {
            holidays = holidayRepository.findByCompanyIdOrderByHolidayDateAsc(companyId);
        }

        return holidays.stream().map(this::toHolidayDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanyHolidayDto createCompanyHoliday(Long companyId, CreateCompanyHolidayRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        enforceCompanyAdminAccess(companyId, actor);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        if (holidayRepository.existsByCompanyIdAndHolidayDate(companyId, request.getHolidayDate())) {
            throw new BadRequestException("A holiday on " + request.getHolidayDate() + " already exists for this company");
        }

        CompanyHoliday holiday = CompanyHoliday.builder()
                .company(company)
                .name(request.getName().trim())
                .holidayDate(request.getHolidayDate())
                .isRecurringYearly(Boolean.TRUE.equals(request.getIsRecurringYearly()))
                .build();

        CompanyHoliday saved = holidayRepository.save(holiday);
        auditService.recordAuditEvent(actor.getEmail(), actor.getRole().name(), "COMPANY_HOLIDAY_CREATED", "COMPANY",
                String.valueOf(companyId), "ALLOWED", "LOW", "Added holiday: " + saved.getName() + " on " + saved.getHolidayDate());

        return toHolidayDto(saved);
    }

    @Override
    @Transactional
    public void deleteCompanyHoliday(Long holidayId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        CompanyHoliday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException("CompanyHoliday", "id", holidayId));

        enforceCompanyAdminAccess(holiday.getCompany().getId(), actor);

        holidayRepository.delete(holiday);
        auditService.recordAuditEvent(actor.getEmail(), actor.getRole().name(), "COMPANY_HOLIDAY_DELETED", "COMPANY",
                String.valueOf(holiday.getCompany().getId()), "ALLOWED", "LOW", "Deleted holiday ID: " + holidayId);
    }

    @Override
    public CompanySchedulingPolicyDto getCompanySchedulingPolicy(Long companyId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        enforceCompanyAccess(companyId, actor);

        CompanySchedulingPolicy policy = schedulingPolicyRepository.findByCompanyId(companyId)
                .orElseGet(() -> createDefaultSchedulingPolicy(companyId));

        return toPolicyDto(policy);
    }

    @Override
    @Transactional
    public CompanySchedulingPolicyDto updateCompanySchedulingPolicy(Long companyId, UpdateCompanySchedulingPolicyRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        enforceCompanyAdminAccess(companyId, actor);

        CompanySchedulingPolicy policy = schedulingPolicyRepository.findByCompanyId(companyId)
                .orElseGet(() -> createDefaultSchedulingPolicy(companyId));

        if (request.getWorkingDays() != null && !request.getWorkingDays().isBlank()) {
            policy.setWorkingDays(request.getWorkingDays().trim());
        }
        if (request.getDailyStartTime() != null) {
            policy.setDailyStartTime(request.getDailyStartTime());
        }
        if (request.getDailyEndTime() != null) {
            policy.setDailyEndTime(request.getDailyEndTime());
        }
        if (policy.getDailyStartTime().isAfter(policy.getDailyEndTime())) {
            throw new BadRequestException("Daily start time must be before daily end time");
        }
        if (request.getDefaultHolidayPolicy() != null) {
            policy.setDefaultHolidayPolicy(request.getDefaultHolidayPolicy());
        }
        if (request.getMinNoticeHours() != null) {
            policy.setMinNoticeHours(request.getMinNoticeHours());
        }
        if (request.getMaxSchedulingHorizonDays() != null) {
            policy.setMaxSchedulingHorizonDays(request.getMaxSchedulingHorizonDays());
        }
        if (request.getBufferBetweenInterviewsMinutes() != null) {
            policy.setBufferBetweenInterviewsMinutes(request.getBufferBetweenInterviewsMinutes());
        }
        if (request.getAllowHolidayScheduling() != null) {
            policy.setAllowHolidayScheduling(request.getAllowHolidayScheduling());
        }

        CompanySchedulingPolicy saved = schedulingPolicyRepository.save(policy);
        auditService.recordAuditEvent(actor.getEmail(), actor.getRole().name(), "COMPANY_SCHEDULING_POLICY_UPDATED",
                "COMPANY", String.valueOf(companyId), "ALLOWED", "LOW", "Updated scheduling policies");

        return toPolicyDto(saved);
    }

    @Override
    public String buildRrule(CalendarEvent event) {
        if (event == null || event.getRecurrencePattern() == null || event.getRecurrencePattern() == RecurrencePattern.NONE) {
            return "";
        }
        StringBuilder sb = new StringBuilder("RRULE:FREQ=").append(event.getRecurrencePattern().name());
        int interval = event.getRecurrenceInterval() != null && event.getRecurrenceInterval() > 0 ? event.getRecurrenceInterval() : 1;
        if (interval > 1) {
            sb.append(";INTERVAL=").append(interval);
        }
        if (event.getRecurrenceDaysOfWeek() != null && !event.getRecurrenceDaysOfWeek().isBlank()) {
            String byday = Arrays.stream(event.getRecurrenceDaysOfWeek().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(this::toIcalWeekday)
                    .collect(Collectors.joining(","));
            if (!byday.isBlank()) {
                sb.append(";BYDAY=").append(byday);
            }
        }
        if (event.getRecurrenceCount() != null && event.getRecurrenceCount() > 0) {
            sb.append(";COUNT=").append(event.getRecurrenceCount());
        } else if (event.getRecurrenceEndDate() != null) {
            String utcEnd = event.getRecurrenceEndDate().toString().replaceAll("[-:]", "").split("\\.")[0] + "Z";
            sb.append(";UNTIL=").append(utcEnd);
        }
        return sb.toString();
    }

    private String toIcalWeekday(String day) {
        String clean = day.toUpperCase().trim();
        return switch (clean) {
            case "MONDAY", "MON", "MO" -> "MO";
            case "TUESDAY", "TUE", "TU" -> "TU";
            case "WEDNESDAY", "WED", "WE" -> "WE";
            case "THURSDAY", "THU", "TH" -> "TH";
            case "FRIDAY", "FRI", "FR" -> "FR";
            case "SATURDAY", "SAT", "SA" -> "SA";
            case "SUNDAY", "SUN", "SU" -> "SU";
            default -> clean.length() >= 2 ? clean.substring(0, 2) : clean;
        };
    }

    private ZoneId resolveZoneId(String tz) {
        if (tz == null || tz.isBlank()) return ZoneId.of("UTC");
        try {
            return ZoneId.of(tz.trim());
        } catch (Exception e) {
            return ZoneId.of("UTC");
        }
    }

    private LocalDateTime toZonedTime(LocalDate date, LocalTime time, ZoneId zoneId) {
        ZonedDateTime zdt = ZonedDateTime.of(date, time, zoneId);
        return zdt.toLocalDateTime();
    }

    private Set<DayOfWeek> parseDaysOfWeek(String raw, DayOfWeek defaultDay) {
        if (raw == null || raw.isBlank()) {
            return Set.of(defaultDay);
        }
        Set<DayOfWeek> result = new HashSet<>();
        for (String s : raw.split(",")) {
            String c = s.trim().toUpperCase();
            switch (c) {
                case "MO", "MON", "MONDAY" -> result.add(DayOfWeek.MONDAY);
                case "TU", "TUE", "TUESDAY" -> result.add(DayOfWeek.TUESDAY);
                case "WE", "WED", "WEDNESDAY" -> result.add(DayOfWeek.WEDNESDAY);
                case "TH", "THU", "THURSDAY" -> result.add(DayOfWeek.THURSDAY);
                case "FR", "FRI", "FRIDAY" -> result.add(DayOfWeek.FRIDAY);
                case "SA", "SAT", "SATURDAY" -> result.add(DayOfWeek.SATURDAY);
                case "SU", "SUN", "SUNDAY" -> result.add(DayOfWeek.SUNDAY);
            }
        }
        return result.isEmpty() ? Set.of(defaultDay) : result;
    }

    private boolean isWeekdaysOnlyPattern(String raw) {
        if (raw == null) return false;
        String upper = raw.toUpperCase();
        return upper.contains("MON") && upper.contains("TUE") && upper.contains("WED")
                && upper.contains("THU") && upper.contains("FRI")
                && !upper.contains("SAT") && !upper.contains("SUN");
    }

    private Map<LocalDate, String> loadCompanyHolidaysMap(Company company) {
        if (company == null) return Collections.emptyMap();
        List<CompanyHoliday> list = holidayRepository.findByCompanyIdOrderByHolidayDateAsc(company.getId());
        Map<LocalDate, String> map = new HashMap<>();
        for (CompanyHoliday h : list) {
            map.put(h.getHolidayDate(), h.getName());
            if (h.isRecurringYearly()) {
                // Also map for next 5 years
                int baseYear = h.getHolidayDate().getYear();
                for (int y = 1; y <= 5; y++) {
                    map.put(h.getHolidayDate().plusYears(y), h.getName());
                }
            }
        }
        return map;
    }

    private boolean isHolidayOnDate(LocalDate date, Map<LocalDate, String> map) {
        return map.containsKey(date);
    }

    private String getHolidayName(LocalDate date, Map<LocalDate, String> map) {
        return map.get(date);
    }

    private Set<DayOfWeek> loadCompanyWorkingDays(Company company) {
        Set<DayOfWeek> defaultWorkingDays = Set.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);
        if (company == null) return defaultWorkingDays;
        Optional<CompanySchedulingPolicy> polOpt = schedulingPolicyRepository.findByCompanyId(company.getId());
        if (polOpt.isEmpty() || polOpt.get().getWorkingDays() == null || polOpt.get().getWorkingDays().isBlank()) {
            return defaultWorkingDays;
        }
        Set<DayOfWeek> parsed = parseDaysOfWeek(polOpt.get().getWorkingDays(), DayOfWeek.MONDAY);
        return parsed.isEmpty() ? defaultWorkingDays : parsed;
    }

    private CompanySchedulingPolicy createDefaultSchedulingPolicy(Long companyId) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));
        CompanySchedulingPolicy p = CompanySchedulingPolicy.builder()
                .company(company)
                .workingDays("MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY")
                .dailyStartTime(LocalTime.of(9, 0))
                .dailyEndTime(LocalTime.of(17, 0))
                .defaultHolidayPolicy(HolidayPolicy.SKIP_OCCURRENCE)
                .minNoticeHours(2)
                .maxSchedulingHorizonDays(90)
                .bufferBetweenInterviewsMinutes(15)
                .allowHolidayScheduling(false)
                .build();
        return schedulingPolicyRepository.save(p);
    }

    private User findUserByEmail(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalized));
    }

    private Company resolveUserCompany(User user) {
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        if (!memberships.isEmpty()) {
            return memberships.get(0).getCompany();
        }
        return null;
    }

    private void enforceCompanyAccess(Long companyId, User actor) {
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        boolean isMember = companyMemberRepository.findByUserIdAndCompanyId(actor.getId(), companyId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();
        if (!isMember) {
            throw new org.springframework.security.access.AccessDeniedException("User is not an active member of company ID: " + companyId);
        }
    }

    private void enforceCompanyAdminAccess(Long companyId, User actor) {
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(actor.getId(), companyId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("User is not an active member of company ID: " + companyId));

        if (member.getRole() != null) {
            com.hyrrapp.modules.company.entity.CompanyRole r = member.getRole();
            if (r == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN
                    || r == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER
                    || r == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER) {
                return;
            }
        }
        throw new org.springframework.security.access.AccessDeniedException("Requires company administrator or recruiter role to manage scheduling policies and holidays");
    }

    private CompanyHolidayDto toHolidayDto(CompanyHoliday h) {
        return CompanyHolidayDto.builder()
                .id(h.getId())
                .companyId(h.getCompany().getId())
                .name(h.getName())
                .holidayDate(h.getHolidayDate())
                .isRecurringYearly(h.isRecurringYearly())
                .build();
    }

    private CompanySchedulingPolicyDto toPolicyDto(CompanySchedulingPolicy p) {
        return CompanySchedulingPolicyDto.builder()
                .id(p.getId())
                .companyId(p.getCompany().getId())
                .workingDays(p.getWorkingDays())
                .dailyStartTime(p.getDailyStartTime())
                .dailyEndTime(p.getDailyEndTime())
                .defaultHolidayPolicy(p.getDefaultHolidayPolicy())
                .minNoticeHours(p.getMinNoticeHours())
                .maxSchedulingHorizonDays(p.getMaxSchedulingHorizonDays())
                .bufferBetweenInterviewsMinutes(p.getBufferBetweenInterviewsMinutes())
                .allowHolidayScheduling(p.isAllowHolidayScheduling())
                .build();
    }
}
