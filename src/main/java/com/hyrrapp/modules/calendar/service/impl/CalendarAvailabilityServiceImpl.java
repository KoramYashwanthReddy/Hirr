package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.CalendarScheduleConflictException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarAvailabilityServiceImpl implements CalendarAvailabilityService {

    private static final Set<InterviewStatus> ACTIVE_INTERVIEW_STATUSES = Set.of(
            InterviewStatus.SCHEDULED,
            InterviewStatus.RESCHEDULED
    );

    private final UserWorkingHoursRepository workingHoursRepository;
    private final UserAvailabilityExceptionRepository availabilityExceptionRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CalendarRepository calendarRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarSecurityAuditService auditService;
    private final AvailabilitySlotRepository availabilitySlotRepository;

    @Override
    @Transactional(readOnly = true)
    public WorkingHoursDto getWorkingHours(Long userId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "VIEW_WORKING_HOURS");

        return loadWorkingHoursDto(targetUser);
    }

    @Override
    @Transactional
    public WorkingHoursDto updateWorkingHours(Long userId, UpdateWorkingHoursRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "MANAGE_WORKING_HOURS");

        String effectiveTimezone = request.getTimezone() != null && !request.getTimezone().isBlank()
                ? request.getTimezone().trim()
                : (targetUser.getTimezone() != null ? targetUser.getTimezone() : "UTC");
        validateZoneId(effectiveTimezone);

        if (request.getPeriods() != null) {
            validateWorkingPeriods(request.getPeriods());
        }

        workingHoursRepository.deleteByUserId(targetUser.getId());

        int defaultBufBefore = request.getDefaultBufferBeforeMinutes() != null ? request.getDefaultBufferBeforeMinutes() : 0;
        int defaultBufAfter = request.getDefaultBufferAfterMinutes() != null ? request.getDefaultBufferAfterMinutes() : 0;

        List<UserWorkingHours> entities = new ArrayList<>();
        if (request.getPeriods() != null) {
            for (UpdateWorkingHoursRequest.PeriodRequest p : request.getPeriods()) {
                UserWorkingHours wh = UserWorkingHours.builder()
                        .user(targetUser)
                        .dayOfWeek(p.getDayOfWeek())
                        .startTime(p.getStartTime())
                        .endTime(p.getEndTime())
                        .timezone(effectiveTimezone)
                        .isActive(p.getIsActive() != null ? p.getIsActive() : true)
                        .isOvernight(Boolean.TRUE.equals(p.getIsOvernight()))
                        .bufferBeforeMinutes(p.getBufferBeforeMinutes() != null ? p.getBufferBeforeMinutes() : defaultBufBefore)
                        .bufferAfterMinutes(p.getBufferAfterMinutes() != null ? p.getBufferAfterMinutes() : defaultBufAfter)
                        .build();
                entities.add(wh);
            }
        }

        workingHoursRepository.saveAll(entities);

        if (targetUser.getTimezone() == null || !targetUser.getTimezone().equalsIgnoreCase(effectiveTimezone)) {
            targetUser.setTimezone(effectiveTimezone);
            userRepository.save(targetUser);
        }

        auditService.recordAuditEvent(
                actor.getEmail(),
                actor.getRole().name(),
                "WORKING_HOURS_UPDATED",
                "USER",
                String.valueOf(targetUser.getId()),
                "ALLOWED",
                "LOW",
                "Updated working hours for user " + targetUser.getEmail()
        );

        log.info("Updated working hours for user {} by {}", targetUser.getEmail(), actorEmail);
        return loadWorkingHoursDto(targetUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserAvailabilityExceptionDto> getExceptions(Long userId, LocalDate fromDate, LocalDate toDate, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "VIEW_AVAILABILITY_EXCEPTIONS");

        LocalDate start = fromDate != null ? fromDate : LocalDate.now().minusMonths(1);
        LocalDate end = toDate != null ? toDate : start.plusYears(1);

        if (end.isBefore(start)) {
            throw new BadRequestException("End date cannot be before start date");
        }

        List<UserAvailabilityException> list = availabilityExceptionRepository
                .findByUserIdAndExceptionDateBetweenOrderByExceptionDateAscStartTimeAsc(targetUser.getId(), start, end);

        return list.stream().map(this::toExceptionDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserAvailabilityExceptionDto createException(Long userId, CreateAvailabilityExceptionRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "MANAGE_AVAILABILITY_EXCEPTIONS");

        if (request.getExceptionDate() == null) {
            throw new BadRequestException("Exception date is required");
        }

        boolean allDay = Boolean.TRUE.equals(request.getIsAllDay());
        if (!allDay) {
            if (request.getStartTime() == null || request.getEndTime() == null) {
                throw new BadRequestException("Start time and end time are required for partial day exceptions");
            }
            if (!request.getStartTime().isBefore(request.getEndTime())) {
                throw new BadRequestException("Start time must be before end time");
            }
        }

        UserAvailabilityException exception = UserAvailabilityException.builder()
                .user(targetUser)
                .exceptionDate(request.getExceptionDate())
                .startTime(allDay ? null : request.getStartTime())
                .endTime(allDay ? null : request.getEndTime())
                .isAvailable(Boolean.TRUE.equals(request.getIsAvailable()))
                .isAllDay(allDay)
                .reason(request.getReason() != null ? request.getReason().trim() : null)
                .build();

        UserAvailabilityException saved = availabilityExceptionRepository.save(exception);

        auditService.recordAuditEvent(
                actor.getEmail(),
                actor.getRole().name(),
                "AVAILABILITY_EXCEPTION_CREATED",
                "USER",
                String.valueOf(targetUser.getId()),
                "ALLOWED",
                "LOW",
                "Created availability exception on " + saved.getExceptionDate() + " for " + targetUser.getEmail()
        );

        return toExceptionDto(saved);
    }

    @Override
    @Transactional
    public void deleteException(Long exceptionId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        UserAvailabilityException exception = availabilityExceptionRepository.findById(exceptionId)
                .orElseThrow(() -> new ResourceNotFoundException("UserAvailabilityException", "id", exceptionId));

        validateUserAccess(actor, exception.getUser(), "MANAGE_AVAILABILITY_EXCEPTIONS");

        availabilityExceptionRepository.delete(exception);
        auditService.recordAuditEvent(
                actor.getEmail(),
                actor.getRole().name(),
                "AVAILABILITY_EXCEPTION_DELETED",
                "USER",
                String.valueOf(exception.getUser().getId()),
                "ALLOWED",
                "LOW",
                "Deleted availability exception ID " + exceptionId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ConflictCheckResultDto checkConflicts(CheckConflictRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);

        if (request.getStartTime() == null || request.getEndTime() == null) {
            throw new BadRequestException("Start time and end time are required");
        }
        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw new BadRequestException("Start time must be strictly before end time");
        }

        String requestTz = request.getTimezone() != null && !request.getTimezone().isBlank()
                ? request.getTimezone().trim()
                : "UTC";
        validateZoneId(requestTz);

        ZoneId reqZone = ZoneId.of(requestTz);
        ZonedDateTime reqStartUtc = request.getStartTime().atZone(reqZone).withZoneSameInstant(ZoneOffset.UTC);
        ZonedDateTime reqEndUtc = request.getEndTime().atZone(reqZone).withZoneSameInstant(ZoneOffset.UTC);

        LocalDateTime utcStart = reqStartUtc.toLocalDateTime();
        LocalDateTime utcEnd = reqEndUtc.toLocalDateTime();

        Set<User> participants = resolveParticipants(request.getParticipantUserIds(), request.getParticipantEmails());
        if (participants.isEmpty()) {
            participants.add(actor);
        }

        int reqBufBefore = request.getBufferBeforeMinutes() != null ? request.getBufferBeforeMinutes() : 0;
        int reqBufAfter = request.getBufferAfterMinutes() != null ? request.getBufferAfterMinutes() : 0;

        List<ConflictDetailDto> conflicts = new ArrayList<>();

        for (User participant : participants) {
            validateTenantIsolation(actor, participant);

            // 1. Working Hours & Exceptions check in participant's timezone
            checkWorkingHoursAndExceptions(participant, reqStartUtc, reqEndUtc, conflicts);

            // 2. Existing Calendar Events check
            checkCalendarEventConflicts(
                    participant,
                    utcStart,
                    utcEnd,
                    reqBufBefore,
                    reqBufAfter,
                    request.getExcludeEventId(),
                    actor,
                    conflicts
            );

            // 3. Existing Interviews check
            checkInterviewConflicts(
                    participant,
                    utcStart,
                    utcEnd,
                    request.getExcludeInterviewId(),
                    actor,
                    conflicts
            );

            // 4. Existing Reserved Availability Slots check
            checkSlotConflicts(participant, utcStart, utcEnd, request.getExcludeInterviewId(), conflicts);
        }

        List<AvailabilityIntervalDto> suggestedSlots = new ArrayList<>();
        if (!conflicts.isEmpty() && request.isSuggestAlternatives()) {
            suggestedSlots = calculateSuggestedSlots(participants, reqStartUtc, reqEndUtc, Duration.between(utcStart, utcEnd).toMinutes());
        }

        return ConflictCheckResultDto.ofConflicts(conflicts, suggestedSlots);
    }

    @Override
    @Transactional(readOnly = true)
    public void validateNoConflicts(CheckConflictRequest request, String actorEmail) {
        ConflictCheckResultDto result = checkConflicts(request, actorEmail);
        if (result.isHasConflict()) {
            String firstMsg = result.getConflicts().get(0).getMessage();
            String summary = String.format("Scheduling conflict: %s (%d total conflict(s))", firstMsg, result.getConflictCount());
            log.warn("Scheduling conflict detected for actor {}: {}", actorEmail, summary);
            throw new CalendarScheduleConflictException(summary, result);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserAvailabilityScheduleDto> queryAvailability(QueryAvailabilityRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);

        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new BadRequestException("Start date and end date are required");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("End date cannot be before start date");
        }
        if (Period.between(request.getStartDate(), request.getEndDate()).getDays() > 62) {
            throw new BadRequestException("Availability query date range cannot exceed 62 days");
        }

        Set<User> targets = resolveParticipants(request.getUserIds(), request.getEmails());
        if (targets.isEmpty()) {
            targets.add(actor);
        }

        List<UserAvailabilityScheduleDto> schedules = new ArrayList<>();
        LocalDateTime searchStart = request.getStartDate().atStartOfDay();
        LocalDateTime searchEnd = request.getEndDate().plusDays(1).atStartOfDay();

        for (User user : targets) {
            validateTenantIsolation(actor, user);

            WorkingHoursDto wh = loadWorkingHoursDto(user);
            List<UserAvailabilityExceptionDto> exceptions = availabilityExceptionRepository
                    .findByUserIdAndExceptionDateBetweenOrderByExceptionDateAscStartTimeAsc(user.getId(), request.getStartDate(), request.getEndDate())
                    .stream().map(this::toExceptionDto).collect(Collectors.toList());

            List<AvailabilityIntervalDto> busyIntervals = collectBusyIntervals(user, searchStart, searchEnd, actor);
            List<AvailabilityIntervalDto> freeSlots = computeFreeSlots(wh, exceptions, busyIntervals, request.getStartDate(), request.getEndDate(), request.getMeetingDurationMinutes());

            UserAvailabilityScheduleDto schedule = UserAvailabilityScheduleDto.builder()
                    .userId(user.getId())
                    .userEmail(user.getEmail())
                    .userName(user.getName())
                    .timezone(wh.getTimezone())
                    .workingHours(wh)
                    .exceptions(exceptions)
                    .busyIntervals(busyIntervals)
                    .availableSlots(freeSlots)
                    .build();

            schedules.add(schedule);
        }

        return schedules;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailabilityIntervalDto> findAvailableSlots(QueryAvailabilityRequest request, String actorEmail) {
        List<UserAvailabilityScheduleDto> schedules = queryAvailability(request, actorEmail);
        if (schedules.isEmpty()) {
            return Collections.emptyList();
        }

        // Mutual free slots: intersect free slots across all requested participants
        List<AvailabilityIntervalDto> mutualSlots = schedules.get(0).getAvailableSlots();
        for (int i = 1; i < schedules.size(); i++) {
            List<AvailabilityIntervalDto> current = schedules.get(i).getAvailableSlots();
            mutualSlots = intersectIntervals(mutualSlots, current);
            if (mutualSlots.isEmpty()) break;
        }

        return mutualSlots;
    }

    // =========================================================================
    // Internal conflict checking algorithms
    // =========================================================================

    private void checkWorkingHoursAndExceptions(
            User participant,
            ZonedDateTime reqStartUtc,
            ZonedDateTime reqEndUtc,
            List<ConflictDetailDto> conflicts
    ) {
        ZoneId participantZone = resolveUserZone(participant);
        ZonedDateTime localStart = reqStartUtc.withZoneSameInstant(participantZone);
        ZonedDateTime localEnd = reqEndUtc.withZoneSameInstant(participantZone);

        LocalDate startDate = localStart.toLocalDate();
        LocalDate endDate = localEnd.toLocalDate();

        // Check each day covered by the requested interval
        LocalDate curDate = startDate;
        while (!curDate.isAfter(endDate)) {
            final LocalDate checkDate = curDate;
            List<UserAvailabilityException> exceptions = availabilityExceptionRepository
                    .findByUserIdAndExceptionDateOrderByStartTimeAsc(participant.getId(), checkDate);

            boolean hasAllDayUnavail = exceptions.stream().anyMatch(e -> e.isAllDay() && !e.isAvailable());
            if (hasAllDayUnavail) {
                UserAvailabilityException unavail = exceptions.stream().filter(e -> e.isAllDay() && !e.isAvailable()).findFirst().get();
                conflicts.add(ConflictDetailDto.builder()
                        .category(ConflictCategory.UNAVAILABLE_EXCEPTION)
                        .userId(participant.getId())
                        .userEmail(participant.getEmail())
                        .userName(participant.getName())
                        .conflictingStartTime(checkDate.atStartOfDay())
                        .conflictingEndTime(checkDate.plusDays(1).atStartOfDay())
                        .message(String.format("Participant %s is unavailable on %s%s",
                                participant.getName() != null ? participant.getName() : participant.getEmail(),
                                checkDate,
                                unavail.getReason() != null ? " (" + unavail.getReason() + ")" : ""))
                        .build());
                curDate = curDate.plusDays(1);
                continue;
            }

            // Partial day unavailable exceptions
            LocalTime intervalDayStart = checkDate.equals(startDate) ? localStart.toLocalTime() : LocalTime.MIN;
            LocalTime intervalDayEnd = checkDate.equals(endDate) ? localEnd.toLocalTime() : LocalTime.MAX;

            for (UserAvailabilityException ex : exceptions) {
                if (!ex.isAllDay() && !ex.isAvailable() && ex.getStartTime() != null && ex.getEndTime() != null) {
                    if (intervalDayStart.isBefore(ex.getEndTime()) && intervalDayEnd.isAfter(ex.getStartTime())) {
                        conflicts.add(ConflictDetailDto.builder()
                                .category(ConflictCategory.UNAVAILABLE_EXCEPTION)
                                .userId(participant.getId())
                                .userEmail(participant.getEmail())
                                .userName(participant.getName())
                                .conflictingStartTime(checkDate.atTime(ex.getStartTime()))
                                .conflictingEndTime(checkDate.atTime(ex.getEndTime()))
                                .message(String.format("Participant %s is unavailable during %s - %s on %s%s",
                                        participant.getName() != null ? participant.getName() : participant.getEmail(),
                                        ex.getStartTime(), ex.getEndTime(), checkDate,
                                        ex.getReason() != null ? " (" + ex.getReason() + ")" : ""))
                                .build());
                    }
                }
            }

            // If an all-day available exception exists, it explicitly allows working on that day
            boolean hasAllDayAvail = exceptions.stream().anyMatch(e -> e.isAllDay() && e.isAvailable());
            if (!hasAllDayAvail) {
                // Check regular recurring working hours for this weekday
                DayOfWeek dow = checkDate.getDayOfWeek();
                List<UserWorkingHours> workingHours = workingHoursRepository
                        .findByUserIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(participant.getId(), dow);

                if (workingHours.isEmpty()) {
                    // Check if user has custom working hours configured
                    List<UserWorkingHours> anyCustom = workingHoursRepository.findByUserId(participant.getId());
                    if (!anyCustom.isEmpty()) {
                        // User has custom hours defined, but this day is non-working
                        conflicts.add(ConflictDetailDto.builder()
                                .category(ConflictCategory.OUTSIDE_WORKING_HOURS)
                                .userId(participant.getId())
                                .userEmail(participant.getEmail())
                                .userName(participant.getName())
                                .conflictingStartTime(checkDate.atStartOfDay())
                                .conflictingEndTime(checkDate.plusDays(1).atStartOfDay())
                                .message(String.format("Participant %s does not work on %s",
                                        participant.getName() != null ? participant.getName() : participant.getEmail(), dow))
                                .build());
                    }
                } else {
                    // Participant has active periods for this day. Verify interval falls inside one period.
                    boolean fitsInPeriod = false;
                    for (UserWorkingHours p : workingHours) {
                        if (!intervalDayStart.isBefore(p.getStartTime()) && !intervalDayEnd.isAfter(p.getEndTime())) {
                            fitsInPeriod = true;
                            break;
                        }
                    }
                    if (!fitsInPeriod) {
                        conflicts.add(ConflictDetailDto.builder()
                                .category(ConflictCategory.OUTSIDE_WORKING_HOURS)
                                .userId(participant.getId())
                                .userEmail(participant.getEmail())
                                .userName(participant.getName())
                                .conflictingStartTime(checkDate.atTime(workingHours.get(0).getStartTime()))
                                .conflictingEndTime(checkDate.atTime(workingHours.get(workingHours.size() - 1).getEndTime()))
                                .message(String.format("Requested time (%s - %s) is outside configured working hours for participant %s",
                                        intervalDayStart, intervalDayEnd,
                                        participant.getName() != null ? participant.getName() : participant.getEmail()))
                                .build());
                    }
                }
            }

            curDate = curDate.plusDays(1);
        }
    }

    private void checkCalendarEventConflicts(
            User participant,
            LocalDateTime reqStart,
            LocalDateTime reqEnd,
            int reqBufBefore,
            int reqBufAfter,
            Long excludeEventId,
            User actor,
            List<ConflictDetailDto> conflicts
    ) {
        // Effective window to query: expand by maximum potential buffer (e.g. 120 mins)
        LocalDateTime queryStart = reqStart.minusHours(4);
        LocalDateTime queryEnd = reqEnd.plusHours(4);

        // Fetch events where user is creator or participant
        List<CalendarParticipant> partRecords = calendarParticipantRepository.findByUserId(participant.getId());
        List<CalendarEvent> directCreated = calendarEventRepository.findByCreatedById(participant.getId());

        Set<CalendarEvent> candidateEvents = new LinkedHashSet<>();
        candidateEvents.addAll(directCreated);
        for (CalendarParticipant cp : partRecords) {
            if (cp.getEvent() != null && cp.getStatus() != CalendarParticipantStatus.DECLINED) {
                candidateEvents.add(cp.getEvent());
            }
        }

        // Also check by participant email if user has email
        if (participant.getEmail() != null) {
            // Find by email in range
        }

        WorkingHoursDto wh = loadWorkingHoursDto(participant);
        int userBufBefore = wh.getDefaultBufferBeforeMinutes() != null ? wh.getDefaultBufferBeforeMinutes() : 0;
        int userBufAfter = wh.getDefaultBufferAfterMinutes() != null ? wh.getDefaultBufferAfterMinutes() : 0;

        int effBufBefore = Math.max(reqBufBefore, userBufBefore);
        int effBufAfter = Math.max(reqBufAfter, userBufAfter);

        for (CalendarEvent event : candidateEvents) {
            if (event.getStatus() == CalendarEventStatus.CANCELLED) {
                continue;
            }
            if (excludeEventId != null) {
                if (event.getId().equals(excludeEventId)) {
                    continue;
                }
                if (event.getParentEventId() != null && event.getParentEventId().equals(excludeEventId)) {
                    continue;
                }
                if (excludeEventId.equals(event.getParentEventId())) {
                    continue;
                }
            }

            LocalDateTime evStart = event.getStartTime();
            LocalDateTime evEnd = event.getEndTime();
            if (evStart == null || evEnd == null) continue;

            LocalDateTime blockedStart = evStart.minusMinutes(effBufBefore);
            LocalDateTime blockedEnd = evEnd.plusMinutes(effBufAfter);

            // Mathematical half-open interval overlap check
            if (reqStart.isBefore(blockedEnd) && reqEnd.isAfter(blockedStart)) {
                boolean isPureBufferConflict = (reqStart.isBefore(evStart) && reqEnd.isAfter(blockedStart) && !reqEnd.isAfter(evStart))
                        || (reqStart.isBefore(blockedEnd) && reqStart.isAfter(evEnd) && !reqStart.isBefore(evEnd));

                ConflictCategory cat = isPureBufferConflict ? ConflictCategory.BUFFER_CONFLICT : ConflictCategory.EVENT_OVERLAP;

                boolean canSeeDetails = canCallerSeeEventDetails(actor, event, participant);
                String msg;
                if (cat == ConflictCategory.BUFFER_CONFLICT) {
                    msg = String.format("Selected time conflicts with the required transition buffer around existing commitment for %s",
                            participant.getName() != null ? participant.getName() : participant.getEmail());
                } else {
                    if (canSeeDetails) {
                        msg = String.format("Conflicts with event '%s' (%s - %s) for %s",
                                event.getTitle(), evStart, evEnd, participant.getName() != null ? participant.getName() : participant.getEmail());
                    } else {
                        msg = String.format("Participant %s has a conflicting calendar commitment (%s - %s)",
                                participant.getName() != null ? participant.getName() : participant.getEmail(), evStart, evEnd);
                    }
                }

                conflicts.add(ConflictDetailDto.builder()
                        .category(cat)
                        .userId(participant.getId())
                        .userEmail(participant.getEmail())
                        .userName(participant.getName())
                        .conflictingStartTime(evStart)
                        .conflictingEndTime(evEnd)
                        .conflictingEventId(canSeeDetails ? event.getId() : null)
                        .conflictingInterviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                        .message(msg)
                        .build());
            }
        }
    }

    private void checkInterviewConflicts(
            User participant,
            LocalDateTime reqStart,
            LocalDateTime reqEnd,
            Long excludeInterviewId,
            User actor,
            List<ConflictDetailDto> conflicts
    ) {
        List<Interview> activeInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(participant.getId(), ACTIVE_INTERVIEW_STATUSES);

        for (Interview interview : activeInterviews) {
            if (excludeInterviewId != null && interview.getId().equals(excludeInterviewId)) {
                continue;
            }
            LocalDateTime iStart = interview.getScheduledAt();
            if (iStart == null) continue;
            LocalDateTime iEnd = iStart.plusMinutes(interview.getDurationMinutes());

            // Mathematical overlap
            if (reqStart.isBefore(iEnd) && reqEnd.isAfter(iStart)) {
                // Check if already registered under calendar events
                boolean alreadyReported = conflicts.stream().anyMatch(c ->
                        interview.getId().equals(c.getConflictingInterviewId())
                );
                if (alreadyReported) continue;

                boolean canSee = actor.getId().equals(participant.getId())
                        || (actor.getRole() == Role.SUPER_ADMIN)
                        || isSameCompany(actor, participant);

                String msg = canSee
                        ? String.format("Interviewer %s has another interview scheduled: %s (%s - %s)",
                                participant.getName() != null ? participant.getName() : participant.getEmail(),
                                interview.getInterviewTitle() != null ? interview.getInterviewTitle() : interview.getRound(),
                                iStart, iEnd)
                        : String.format("Participant %s has a conflicting scheduled interview (%s - %s)",
                                participant.getName() != null ? participant.getName() : participant.getEmail(), iStart, iEnd);

                conflicts.add(ConflictDetailDto.builder()
                        .category(ConflictCategory.INTERVIEW_OVERLAP)
                        .userId(participant.getId())
                        .userEmail(participant.getEmail())
                        .userName(participant.getName())
                        .conflictingStartTime(iStart)
                        .conflictingEndTime(iEnd)
                        .conflictingInterviewId(interview.getId())
                        .message(msg)
                        .build());
            }
        }
    }

    private List<AvailabilityIntervalDto> calculateSuggestedSlots(
            Set<User> participants,
            ZonedDateTime reqStartUtc,
            ZonedDateTime reqEndUtc,
            long durationMinutes
    ) {
        if (durationMinutes <= 0) durationMinutes = 30;
        List<AvailabilityIntervalDto> suggestions = new ArrayList<>();

        ZoneId searchZone = resolveUserZone(participants.iterator().next());
        LocalDate baseDate = reqStartUtc.withZoneSameInstant(searchZone).toLocalDate();

        // Search within next 3 days, standard hours 09:00 - 18:00
        for (int dayOffset = 0; dayOffset <= 3 && suggestions.size() < 4; dayOffset++) {
            LocalDate testDate = baseDate.plusDays(dayOffset);
            if (testDate.getDayOfWeek() == DayOfWeek.SATURDAY || testDate.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            LocalTime slotTime = LocalTime.of(9, 0);
            while (slotTime.plusMinutes(durationMinutes).isBefore(LocalTime.of(18, 1)) && suggestions.size() < 4) {
                ZonedDateTime slotStart = testDate.atTime(slotTime).atZone(searchZone);
                ZonedDateTime slotEnd = slotStart.plusMinutes(durationMinutes);

                ZonedDateTime slotStartUtc = slotStart.withZoneSameInstant(ZoneOffset.UTC);
                ZonedDateTime slotEndUtc = slotEnd.withZoneSameInstant(ZoneOffset.UTC);

                boolean slotHasConflict = false;
                for (User p : participants) {
                    List<ConflictDetailDto> testConflicts = new ArrayList<>();
                    checkWorkingHoursAndExceptions(p, slotStartUtc, slotEndUtc, testConflicts);
                    checkCalendarEventConflicts(p, slotStartUtc.toLocalDateTime(), slotEndUtc.toLocalDateTime(), 0, 0, null, p, testConflicts);
                    if (!testConflicts.isEmpty()) {
                        slotHasConflict = true;
                        break;
                    }
                }

                if (!slotHasConflict) {
                    suggestions.add(AvailabilityIntervalDto.builder()
                            .startTime(slotStart.toLocalDateTime())
                            .endTime(slotEnd.toLocalDateTime())
                            .available(true)
                            .reason("Mutual free time slot")
                            .build());
                }

                slotTime = slotTime.plusMinutes(30);
            }
        }

        return suggestions;
    }

    private List<AvailabilityIntervalDto> collectBusyIntervals(User user, LocalDateTime start, LocalDateTime end, User actor) {
        List<AvailabilityIntervalDto> busy = new ArrayList<>();

        List<CalendarEvent> events = calendarEventRepository.findEventsInRangeForCalendars(
                getAccessibleCalendarIdsForUser(user), start, end
        );

        for (CalendarEvent e : events) {
            if (e.getStatus() == CalendarEventStatus.CANCELLED) continue;
            boolean canSee = canCallerSeeEventDetails(actor, e, user);
            busy.add(AvailabilityIntervalDto.builder()
                    .startTime(e.getStartTime())
                    .endTime(e.getEndTime())
                    .available(false)
                    .reason(canSee ? e.getTitle() : "Busy")
                    .build());
        }

        List<Interview> interviews = interviewRepository.findByApplicationUserIdAndStatusIn(user.getId(), ACTIVE_INTERVIEW_STATUSES);
        for (Interview i : interviews) {
            LocalDateTime iStart = i.getScheduledAt();
            if (iStart != null && !iStart.isBefore(start) && iStart.isBefore(end)) {
                LocalDateTime iEnd = iStart.plusMinutes(i.getDurationMinutes());
                busy.add(AvailabilityIntervalDto.builder()
                        .startTime(iStart)
                        .endTime(iEnd)
                        .available(false)
                        .reason("Scheduled Interview")
                        .build());
            }
        }

        List<AvailabilitySlot> userSlots = availabilitySlotRepository.findByUserId(user.getId());
        for (AvailabilitySlot s : userSlots) {
            if (s.getStatus() == AvailabilityStatus.BUSY && s.getStartTime() != null && s.getEndTime() != null) {
                if (s.getStartTime().isBefore(end) && s.getEndTime().isAfter(start)) {
                    busy.add(AvailabilityIntervalDto.builder()
                            .startTime(s.getStartTime())
                            .endTime(s.getEndTime())
                            .available(false)
                            .reason(s.getSource() == AvailabilitySource.INTERVIEW_RESERVED ? "Interview Reservation" : "Busy Slot")
                            .build());
                }
            }
        }

        return busy;
    }

    private List<AvailabilityIntervalDto> computeFreeSlots(
            WorkingHoursDto wh,
            List<UserAvailabilityExceptionDto> exceptions,
            List<AvailabilityIntervalDto> busyIntervals,
            LocalDate startDate,
            LocalDate endDate,
            int durationMinutes
    ) {
        List<AvailabilityIntervalDto> freeSlots = new ArrayList<>();
        ZoneId zone = ZoneId.of(wh.getTimezone());

        LocalDate cur = startDate;
        while (!cur.isAfter(endDate)) {
            final LocalDate date = cur;
            boolean isAllDayUnavail = exceptions.stream().anyMatch(e ->
                    e.getExceptionDate().equals(date) && Boolean.TRUE.equals(e.getIsAllDay()) && !Boolean.TRUE.equals(e.getIsAvailable())
            );

            if (!isAllDayUnavail) {
                DayOfWeek dow = date.getDayOfWeek();
                List<WorkingHoursPeriodDto> periods = wh.getPeriods().stream()
                        .filter(p -> p.getDayOfWeek() == dow && Boolean.TRUE.equals(p.getIsActive()))
                        .collect(Collectors.toList());

                for (WorkingHoursPeriodDto period : periods) {
                    LocalTime t = period.getStartTime();
                    while (!t.plusMinutes(durationMinutes).isAfter(period.getEndTime())) {
                        LocalDateTime slotStart = date.atTime(t);
                        LocalDateTime slotEnd = slotStart.plusMinutes(durationMinutes);

                        boolean isBusy = busyIntervals.stream().anyMatch(b ->
                                slotStart.isBefore(b.getEndTime()) && slotEnd.isAfter(b.getStartTime())
                        );

                        if (!isBusy) {
                            freeSlots.add(AvailabilityIntervalDto.builder()
                                    .startTime(slotStart)
                                    .endTime(slotEnd)
                                    .available(true)
                                    .reason("Available slot")
                                    .build());
                        }

                        t = t.plusMinutes(30);
                    }
                }
            }
            cur = cur.plusDays(1);
        }

        return freeSlots;
    }

    private List<AvailabilityIntervalDto> intersectIntervals(List<AvailabilityIntervalDto> a, List<AvailabilityIntervalDto> b) {
        List<AvailabilityIntervalDto> result = new ArrayList<>();
        for (AvailabilityIntervalDto slotA : a) {
            for (AvailabilityIntervalDto slotB : b) {
                if (slotA.getStartTime().isBefore(slotB.getEndTime()) && slotA.getEndTime().isAfter(slotB.getStartTime())) {
                    LocalDateTime start = slotA.getStartTime().isAfter(slotB.getStartTime()) ? slotA.getStartTime() : slotB.getStartTime();
                    LocalDateTime end = slotA.getEndTime().isBefore(slotB.getEndTime()) ? slotA.getEndTime() : slotB.getEndTime();
                    if (start.isBefore(end)) {
                        result.add(AvailabilityIntervalDto.builder()
                                .startTime(start)
                                .endTime(end)
                                .available(true)
                                .reason("Mutual availability")
                                .build());
                    }
                }
            }
        }
        return result;
    }

    // =========================================================================
    // Helper & Validation Methods
    // =========================================================================

    private WorkingHoursDto loadWorkingHoursDto(User user) {
        List<UserWorkingHours> list = workingHoursRepository.findByUserIdOrderByDayOfWeekAscStartTimeAsc(user.getId());
        String tz = user.getTimezone() != null && !user.getTimezone().isBlank() ? user.getTimezone() : "UTC";

        if (list.isEmpty()) {
            // Default Monday to Friday 09:00 - 17:00
            List<WorkingHoursPeriodDto> defaultPeriods = new ArrayList<>();
            for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
                defaultPeriods.add(WorkingHoursPeriodDto.builder()
                        .dayOfWeek(day)
                        .startTime(LocalTime.of(9, 0))
                        .endTime(LocalTime.of(17, 0))
                        .timezone(tz)
                        .isActive(true)
                        .bufferBeforeMinutes(0)
                        .bufferAfterMinutes(0)
                        .build());
            }
            return WorkingHoursDto.builder()
                    .userId(user.getId())
                    .userEmail(user.getEmail())
                    .userName(user.getName())
                    .timezone(tz)
                    .defaultBufferBeforeMinutes(0)
                    .defaultBufferAfterMinutes(0)
                    .periods(defaultPeriods)
                    .build();
        }

        int bufBefore = list.get(0).getBufferBeforeMinutes() != null ? list.get(0).getBufferBeforeMinutes() : 0;
        int bufAfter = list.get(0).getBufferAfterMinutes() != null ? list.get(0).getBufferAfterMinutes() : 0;
        String listTz = list.get(0).getTimezone() != null ? list.get(0).getTimezone() : tz;

        List<WorkingHoursPeriodDto> periods = list.stream().map(wh -> WorkingHoursPeriodDto.builder()
                .id(wh.getId())
                .dayOfWeek(wh.getDayOfWeek())
                .startTime(wh.getStartTime())
                .endTime(wh.getEndTime())
                .timezone(wh.getTimezone())
                .isActive(wh.isActive())
                .isOvernight(wh.isOvernight())
                .bufferBeforeMinutes(wh.getBufferBeforeMinutes())
                .bufferAfterMinutes(wh.getBufferAfterMinutes())
                .build()
        ).collect(Collectors.toList());

        return WorkingHoursDto.builder()
                .userId(user.getId())
                .userEmail(user.getEmail())
                .userName(user.getName())
                .timezone(listTz)
                .defaultBufferBeforeMinutes(bufBefore)
                .defaultBufferAfterMinutes(bufAfter)
                .periods(periods)
                .build();
    }

    private UserAvailabilityExceptionDto toExceptionDto(UserAvailabilityException ex) {
        return UserAvailabilityExceptionDto.builder()
                .id(ex.getId())
                .userId(ex.getUser().getId())
                .userEmail(ex.getUser().getEmail())
                .userName(ex.getUser().getName())
                .exceptionDate(ex.getExceptionDate())
                .startTime(ex.getStartTime())
                .endTime(ex.getEndTime())
                .isAvailable(ex.isAvailable())
                .isAllDay(ex.isAllDay())
                .reason(ex.getReason())
                .build();
    }

    private void validateWorkingPeriods(List<UpdateWorkingHoursRequest.PeriodRequest> periods) {
        Map<DayOfWeek, List<UpdateWorkingHoursRequest.PeriodRequest>> byDay = periods.stream()
                .collect(Collectors.groupingBy(UpdateWorkingHoursRequest.PeriodRequest::getDayOfWeek));

        for (Map.Entry<DayOfWeek, List<UpdateWorkingHoursRequest.PeriodRequest>> entry : byDay.entrySet()) {
            List<UpdateWorkingHoursRequest.PeriodRequest> dayPeriods = entry.getValue();
            // Validate start < end unless isOvernight is true
            for (UpdateWorkingHoursRequest.PeriodRequest p : dayPeriods) {
                boolean overnight = Boolean.TRUE.equals(p.getIsOvernight());
                if (!overnight && !p.getStartTime().isBefore(p.getEndTime())) {
                    throw new BadRequestException("Start time must be before end time for " + entry.getKey());
                }
                if (overnight && p.getStartTime().equals(p.getEndTime())) {
                    throw new BadRequestException("Start time and end time cannot be identical for overnight schedule on " + entry.getKey());
                }
            }

            // Validate non-overlapping on the same day for non-overnight periods
            List<UpdateWorkingHoursRequest.PeriodRequest> regularPeriods = dayPeriods.stream()
                    .filter(p -> !Boolean.TRUE.equals(p.getIsOvernight()))
                    .sorted(Comparator.comparing(UpdateWorkingHoursRequest.PeriodRequest::getStartTime))
                    .collect(Collectors.toList());

            for (int i = 0; i < regularPeriods.size() - 1; i++) {
                UpdateWorkingHoursRequest.PeriodRequest current = regularPeriods.get(i);
                UpdateWorkingHoursRequest.PeriodRequest next = regularPeriods.get(i + 1);
                if (current.getEndTime().isAfter(next.getStartTime())) {
                    throw new BadRequestException(String.format("Overlapping working periods on %s: %s - %s overlaps with %s - %s",
                            entry.getKey(), current.getStartTime(), current.getEndTime(), next.getStartTime(), next.getEndTime()));
                }
            }
        }
    }

    private User findUserByEmail(String email) {
        return userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private User resolveTargetUser(Long userId, User actor) {
        if (userId == null || userId.equals(actor.getId())) {
            return actor;
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private void validateUserAccess(User actor, User targetUser, String action) {
        if (actor.getId().equals(targetUser.getId())) {
            return;
        }
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        // Must be in the same company
        if (!isSameCompany(actor, targetUser)) {
            auditService.recordAuditEvent(actor.getEmail(), actor.getRole().name(), action, "USER", String.valueOf(targetUser.getId()), "DENIED", "HIGH", "Cross-tenant access attempted");
            throw new UnauthorizedException("You do not have permission to access another user's availability schedule across company boundaries");
        }

        // Only COMPANY_ADMIN, RECRUITER, or HIRING_MANAGER can manage other team members
        if (actor.getRole() != Role.COMPANY_ADMIN && actor.getRole() != Role.RECRUITER && actor.getRole() != Role.HIRING_MANAGER && actor.getRole() != Role.ADMIN) {
            auditService.recordAuditEvent(actor.getEmail(), actor.getRole().name(), action, "USER", String.valueOf(targetUser.getId()), "DENIED", "HIGH", "Insufficient privileges");
            throw new UnauthorizedException("You do not have permission to manage this user's availability schedule");
        }
    }

    private void validateTenantIsolation(User actor, User targetUser) {
        if (actor.getId().equals(targetUser.getId())) {
            return;
        }
        if (actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        Set<String> targetCompanies = getAssociatedCompanyNames(targetUser);
        Set<String> actorCompanies = getAssociatedCompanyNames(actor);

        if (!targetCompanies.isEmpty() && !actorCompanies.isEmpty()) {
            // Both belong to companies; must share at least one company
            boolean sharesCompany = targetCompanies.stream().anyMatch(actorCompanies::contains);
            if (!sharesCompany) {
                log.warn("Cross-tenant availability check denied: actor {} vs target {} from companies {}",
                        actor.getEmail(), targetUser.getEmail(), targetCompanies);
                throw new UnauthorizedException("Cannot check availability for users outside your organization");
            }
        } else if (!targetCompanies.isEmpty() && actorCompanies.isEmpty()) {
            // Target belongs to a company/tenant; actor is an external individual without company membership
            log.warn("Cross-tenant availability check denied: individual actor {} attempted to check company target {}",
                    actor.getEmail(), targetUser.getEmail());
            throw new UnauthorizedException("Cannot check availability for organization users");
        } else if (targetCompanies.isEmpty() && !actorCompanies.isEmpty()) {
            // Target is an individual candidate/user without company membership.
            // Authorized recruiters, hiring managers, interviewers, and company admins can check candidate availability for scheduling.
            boolean hasStaffRole = actor.getRole() == Role.RECRUITER
                    || actor.getRole() == Role.HIRING_MANAGER
                    || actor.getRole() == Role.INTERVIEWER
                    || actor.getRole() == Role.COMPANY_ADMIN
                    || actor.getRole() == Role.ADMIN
                    || actor.getRole() == Role.SUPER_ADMIN;

            if (!hasStaffRole) {
                List<CompanyMember> actorMembers = companyMemberRepository.findByUserId(actor.getId());
                hasStaffRole = actorMembers.stream().anyMatch(m ->
                        m.getStatus() == CompanyMemberStatus.ACTIVE &&
                        (m.getRole() == CompanyRole.RECRUITER ||
                         m.getRole() == CompanyRole.HIRING_MANAGER ||
                         m.getRole() == CompanyRole.INTERVIEWER ||
                         m.getRole() == CompanyRole.COMPANY_ADMIN ||
                         m.getRole() == CompanyRole.COMPANY_OWNER)
                );
            }

            if (!hasStaffRole) {
                log.warn("Unauthorized availability check on individual user {} by {}", targetUser.getEmail(), actor.getEmail());
                throw new UnauthorizedException("Cannot check availability for this user");
            }
        }
        // When both actorCompanies and targetCompanies are empty, neither belongs to a tenant; no cross-tenant violation.
    }

    private Set<String> getAssociatedCompanyNames(User user) {
        Set<String> names = new LinkedHashSet<>();
        if (user.getCompanyName() != null && !user.getCompanyName().isBlank()) {
            names.add(user.getCompanyName().trim().toLowerCase());
        }
        List<CompanyMember> members = companyMemberRepository.findByUserId(user.getId());
        for (CompanyMember m : members) {
            if (m.getCompany() != null && m.getCompany().getName() != null) {
                names.add(m.getCompany().getName().trim().toLowerCase());
            }
        }
        return names;
    }

    private boolean isSameCompany(User a, User b) {
        if (a.getId().equals(b.getId())) {
            return true;
        }
        Set<String> aCompanies = getAssociatedCompanyNames(a);
        Set<String> bCompanies = getAssociatedCompanyNames(b);
        if (aCompanies.isEmpty() || bCompanies.isEmpty()) {
            return false;
        }
        return bCompanies.stream().anyMatch(aCompanies::contains);
    }

    private boolean canCallerSeeEventDetails(User actor, CalendarEvent event, User participant) {
        if (actor.getId().equals(participant.getId())) return true;
        if (actor.getId().equals(event.getCreatedBy().getId())) return true;
        if (actor.getRole() == Role.SUPER_ADMIN) return true;

        if (event.getCalendar() != null && event.getCalendar().getScope() == CalendarScope.PERSONAL) {
            return false;
        }

        return isSameCompany(actor, participant);
    }

    private Set<User> resolveParticipants(List<Long> userIds, List<String> emails) {
        Set<User> set = new LinkedHashSet<>();
        if (userIds != null) {
            for (Long id : userIds) {
                userRepository.findById(id).ifPresent(set::add);
            }
        }
        if (emails != null) {
            for (String email : emails) {
                userRepository.findByEmail(email.toLowerCase().trim()).ifPresent(set::add);
            }
        }
        return set;
    }

    private ZoneId resolveUserZone(User user) {
        if (user.getTimezone() != null && !user.getTimezone().isBlank()) {
            try {
                return ZoneId.of(user.getTimezone().trim());
            } catch (Exception ignored) {}
        }
        return ZoneOffset.UTC;
    }

    private void validateZoneId(String tz) {
        try {
            ZoneId.of(tz);
        } catch (Exception e) {
            throw new BadRequestException("Invalid time zone identifier: '" + tz + "'");
        }
    }

    private Collection<Long> getAccessibleCalendarIdsForUser(User user) {
        List<Calendar> calendars = calendarRepository.findByOwnerUserId(user.getId());
        return calendars.stream().map(Calendar::getId).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailabilitySlotDto> getSlots(Long userId, LocalDateTime from, LocalDateTime to, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "VIEW_AVAILABILITY_SLOTS");

        List<AvailabilitySlot> slots;
        if (from != null && to != null) {
            slots = availabilitySlotRepository.findByUserIdAndStartTimeGreaterThanEqualAndEndTimeLessThanEqual(targetUser.getId(), from, to);
        } else {
            slots = availabilitySlotRepository.findByUserId(targetUser.getId());
        }
        return slots.stream().map(this::toSlotDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AvailabilitySlotDto createSlot(Long userId, CreateAvailabilitySlotRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        User targetUser = resolveTargetUser(userId, actor);
        validateUserAccess(actor, targetUser, "MANAGE_AVAILABILITY_SLOTS");

        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw new BadRequestException("Slot start time must be strictly before end time");
        }

        String tz = request.getTimezone() != null && !request.getTimezone().isBlank()
                ? request.getTimezone().trim()
                : (targetUser.getTimezone() != null ? targetUser.getTimezone() : "UTC");
        validateZoneId(tz);

        AvailabilitySlot slot = AvailabilitySlot.builder()
                .user(targetUser)
                .source(request.getSource() != null ? request.getSource() : AvailabilitySource.MANUAL_OVERRIDE)
                .status(request.getStatus() != null ? request.getStatus() : AvailabilityStatus.AVAILABLE)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .timezone(tz)
                .isRecurring(Boolean.TRUE.equals(request.getIsRecurring()))
                .recurrenceRule(request.getRecurrenceRule())
                .notes(request.getNotes())
                .build();

        AvailabilitySlot saved = availabilitySlotRepository.save(slot);
        return toSlotDto(saved);
    }

    @Override
    @Transactional
    public void deleteSlot(Long slotId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        AvailabilitySlot slot = availabilitySlotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("AvailabilitySlot", "id", slotId));
        validateUserAccess(actor, slot.getUser(), "MANAGE_AVAILABILITY_SLOTS");
        availabilitySlotRepository.delete(slot);
    }

    private void checkSlotConflicts(
            User participant,
            LocalDateTime reqStart,
            LocalDateTime reqEnd,
            Long excludeInterviewId,
            List<ConflictDetailDto> conflicts
    ) {
        List<AvailabilitySlot> overlapSlots = availabilitySlotRepository.findOverlappingSlots(participant.getId(), reqStart, reqEnd);
        String excludeRef = excludeInterviewId != null ? "INTERVIEW-" + excludeInterviewId : null;

        for (AvailabilitySlot s : overlapSlots) {
            if (s.getStatus() == AvailabilityStatus.BUSY) {
                if (excludeRef != null && excludeRef.equals(s.getExternalEventId())) {
                    continue;
                }
                conflicts.add(ConflictDetailDto.builder()
                        .category(ConflictCategory.EVENT_OVERLAP)
                        .userId(participant.getId())
                        .userEmail(participant.getEmail())
                        .userName(participant.getName())
                        .conflictingStartTime(s.getStartTime())
                        .conflictingEndTime(s.getEndTime())
                        .message(String.format("Participant %s has an existing reserved slot or busy commitment (%s - %s)",
                                participant.getName() != null ? participant.getName() : participant.getEmail(), s.getStartTime(), s.getEndTime()))
                        .build());
            }
        }
    }

    @Override
    @Transactional
    public InterviewSlotReservationDto reserveInterviewSlot(ReserveInterviewSlotRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);

        if (request.getStartTime() == null || request.getEndTime() == null) {
            throw new BadRequestException("Start time and end time are required");
        }
        if (!request.getStartTime().isBefore(request.getEndTime())) {
            throw new BadRequestException("Start time must be strictly before end time");
        }

        String tz = request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone().trim() : "UTC";
        validateZoneId(tz);

        List<Long> interviewerIds = request.getInterviewerUserIds();
        if (interviewerIds == null || interviewerIds.isEmpty()) {
            throw new BadRequestException("At least one interviewer user ID is required");
        }

        // Validate conflicts for all interviewers
        CheckConflictRequest conflictReq = CheckConflictRequest.builder()
                .participantUserIds(interviewerIds)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .timezone(tz)
                .bufferBeforeMinutes(request.getBufferBeforeMinutes() != null ? request.getBufferBeforeMinutes() : 0)
                .bufferAfterMinutes(request.getBufferAfterMinutes() != null ? request.getBufferAfterMinutes() : 0)
                .excludeInterviewId(request.getInterviewId())
                .build();

        validateNoConflicts(conflictReq, actorEmail);

        String reservationRef = request.getInterviewId() != null 
                ? "INTERVIEW-" + request.getInterviewId() 
                : "RESERVATION-" + UUID.randomUUID();

        List<Long> reservedSlotIds = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (Long interviewerId : interviewerIds) {
            User interviewer = userRepository.findById(interviewerId)
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", interviewerId));
            validateTenantIsolation(actor, interviewer);

            AvailabilitySlot slot = AvailabilitySlot.builder()
                    .user(interviewer)
                    .source(AvailabilitySource.INTERVIEW_RESERVED)
                    .status(AvailabilityStatus.BUSY)
                    .startTime(request.getStartTime())
                    .endTime(request.getEndTime())
                    .timezone(tz)
                    .externalEventId(reservationRef)
                    .notes(request.getTitle() != null ? request.getTitle() : "Interview Slot Reservation")
                    .build();

            AvailabilitySlot saved = availabilitySlotRepository.save(slot);
            reservedSlotIds.add(saved.getId());

            auditService.recordAuditEvent(
                    actor.getEmail(),
                    actor.getRole().name(),
                    "INTERVIEW_SLOT_RESERVED",
                    "AVAILABILITY_SLOT",
                    String.valueOf(saved.getId()),
                    "ALLOWED",
                    "LOW",
                    "Reserved interview slot for " + interviewer.getEmail() + " (" + request.getStartTime() + " - " + request.getEndTime() + ")"
            );
        }

        return InterviewSlotReservationDto.builder()
                .interviewId(request.getInterviewId())
                .reservedSlotIds(reservedSlotIds)
                .interviewerUserIds(interviewerIds)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .timezone(tz)
                .reservationStatus("CONFIRMED")
                .notes(request.getTitle())
                .reservedAt(now)
                .build();
    }

    @Override
    @Transactional
    public void releaseInterviewSlot(Long interviewId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        String reservationRef = "INTERVIEW-" + interviewId;
        List<AvailabilitySlot> slots = availabilitySlotRepository.findByExternalEventId(reservationRef);
        for (AvailabilitySlot s : slots) {
            validateTenantIsolation(actor, s.getUser());
            availabilitySlotRepository.delete(s);
            auditService.recordAuditEvent(
                    actor.getEmail(),
                    actor.getRole().name(),
                    "INTERVIEW_SLOT_RELEASED",
                    "AVAILABILITY_SLOT",
                    String.valueOf(s.getId()),
                    "ALLOWED",
                    "LOW",
                    "Released interview slot reservation for " + s.getUser().getEmail() + " interview ID " + interviewId
            );
        }
    }

    private AvailabilitySlotDto toSlotDto(AvailabilitySlot slot) {
        return AvailabilitySlotDto.builder()
                .id(slot.getId())
                .userId(slot.getUser().getId())
                .userEmail(slot.getUser().getEmail())
                .userName(slot.getUser().getName())
                .source(slot.getSource())
                .status(slot.getStatus())
                .startTime(slot.getStartTime())
                .endTime(slot.getEndTime())
                .timezone(slot.getTimezone())
                .isRecurring(slot.isRecurring())
                .recurrenceRule(slot.getRecurrenceRule())
                .externalEventId(slot.getExternalEventId())
                .provider(slot.getProvider())
                .notes(slot.getNotes())
                .version(slot.getVersion())
                .createdAt(slot.getCreatedAt())
                .build();
    }
}
