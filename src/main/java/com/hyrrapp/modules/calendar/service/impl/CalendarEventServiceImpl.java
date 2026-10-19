package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.CalendarScheduleConflictException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarAccessLevel;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.entity.MonthlyPatternType;
import com.hyrrapp.modules.calendar.entity.HolidayPolicy;
import com.hyrrapp.modules.calendar.entity.RecurrencePattern;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import com.hyrrapp.modules.calendar.dto.CheckConflictRequest;
import com.hyrrapp.modules.calendar.dto.RescheduleCalendarEventRequest;
import com.hyrrapp.modules.calendar.dto.CalendarEventRescheduleHistoryDto;
import com.hyrrapp.modules.calendar.dto.RecordAttendanceRequest;
import com.hyrrapp.modules.calendar.dto.BatchRecordAttendanceRequest;
import com.hyrrapp.modules.calendar.dto.ParticipantAttendanceRecordDto;
import com.hyrrapp.modules.calendar.dto.EventAttendanceDto;
import com.hyrrapp.modules.calendar.dto.EventAttendanceHistoryDto;
import com.hyrrapp.modules.calendar.entity.AttendanceStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventRescheduleHistory;
import com.hyrrapp.modules.calendar.entity.EventAttendance;
import com.hyrrapp.modules.calendar.entity.EventAttendanceHistory;
import com.hyrrapp.modules.calendar.repository.CalendarEventRescheduleHistoryRepository;
import com.hyrrapp.modules.calendar.repository.EventAttendanceRepository;
import com.hyrrapp.modules.calendar.repository.EventAttendanceHistoryRepository;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class CalendarEventServiceImpl implements CalendarEventService {

    private final CalendarRepository calendarRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final InterviewRepository interviewRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final CalendarAuthorizationService authorizationService;
    private final CalendarSecurityAuditService auditService;
    private final CalendarAvailabilityService availabilityService;
    private final CalendarEventRescheduleHistoryRepository rescheduleHistoryRepository;
    private final EventAttendanceRepository eventAttendanceRepository;
    private final EventAttendanceHistoryRepository eventAttendanceHistoryRepository;
    private final InterviewStatusHistoryRepository interviewStatusHistoryRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarIntegrationService calendarIntegrationService;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarNotificationService calendarNotificationService;
    private final com.hyrrapp.modules.calendar.repository.CalendarReminderRepository calendarReminderRepository;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarMeetingService calendarMeetingService;
    @org.springframework.context.annotation.Lazy
    private final com.hyrrapp.modules.calendar.service.CalendarRecurrenceService calendarRecurrenceService;

    @Override
    public PageResponse<CalendarEventDto> listEvents(
            Long calendarId,
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable,
            String userEmail
    ) {
        User user = findUserByEmail(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar", "id", calendarId));

        authorizationService.enforceViewCalendar(calendar, user);

        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("Filter end time cannot be before start time");
        }

        Pageable effectivePageable = ensureSort(pageable);
        Page<CalendarEvent> page = calendarEventRepository.findEventsFiltered(
                calendarId, start, end, type, status, effectivePageable
        );

        return PageResponse.of(page, e -> toDtoWithAccessMasking(e, user));
    }

    @Override
    public List<CalendarEventDto> listEvents(Long calendarId, LocalDateTime start, LocalDateTime end, String userEmail) {
        User user = findUserByEmail(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar", "id", calendarId));

        authorizationService.enforceViewCalendar(calendar, user);

        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("Filter end time cannot be before start time");
        }

        List<CalendarEvent> events;
        if (start != null && end != null) {
            events = calendarEventRepository.findEventsInRange(calendarId, start, end);
        } else {
            events = calendarEventRepository.findByCalendarId(calendarId);
        }

        return events.stream()
                .map(e -> toDtoWithAccessMasking(e, user))
                .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEventDto> listUnifiedEvents(LocalDateTime start, LocalDateTime end, String userEmail) {
        User user = findUserByEmail(userEmail);

        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("Filter end time cannot be before start time");
        }

        List<Long> calendarIds = getAccessibleCalendarIds(user);
        if (calendarIds.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDateTime searchStart = start != null ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime searchEnd = end != null ? end : LocalDateTime.now().plusDays(90);

        List<CalendarEvent> events = calendarEventRepository.findEventsInRangeForCalendars(
                calendarIds, searchStart, searchEnd
        );

        return events.stream()
                .map(e -> toDtoWithAccessMasking(e, user))
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<CalendarEventDto> listUnifiedEvents(
            LocalDateTime start,
            LocalDateTime end,
            CalendarEventType type,
            CalendarEventStatus status,
            Pageable pageable,
            String userEmail
    ) {
        User user = findUserByEmail(userEmail);

        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("Filter end time cannot be before start time");
        }

        List<Long> calendarIds = getAccessibleCalendarIds(user);
        if (calendarIds.isEmpty()) {
            return PageResponse.of(Page.empty(pageable));
        }

        Pageable effectivePageable = ensureSort(pageable);
        Page<CalendarEvent> page = calendarEventRepository.findEventsFilteredForCalendars(
                calendarIds, start, end, type, status, effectivePageable
        );

        return PageResponse.of(page, e -> toDtoWithAccessMasking(e, user));
    }

    @Override
    public CalendarEventDto getEvent(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        return toDtoWithAccessMasking(event, user);
    }

    @Override
    @Transactional
    public CalendarEventDto createEvent(Long calendarId, CreateCalendarEventRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            String trimmedKey = request.getIdempotencyKey().trim();
            Optional<CalendarEvent> existing = calendarEventRepository.findByIdempotencyKey(trimmedKey);
            if (existing.isPresent()) {
                log.info("Idempotent request detected for key {}. Returning existing event ID {}.", trimmedKey, existing.get().getId());
                return toDtoWithAccessMasking(existing.get(), user);
            }
        }

        Calendar calendar = calendarRepository.findByIdForUpdate(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar", "id", calendarId));

        authorizationService.enforceCreateEvent(calendar, user);

        validateEventTimes(request.getStartTime(), request.getEndTime(), request.getIsAllDay());
        validateTimezone(request.getTimezone());

        if (Duration.between(request.getStartTime(), request.getEndTime()).toDays() > 30) {
            throw new BadRequestException("Event duration cannot exceed 30 days");
        }

        boolean isRecurring = request.getRecurrencePattern() != null && request.getRecurrencePattern() != RecurrencePattern.NONE;
        int interval = (request.getRecurrenceInterval() != null && request.getRecurrenceInterval() > 0)
                ? request.getRecurrenceInterval()
                : 1;

        if (isRecurring) {
            validateRecurrence(request.getRecurrencePattern(), interval, request.getStartTime(), request.getRecurrenceEndDate(), request.getRecurrenceCount());
        }

        JobApplication candidateApp = null;
        Interview interview = null;
        if (request.getInterviewId() != null) {
            interview = interviewRepository.findById(request.getInterviewId())
                    .orElseThrow(() -> new ResourceNotFoundException("Interview", "id", request.getInterviewId()));
        } else if (request.getApplicationId() != null && (request.getEventType() == CalendarEventType.INTERVIEW || request.getEventType() == CalendarEventType.SCREENING)) {
            candidateApp = jobApplicationRepository.findById(request.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", request.getApplicationId()));

            // Company isolation check if calendar is organization-scoped
            if (calendar.getCompany() != null && candidateApp.getCompanyName() != null && !candidateApp.getCompanyName().equalsIgnoreCase(calendar.getCompany().getName())) {
                throw new BadRequestException("Job application does not belong to the calendar organization");
            }
        }

        // Module 15: Deterministic calendar double-booking overlap prevention
        if (!Boolean.TRUE.equals(request.getIsAllDay())) {
            long overlaps = calendarEventRepository.countOverlappingEvents(calendarId, request.getStartTime(), request.getEndTime(), null);
            if (overlaps > 0) {
                log.warn("Direct calendar overlap detected on calendar ID {} between {} and {}: count={}",
                        calendarId, request.getStartTime(), request.getEndTime(), overlaps);
                throw new CalendarScheduleConflictException(
                        String.format("Scheduling conflict: Calendar already has %d overlapping event(s) in this time range", overlaps),
                        null
                );
            }
        }

        // Module 09: Validate participant availability and scheduling conflicts BEFORE creating or saving interview/event
        if (!Boolean.TRUE.equals(request.getIsAllDay())) {
            List<Long> conflictUserIds = new ArrayList<>();
            List<String> conflictEmails = new ArrayList<>();
            conflictUserIds.add(user.getId());
            if (calendar.getOwnerUser() != null) {
                conflictUserIds.add(calendar.getOwnerUser().getId());
            }
            if (request.getParticipants() != null) {
                for (CalendarParticipantRequest pReq : request.getParticipants()) {
                    if (pReq.getUserId() != null) conflictUserIds.add(pReq.getUserId());
                    if (pReq.getEmail() != null) conflictEmails.add(pReq.getEmail());
                }
            }
            if (interview != null && interview.getApplication() != null && interview.getApplication().getUser() != null) {
                conflictUserIds.add(interview.getApplication().getUser().getId());
            } else if (candidateApp != null && candidateApp.getUser() != null) {
                conflictUserIds.add(candidateApp.getUser().getId());
            }

            CheckConflictRequest conflictCheckReq = CheckConflictRequest.builder()
                    .startTime(request.getStartTime())
                    .endTime(request.getEndTime())
                    .timezone(request.getTimezone() != null ? request.getTimezone() : calendar.getTimezone())
                    .participantUserIds(conflictUserIds)
                    .participantEmails(conflictEmails)
                    .excludeInterviewId(request.getInterviewId())
                    .suggestAlternatives(true)
                    .build();

            availabilityService.validateNoConflicts(conflictCheckReq, userEmail);
        }

        // Module 13: Resolve and validate meeting configuration
        com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode = request.getMeetingMode();
        com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider = request.getMeetingProvider();
        com.hyrrapp.modules.calendar.entity.MeetingStatus meetingStatus = com.hyrrapp.modules.calendar.entity.MeetingStatus.CONFIRMED;
        String location = request.getLocation();
        String meetingLink = request.getMeetingLink();
        String conferenceId = request.getConferenceId();
        String dialInNumber = request.getDialInNumber();
        String dialInPin = request.getDialInPin();
        String meetingInstructions = request.getMeetingInstructions();

        if (Boolean.TRUE.equals(request.getGenerateMeetingLink()) ||
            (meetingMode == com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO &&
             (meetingProvider == com.hyrrapp.modules.calendar.entity.MeetingProvider.GOOGLE_MEET || meetingProvider == com.hyrrapp.modules.calendar.entity.MeetingProvider.MICROSOFT_TEAMS))) {
            com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest genReq = com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest.builder()
                    .meetingMode(meetingMode != null ? meetingMode : com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO)
                    .meetingProvider(meetingProvider != null ? meetingProvider : com.hyrrapp.modules.calendar.entity.MeetingProvider.GOOGLE_MEET)
                    .title(request.getTitle())
                    .startTime(request.getStartTime())
                    .endTime(request.getEndTime())
                    .timezone(request.getTimezone())
                    .location(location)
                    .manualMeetingLink(meetingLink)
                    .dialInNumber(dialInNumber)
                    .dialInPin(dialInPin)
                    .meetingInstructions(meetingInstructions)
                    .build();
            com.hyrrapp.modules.calendar.dto.MeetingDetailsDto genDetails = calendarMeetingService.generateMeeting(genReq, userEmail);
            meetingMode = genDetails.getMeetingMode();
            meetingProvider = genDetails.getMeetingProvider();
            meetingStatus = genDetails.getMeetingStatus();
            meetingLink = genDetails.getJoinUrl();
            location = genDetails.getLocation();
            conferenceId = genDetails.getConferenceId();
            dialInNumber = genDetails.getDialInNumber();
            dialInPin = genDetails.getDialInPin();
            meetingInstructions = genDetails.getMeetingInstructions();
        } else if (meetingLink != null && !meetingLink.isBlank()) {
            meetingLink = com.hyrrapp.modules.calendar.util.MeetingUrlValidator.validateAndNormalize(meetingLink);
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.util.MeetingUrlValidator.detectProvider(meetingLink);
        } else if (location != null && !location.isBlank()) {
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.IN_PERSON;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.entity.MeetingProvider.NONE;
        } else if (dialInNumber != null && !dialInNumber.isBlank()) {
            if (meetingMode == null) meetingMode = com.hyrrapp.modules.calendar.entity.MeetingMode.PHONE;
            if (meetingProvider == null) meetingProvider = com.hyrrapp.modules.calendar.entity.MeetingProvider.NONE;
        }

        if (interview == null && candidateApp != null) {
            long durationMinutes = Duration.between(request.getStartTime(), request.getEndTime()).toMinutes();
            if (durationMinutes <= 0) durationMinutes = 60;

            InterviewRound round = (request.getEventType() == CalendarEventType.SCREENING) ? InterviewRound.HR : InterviewRound.TECHNICAL;
            InterviewType type = (meetingLink != null && !meetingLink.isBlank()) ? InterviewType.VIDEO : InterviewType.ONSITE;

            Interview newInterview = Interview.builder()
                    .application(candidateApp)
                    .round(round)
                    .interviewType(type)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(request.getStartTime())
                    .durationMinutes((int) durationMinutes)
                    .location(location)
                    .meetingLink(meetingLink)
                    .meetingMode(meetingMode)
                    .meetingProvider(meetingProvider)
                    .meetingStatus(meetingStatus)
                    .conferenceId(conferenceId)
                    .dialInNumber(dialInNumber)
                    .dialInPin(dialInPin)
                    .meetingInstructions(meetingInstructions)
                    .interviewerName(user.getName())
                    .interviewerEmail(user.getEmail())
                    .interviewer(user)
                    .interviewTitle(request.getTitle())
                    .description(request.getDescription())
                    .notes("Scheduled via Shared Calendar")
                    .build();

            interview = interviewRepository.save(newInterview);
            log.info("Created authoritative interview ID {} from calendar event creation", interview.getId());
        }

        CalendarEvent event = CalendarEvent.builder()
                .calendar(calendar)
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .eventType(request.getEventType() != null ? request.getEventType() : CalendarEventType.MEETING)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .isAllDay(Boolean.TRUE.equals(request.getIsAllDay()))
                .timezone(request.getTimezone() != null ? request.getTimezone() : calendar.getTimezone())
                .status(request.getStatus() != null ? request.getStatus() : CalendarEventStatus.SCHEDULED)
                .createdBy(user)
                .interview(interview)
                .location(location)
                .meetingLink(meetingLink)
                .meetingMode(meetingMode)
                .meetingProvider(meetingProvider)
                .meetingStatus(meetingStatus)
                .conferenceId(conferenceId)
                .dialInNumber(dialInNumber)
                .dialInPin(dialInPin)
                .meetingInstructions(meetingInstructions)
                .color(request.getColor() != null ? request.getColor() : calendar.getColor())
                .recurrencePattern(request.getRecurrencePattern() != null ? request.getRecurrencePattern() : RecurrencePattern.NONE)
                .recurrenceInterval(interval)
                .recurrenceEndDate(request.getRecurrenceEndDate())
                .recurrenceCount(request.getRecurrenceCount())
                .recurrenceDaysOfWeek(request.getRecurrenceDaysOfWeek())
                .monthlyPatternType(request.getMonthlyPatternType() != null ? request.getMonthlyPatternType() : MonthlyPatternType.DAY_OF_MONTH)
                .monthlyOrdinal(request.getMonthlyOrdinal())
                .monthlyDayOfWeek(request.getMonthlyDayOfWeek())
                .holidayPolicy(request.getHolidayPolicy() != null ? request.getHolidayPolicy() : HolidayPolicy.SKIP_OCCURRENCE)
                .seriesId(isRecurring ? (request.getSeriesId() != null ? request.getSeriesId() : "ser-" + java.util.UUID.randomUUID()) : null)
                .parentEventId(null)
                .isRecurring(isRecurring)
                .idempotencyKey(request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank() ? request.getIdempotencyKey().trim() : null)
                .build();

        CalendarEvent saved = calendarEventRepository.save(event);

        if (request.getParticipants() != null && !request.getParticipants().isEmpty()) {
            for (CalendarParticipantRequest pReq : request.getParticipants()) {
                if (pReq.getEmail() == null && pReq.getUserId() == null) {
                    continue;
                }
                User participantUser = null;
                if (pReq.getUserId() != null) {
                    participantUser = userRepository.findById(pReq.getUserId()).orElse(null);
                } else if (pReq.getEmail() != null) {
                    participantUser = userRepository.findByEmail(pReq.getEmail().toLowerCase()).orElse(null);
                }

                String email = pReq.getEmail() != null ? pReq.getEmail() : (participantUser != null ? participantUser.getEmail() : null);
                String name = pReq.getName() != null ? pReq.getName() : (participantUser != null ? participantUser.getName() : email);

                CalendarParticipant participant = CalendarParticipant.builder()
                        .event(saved)
                        .user(participantUser)
                        .email(email)
                        .name(name)
                        .role(pReq.getRole() != null ? pReq.getRole() : CalendarParticipantRole.ATTENDEE)
                        .status(CalendarParticipantStatus.NEEDS_ACTION)
                        .invitedAt(LocalDateTime.now())
                        .build();

                saved.getParticipants().add(participant);
            }
            saved = calendarEventRepository.save(saved);
        }

        // Auto-add Candidate as participant if linked to interview and not already present
        if (interview != null && interview.getApplication() != null && interview.getApplication().getUser() != null) {
            User candUser = interview.getApplication().getUser();
            boolean hasCand = saved.getParticipants().stream().anyMatch(p ->
                    (p.getUser() != null && candUser.getId().equals(p.getUser().getId())) ||
                    (candUser.getEmail() != null && candUser.getEmail().equalsIgnoreCase(p.getEmail()))
            );
            if (!hasCand) {
                CalendarParticipant candPart = CalendarParticipant.builder()
                        .event(saved)
                        .user(candUser)
                        .email(candUser.getEmail())
                        .name(candUser.getName() != null ? candUser.getName() : candUser.getEmail())
                        .role(CalendarParticipantRole.ATTENDEE)
                        .status(CalendarParticipantStatus.NEEDS_ACTION)
                        .invitedAt(LocalDateTime.now())
                        .build();
                saved.getParticipants().add(candPart);
                saved = calendarEventRepository.save(saved);
            }
        }

        // Enterprise-grade bounded recurrence occurrence generation
        if (isRecurring) {
            List<com.hyrrapp.modules.calendar.service.CalendarRecurrenceService.CalculatedOccurrence> calculated =
                    calendarRecurrenceService.calculateOccurrences(saved, calendar.getCompany());

            for (com.hyrrapp.modules.calendar.service.CalendarRecurrenceService.CalculatedOccurrence occ : calculated) {
                CalendarEvent occurrence = CalendarEvent.builder()
                        .calendar(calendar)
                        .title(request.getTitle().trim())
                        .description(request.getDescription())
                        .eventType(saved.getEventType())
                        .startTime(occ.startTime())
                        .endTime(occ.endTime())
                        .isAllDay(saved.isAllDay())
                        .timezone(saved.getTimezone())
                        .status(CalendarEventStatus.SCHEDULED)
                        .createdBy(user)
                        .interview(interview)
                        .location(request.getLocation())
                        .meetingLink(request.getMeetingLink())
                        .meetingMode(saved.getMeetingMode())
                        .meetingProvider(saved.getMeetingProvider())
                        .meetingStatus(saved.getMeetingStatus())
                        .color(saved.getColor())
                        .recurrencePattern(saved.getRecurrencePattern())
                        .recurrenceInterval(saved.getRecurrenceInterval())
                        .recurrenceEndDate(saved.getRecurrenceEndDate())
                        .recurrenceCount(saved.getRecurrenceCount())
                        .recurrenceDaysOfWeek(saved.getRecurrenceDaysOfWeek())
                        .monthlyPatternType(saved.getMonthlyPatternType())
                        .monthlyOrdinal(saved.getMonthlyOrdinal())
                        .monthlyDayOfWeek(saved.getMonthlyDayOfWeek())
                        .holidayPolicy(saved.getHolidayPolicy())
                        .isException(occ.isHolidayAdjusted())
                        .originalStartTime(occ.originalDate() != null ? occ.originalDate().atTime(saved.getStartTime().toLocalTime()) : null)
                        .seriesId(saved.getSeriesId())
                        .parentEventId(saved.getId())
                        .isRecurring(true)
                        .build();

                if (saved.getParticipants() != null && !saved.getParticipants().isEmpty()) {
                    for (CalendarParticipant p : saved.getParticipants()) {
                        CalendarParticipant childPart = CalendarParticipant.builder()
                                .event(occurrence)
                                .user(p.getUser())
                                .email(p.getEmail())
                                .name(p.getName())
                                .role(p.getRole())
                                .status(CalendarParticipantStatus.NEEDS_ACTION)
                                .invitedAt(LocalDateTime.now())
                                .build();
                        occurrence.getParticipants().add(childPart);
                    }
                }
                CalendarEvent savedChild = calendarEventRepository.save(occurrence);
                if (calendarNotificationService != null) {
                    try {
                        calendarNotificationService.scheduleDefaultReminders(savedChild);
                    } catch (Exception ex) {
                        log.warn("Failed to schedule reminders for occurrence ID {}: {}", savedChild.getId(), ex.getMessage());
                    }
                }
            }
        }

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_CREATED", "CALENDAR_EVENT", String.valueOf(saved.getId()), "ALLOWED", "LOW", "Created event " + saved.getTitle() + (isRecurring ? " (recurring)" : ""));
        log.info("Created calendar event ID {} on calendar ID {} by user {}", saved.getId(), calendar.getId(), userEmail);

        if (calendarNotificationService != null) {
            try {
                calendarNotificationService.notifyEventCreated(saved);
                calendarNotificationService.scheduleDefaultReminders(saved);
            } catch (Exception ex) {
                log.warn("Failed to dispatch notifications/reminders for event ID {}: {}", saved.getId(), ex.getMessage());
            }
        }

        publishCalendarDomainEvent(saved, com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_CREATED, user, null);

        return toDtoWithAccessMasking(saved, user);
    }

    @Override
    @Transactional
    public CalendarEventDto updateEvent(Long eventId, UpdateCalendarEventRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        // Optimistic locking concurrency check
        if (request.getVersion() != null && !request.getVersion().equals(event.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(CalendarEvent.class, eventId);
        }

        LocalDateTime newStart = request.getStartTime() != null ? request.getStartTime() : event.getStartTime();
        LocalDateTime newEnd = request.getEndTime() != null ? request.getEndTime() : event.getEndTime();
        Boolean allDay = request.getIsAllDay() != null ? request.getIsAllDay() : event.isAllDay();

        validateEventTimes(newStart, newEnd, allDay);

        // Module 09: Validate scheduling conflicts on update (excluding self)
        if (!Boolean.TRUE.equals(allDay) && (request.getStartTime() != null || request.getEndTime() != null)) {
            List<Long> conflictUserIds = new ArrayList<>();
            List<String> conflictEmails = new ArrayList<>();
            conflictUserIds.add(user.getId());
            if (event.getCalendar() != null && event.getCalendar().getOwnerUser() != null) {
                conflictUserIds.add(event.getCalendar().getOwnerUser().getId());
            }
            if (event.getParticipants() != null) {
                for (CalendarParticipant p : event.getParticipants()) {
                    if (p.getUser() != null) conflictUserIds.add(p.getUser().getId());
                    if (p.getEmail() != null) conflictEmails.add(p.getEmail());
                }
            }

            CheckConflictRequest conflictCheckReq = CheckConflictRequest.builder()
                    .startTime(newStart)
                    .endTime(newEnd)
                    .timezone(event.getTimezone())
                    .participantUserIds(conflictUserIds)
                    .participantEmails(conflictEmails)
                    .excludeEventId(event.getId())
                    .excludeInterviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                    .suggestAlternatives(true)
                    .build();

            availabilityService.validateNoConflicts(conflictCheckReq, userEmail);
        }

        boolean allEventsScope = request.getEditScope() != null
                && "ALL_EVENTS".equalsIgnoreCase(request.getEditScope())
                && (event.isRecurring() || event.getParentEventId() != null);

        if (allEventsScope) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventId(rootId);
            List<CalendarEvent> allInSeries = new java.util.ArrayList<>();
            allInSeries.add(master);
            allInSeries.addAll(children);

            Duration timeShift = Duration.between(event.getStartTime(), newStart);
            Duration newDuration = Duration.between(newStart, newEnd);

            for (CalendarEvent item : allInSeries) {
                if (request.getTitle() != null && !request.getTitle().isBlank()) {
                    item.setTitle(request.getTitle().trim());
                }
                if (request.getDescription() != null) {
                    item.setDescription(request.getDescription());
                }
                if (request.getEventType() != null) {
                    item.setEventType(request.getEventType());
                }
                if (request.getStatus() != null) {
                    item.setStatus(request.getStatus());
                }
                if (request.getLocation() != null) {
                    item.setLocation(request.getLocation());
                }
                if (request.getMeetingLink() != null) {
                    item.setMeetingLink(request.getMeetingLink());
                }
                if (request.getColor() != null) {
                    item.setColor(request.getColor());
                }
                if (request.getTimezone() != null) {
                    validateTimezone(request.getTimezone());
                    item.setTimezone(request.getTimezone());
                }
                if (request.getCancellationReason() != null) {
                    item.setCancellationReason(request.getCancellationReason());
                }
                item.setAllDay(Boolean.TRUE.equals(allDay));

                LocalDateTime shiftedStart = item.getStartTime().plus(timeShift);
                LocalDateTime shiftedEnd = shiftedStart.plus(newDuration);
                item.setStartTime(shiftedStart);
                item.setEndTime(shiftedEnd);

                calendarEventRepository.save(item);
            }

            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "SERIES_UPDATED", "CALENDAR_EVENT", String.valueOf(rootId), "ALLOWED", "LOW", "Updated recurring series for root " + rootId);
            log.info("Updated recurring series root ID {} by user {}", rootId, userEmail);
            return toDtoWithAccessMasking(event, user);
        }

        boolean followingScope = request.getEditScope() != null
                && ("THIS_AND_FOLLOWING".equalsIgnoreCase(request.getEditScope())
                    || "FOLLOWING_EVENTS".equalsIgnoreCase(request.getEditScope()))
                && (event.isRecurring() || event.getParentEventId() != null);

        if (followingScope) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventIdOrderByStartTimeAsc(rootId);

            LocalDateTime splitThreshold = event.getStartTime();
            Duration timeShift = Duration.between(event.getStartTime(), newStart);
            Duration newDuration = Duration.between(newStart, newEnd);
            String newSeriesId = "ser-" + java.util.UUID.randomUUID();

            event.setParentEventId(null);
            event.setRecurring(true);
            event.setSeriesId(newSeriesId);
            event.setStartTime(newStart);
            event.setEndTime(newEnd);
            event.setAllDay(Boolean.TRUE.equals(allDay));
            if (request.getTitle() != null && !request.getTitle().isBlank()) event.setTitle(request.getTitle().trim());
            if (request.getDescription() != null) event.setDescription(request.getDescription());
            if (request.getEventType() != null) event.setEventType(request.getEventType());
            if (request.getStatus() != null) event.setStatus(request.getStatus());
            if (request.getLocation() != null) event.setLocation(request.getLocation().trim());
            if (request.getMeetingLink() != null) event.setMeetingLink(request.getMeetingLink());
            if (request.getColor() != null) event.setColor(request.getColor());
            if (request.getTimezone() != null) {
                validateTimezone(request.getTimezone());
                event.setTimezone(request.getTimezone());
            }
            CalendarEvent savedNewRoot = calendarEventRepository.save(event);

            for (CalendarEvent child : children) {
                if (child.getId().equals(event.getId())) continue;
                if (!child.getStartTime().isBefore(splitThreshold)) {
                    child.setParentEventId(savedNewRoot.getId());
                    child.setSeriesId(newSeriesId);
                    LocalDateTime shiftedStart = child.getStartTime().plus(timeShift);
                    LocalDateTime shiftedEnd = shiftedStart.plus(newDuration);
                    child.setStartTime(shiftedStart);
                    child.setEndTime(shiftedEnd);
                    child.setAllDay(Boolean.TRUE.equals(allDay));
                    if (request.getTitle() != null && !request.getTitle().isBlank()) child.setTitle(request.getTitle().trim());
                    if (request.getDescription() != null) child.setDescription(request.getDescription());
                    if (request.getEventType() != null) child.setEventType(request.getEventType());
                    if (request.getStatus() != null) child.setStatus(request.getStatus());
                    if (request.getLocation() != null) child.setLocation(request.getLocation().trim());
                    if (request.getMeetingLink() != null) child.setMeetingLink(request.getMeetingLink());
                    if (request.getColor() != null) child.setColor(request.getColor());
                    if (request.getTimezone() != null) child.setTimezone(request.getTimezone());
                    calendarEventRepository.save(child);
                }
            }

            if (master.getId().equals(rootId) && !master.getId().equals(event.getId())) {
                master.setRecurrenceEndDate(splitThreshold.minusSeconds(1));
                calendarEventRepository.save(master);
            }

            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "SERIES_SPLIT_AND_UPDATED", "CALENDAR_EVENT",
                    String.valueOf(savedNewRoot.getId()), "ALLOWED", "LOW", "Split and updated series from occurrence " + savedNewRoot.getId());
            log.info("Split and updated series from occurrence ID {} by user {}", savedNewRoot.getId(), userEmail);
            return toDtoWithAccessMasking(savedNewRoot, user);
        }

        // Single event update ("THIS_EVENT")
        if (event.isRecurring() || event.getParentEventId() != null) {
            event.setException(true);
            if (event.getOriginalStartTime() == null) {
                event.setOriginalStartTime(event.getStartTime());
            }
        }
        if (request.getTimezone() != null) {
            validateTimezone(request.getTimezone());
            event.setTimezone(request.getTimezone());
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            event.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            event.setDescription(request.getDescription());
        }
        if (request.getEventType() != null) {
            event.setEventType(request.getEventType());
        }
        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
        }
        if (Boolean.TRUE.equals(request.getRegenerateMeetingLink())) {
            com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest genReq = com.hyrrapp.modules.calendar.dto.GenerateMeetingRequest.builder()
                    .meetingMode(request.getMeetingMode() != null ? request.getMeetingMode() : (event.getMeetingMode() != null ? event.getMeetingMode() : com.hyrrapp.modules.calendar.entity.MeetingMode.VIDEO))
                    .meetingProvider(request.getMeetingProvider() != null ? request.getMeetingProvider() : event.getMeetingProvider())
                    .title(request.getTitle() != null ? request.getTitle() : event.getTitle())
                    .startTime(newStart)
                    .endTime(newEnd)
                    .timezone(event.getTimezone())
                    .location(request.getLocation() != null ? request.getLocation() : event.getLocation())
                    .meetingInstructions(request.getMeetingInstructions() != null ? request.getMeetingInstructions() : event.getMeetingInstructions())
                    .build();
            com.hyrrapp.modules.calendar.dto.MeetingDetailsDto genDetails = calendarMeetingService.generateMeeting(genReq, userEmail);
            event.setMeetingMode(genDetails.getMeetingMode());
            event.setMeetingProvider(genDetails.getMeetingProvider());
            event.setMeetingStatus(genDetails.getMeetingStatus());
            event.setMeetingLink(genDetails.getJoinUrl());
            event.setLocation(genDetails.getLocation());
            event.setConferenceId(genDetails.getConferenceId());
            event.setDialInNumber(genDetails.getDialInNumber());
            event.setDialInPin(genDetails.getDialInPin());
            event.setMeetingInstructions(genDetails.getMeetingInstructions());
        } else {
            if (request.getMeetingMode() != null) event.setMeetingMode(request.getMeetingMode());
            if (request.getMeetingProvider() != null) event.setMeetingProvider(request.getMeetingProvider());
            if (request.getConferenceId() != null) event.setConferenceId(request.getConferenceId().trim());
            if (request.getDialInNumber() != null) event.setDialInNumber(request.getDialInNumber().trim());
            if (request.getDialInPin() != null) event.setDialInPin(request.getDialInPin().trim());
            if (request.getMeetingInstructions() != null) event.setMeetingInstructions(request.getMeetingInstructions().trim());
            if (request.getLocation() != null) event.setLocation(request.getLocation().trim());
            if (request.getMeetingLink() != null) {
                event.setMeetingLink(com.hyrrapp.modules.calendar.util.MeetingUrlValidator.validateAndNormalize(request.getMeetingLink()));
            }
        }
        if (request.getColor() != null) {
            event.setColor(request.getColor());
        }
        if (request.getCancellationReason() != null) {
            event.setCancellationReason(request.getCancellationReason());
        }
        event.setStartTime(newStart);
        event.setEndTime(newEnd);
        event.setAllDay(Boolean.TRUE.equals(allDay));

        // Synchronize with authoritative interview record if linked
        if (event.getInterview() != null) {
            Interview interview = event.getInterview();
            long durationMinutes = Duration.between(newStart, newEnd).toMinutes();
            if (durationMinutes > 0) {
                interview.setScheduledAt(newStart);
                interview.setDurationMinutes((int) durationMinutes);
                interview.setLocation(event.getLocation());
                interview.setMeetingLink(event.getMeetingLink());
                interview.setMeetingMode(event.getMeetingMode());
                interview.setMeetingProvider(event.getMeetingProvider());
                interview.setMeetingStatus(event.getMeetingStatus());
                interview.setConferenceId(event.getConferenceId());
                interview.setDialInNumber(event.getDialInNumber());
                interview.setDialInPin(event.getDialInPin());
                interview.setMeetingInstructions(event.getMeetingInstructions());
                if (event.getTitle() != null && !event.getTitle().isBlank()) {
                    interview.setInterviewTitle(event.getTitle());
                }
                interviewRepository.save(interview);
                log.info("Synchronized updated time/duration/details to linked interview ID {}", interview.getId());
            }
        }

        // Update participants if explicitly passed
        if (request.getParticipants() != null) {
            event.getParticipants().clear();
            for (CalendarParticipantRequest pReq : request.getParticipants()) {
                if (pReq.getEmail() == null && pReq.getUserId() == null) continue;
                User participantUser = null;
                if (pReq.getUserId() != null) {
                    participantUser = userRepository.findById(pReq.getUserId()).orElse(null);
                } else if (pReq.getEmail() != null) {
                    participantUser = userRepository.findByEmail(pReq.getEmail().toLowerCase()).orElse(null);
                }
                String email = pReq.getEmail() != null ? pReq.getEmail() : (participantUser != null ? participantUser.getEmail() : null);
                String name = pReq.getName() != null ? pReq.getName() : (participantUser != null ? participantUser.getName() : email);

                CalendarParticipant participant = CalendarParticipant.builder()
                        .event(event)
                        .user(participantUser)
                        .email(email)
                        .name(name)
                        .role(pReq.getRole() != null ? pReq.getRole() : CalendarParticipantRole.ATTENDEE)
                        .status(CalendarParticipantStatus.NEEDS_ACTION)
                        .invitedAt(LocalDateTime.now())
                        .build();

                event.getParticipants().add(participant);
            }
        }

        CalendarEvent updated = calendarEventRepository.save(event);
        try {
            calendarIntegrationService.updateCalendarEvent(updated);
        } catch (Exception e) {
            log.warn("Failed to propagate event update to external calendar: {}", e.getMessage());
        }
        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_UPDATED", "CALENDAR_EVENT", String.valueOf(updated.getId()), "ALLOWED", "LOW", "Updated event " + updated.getTitle());
        log.info("Updated calendar event ID {} by user {}", updated.getId(), userEmail);

        if (calendarNotificationService != null) {
            try {
                calendarNotificationService.notifyEventUpdated(updated);
            } catch (Exception ex) {
                log.warn("Failed to dispatch update notification for event ID {}: {}", updated.getId(), ex.getMessage());
            }
        }

        publishCalendarDomainEvent(updated, com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_UPDATED, user, null);

        return toDtoWithAccessMasking(updated, user);
    }

    @Override
    @Transactional
    public CalendarEventDto cancelEvent(Long eventId, CancelCalendarEventRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        if (event.getStatus() == CalendarEventStatus.CANCELLED) {
            throw new BadRequestException("Calendar event is already cancelled");
        }
        if (event.getStatus() == CalendarEventStatus.COMPLETED) {
            throw new BadRequestException("Cannot cancel a completed event");
        }

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Cancelled by user";

        boolean allEvents = request != null && "ALL_EVENTS".equalsIgnoreCase(request.getScope())
                && (event.isRecurring() || event.getParentEventId() != null);

        boolean followingEvents = request != null && ("THIS_AND_FOLLOWING".equalsIgnoreCase(request.getScope())
                || "FOLLOWING_EVENTS".equalsIgnoreCase(request.getScope()))
                && (event.isRecurring() || event.getParentEventId() != null);

        LocalDateTime now = LocalDateTime.now();

        if (allEvents) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventId(rootId);
            master.setStatus(CalendarEventStatus.CANCELLED);
            master.setCancellationReason(reason);
            master.setCancelledAt(now);
            master.setCancelledBy(user);
            master.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
            calendarEventRepository.save(master);
            if (calendarNotificationService != null) {
                calendarNotificationService.invalidateRemindersForEvent(master.getId());
            }
            for (CalendarEvent child : children) {
                child.setStatus(CalendarEventStatus.CANCELLED);
                child.setCancellationReason(reason);
                child.setCancelledAt(now);
                child.setCancelledBy(user);
                child.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
                calendarEventRepository.save(child);
                if (calendarNotificationService != null) {
                    calendarNotificationService.invalidateRemindersForEvent(child.getId());
                }
            }
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_CANCELLED", "CALENDAR_EVENT", String.valueOf(rootId), "ALLOWED", "MEDIUM", "Cancelled series with reason: " + reason);
            log.info("Cancelled entire recurring series root ID {} by user {}", rootId, userEmail);
        } else if (followingEvents) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventIdOrderByStartTimeAsc(rootId);
            List<CalendarEvent> allInSeries = new java.util.ArrayList<>();
            allInSeries.add(master);
            allInSeries.addAll(children);

            for (CalendarEvent item : allInSeries) {
                if (!item.getStartTime().isBefore(event.getStartTime())) {
                    item.setStatus(CalendarEventStatus.CANCELLED);
                    item.setCancellationReason(reason);
                    item.setCancelledAt(now);
                    item.setCancelledBy(user);
                    item.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
                    calendarEventRepository.save(item);
                    if (calendarNotificationService != null) {
                        calendarNotificationService.invalidateRemindersForEvent(item.getId());
                    }
                }
            }
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "SERIES_FOLLOWING_CANCELLED", "CALENDAR_EVENT", String.valueOf(event.getId()), "ALLOWED", "MEDIUM", "Cancelled following occurrences from " + event.getId());
            log.info("Cancelled following occurrences from ID {} by user {}", event.getId(), userEmail);
        } else {
            event.setStatus(CalendarEventStatus.CANCELLED);
            event.setCancellationReason(reason);
            event.setCancelledAt(now);
            event.setCancelledBy(user);
            if (event.isRecurring() || event.getParentEventId() != null) {
                event.setException(true);
            }
            event.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
            calendarEventRepository.save(event);
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_CANCELLED", "CALENDAR_EVENT", String.valueOf(eventId), "ALLOWED", "MEDIUM", "Cancelled event with reason: " + reason);
            log.info("Cancelled calendar event ID {} by user {}", eventId, userEmail);
        }

        if (event.getInterview() != null) {
            Interview interview = event.getInterview();
            interview.setMeetingStatus(com.hyrrapp.modules.calendar.entity.MeetingStatus.CANCELLED);
            if (interview.getStatus() != InterviewStatus.CANCELLED && interview.getStatus() != InterviewStatus.COMPLETED) {
                InterviewStatus prevStatus = interview.getStatus();
                interview.setStatus(InterviewStatus.CANCELLED);
                interviewRepository.save(interview);
                recordInterviewHistory(interview, prevStatus, InterviewStatus.CANCELLED, user);
                log.info("Synchronized cancellation to linked interview ID {}", interview.getId());
            }
        }

        try {
            calendarIntegrationService.cancelCalendarEvent(event);
        } catch (Exception e) {
            log.warn("Failed to propagate cancellation to external calendar: {}", e.getMessage());
        }

        if (calendarNotificationService != null) {
            try {
                calendarNotificationService.invalidateRemindersForEvent(event.getId());
                calendarNotificationService.notifyEventCancelled(event, reason);
            } catch (Exception ex) {
                log.warn("Failed to dispatch cancellation notification for event ID {}: {}", event.getId(), ex.getMessage());
            }
        }

        publishCalendarDomainEvent(event, com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_CANCELLED, user,
                java.util.Map.of("cancellationReason", reason != null ? reason : ""));

        return toDtoWithAccessMasking(event, user);
    }

    @Override
    @Transactional
    public CalendarEventDto rescheduleEvent(Long eventId, RescheduleCalendarEventRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        if (event.getStatus() == CalendarEventStatus.CANCELLED) {
            throw new BadRequestException("Cannot reschedule a cancelled event");
        }
        if (event.getStatus() == CalendarEventStatus.COMPLETED) {
            throw new BadRequestException("Cannot reschedule a completed event");
        }

        if (request.getVersion() != null && !request.getVersion().equals(event.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(CalendarEvent.class, eventId);
        }

        validateEventTimes(request.getNewStartTime(), request.getNewEndTime(), event.isAllDay());
        if (request.getTimezone() != null) {
            validateTimezone(request.getTimezone());
        }

        // Validate participant availability and conflicts
        if (!event.isAllDay()) {
            List<Long> conflictUserIds = new ArrayList<>();
            List<String> conflictEmails = new ArrayList<>();
            conflictUserIds.add(user.getId());
            if (event.getCalendar() != null && event.getCalendar().getOwnerUser() != null) {
                conflictUserIds.add(event.getCalendar().getOwnerUser().getId());
            }
            if (event.getParticipants() != null) {
                for (CalendarParticipant p : event.getParticipants()) {
                    if (p.getUser() != null) conflictUserIds.add(p.getUser().getId());
                    if (p.getEmail() != null) conflictEmails.add(p.getEmail());
                }
            }
            if (event.getInterview() != null && event.getInterview().getApplication() != null && event.getInterview().getApplication().getUser() != null) {
                conflictUserIds.add(event.getInterview().getApplication().getUser().getId());
            }

            CheckConflictRequest conflictCheckReq = CheckConflictRequest.builder()
                    .startTime(request.getNewStartTime())
                    .endTime(request.getNewEndTime())
                    .timezone(request.getTimezone() != null ? request.getTimezone() : event.getTimezone())
                    .participantUserIds(conflictUserIds)
                    .participantEmails(conflictEmails)
                    .excludeEventId(event.getId())
                    .excludeInterviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                    .suggestAlternatives(true)
                    .build();

            availabilityService.validateNoConflicts(conflictCheckReq, userEmail);
        }

        LocalDateTime prevStart = event.getStartTime();
        LocalDateTime prevEnd = event.getEndTime();
        String prevTz = event.getTimezone();

        event.setStartTime(request.getNewStartTime());
        event.setEndTime(request.getNewEndTime());
        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            event.setTimezone(request.getTimezone().trim());
        }
        event.setRescheduledCount(event.getRescheduledCount() != null ? event.getRescheduledCount() + 1 : 1);
        if (event.getStatus() != CalendarEventStatus.CONFIRMED) {
            event.setStatus(CalendarEventStatus.SCHEDULED);
        }

        CalendarEvent saved = calendarEventRepository.save(event);

        // Record reschedule history
        CalendarEventRescheduleHistory history = CalendarEventRescheduleHistory.builder()
                .event(saved)
                .interview(saved.getInterview())
                .previousStartTime(prevStart)
                .previousEndTime(prevEnd)
                .newStartTime(request.getNewStartTime())
                .newEndTime(request.getNewEndTime())
                .previousTimezone(prevTz)
                .newTimezone(saved.getTimezone())
                .reason(request.getReason() != null ? request.getReason().trim() : "Rescheduled by user")
                .rescheduledBy(user)
                .createdAt(LocalDateTime.now())
                .build();
        rescheduleHistoryRepository.save(history);

        // Synchronize linked Interview
        if (saved.getInterview() != null) {
            Interview interview = saved.getInterview();
            InterviewStatus prevIvStatus = interview.getStatus();
            interview.setScheduledAt(request.getNewStartTime());
            long durationMinutes = Duration.between(request.getNewStartTime(), request.getNewEndTime()).toMinutes();
            if (durationMinutes > 0) {
                interview.setDurationMinutes((int) durationMinutes);
            }
            interview.setStatus(InterviewStatus.RESCHEDULED);
            interviewRepository.save(interview);
            recordInterviewHistory(interview, prevIvStatus, InterviewStatus.RESCHEDULED, user);
            log.info("Synchronized reschedule to linked interview ID {}", interview.getId());
        }

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_RESCHEDULED", "CALENDAR_EVENT",
                String.valueOf(saved.getId()), "ALLOWED", "MEDIUM",
                "Rescheduled event to " + request.getNewStartTime() + " (reason: " + request.getReason() + ")");
        try {
            calendarIntegrationService.updateCalendarEvent(saved);
        } catch (Exception e) {
            log.warn("Failed to propagate reschedule to external calendar: {}", e.getMessage());
        }

        if (calendarNotificationService != null) {
            try {
                calendarNotificationService.invalidateRemindersForEvent(saved.getId());
                calendarNotificationService.notifyEventRescheduled(saved, prevStart, prevEnd, request.getReason());
                calendarNotificationService.scheduleDefaultReminders(saved);
            } catch (Exception ex) {
                log.warn("Failed to dispatch reschedule notification for event ID {}: {}", saved.getId(), ex.getMessage());
            }
        }

        publishCalendarDomainEvent(saved, com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_RESCHEDULED, user,
                java.util.Map.of(
                        "oldStartTime", prevStart != null ? prevStart.toString() : "",
                        "oldEndTime", prevEnd != null ? prevEnd.toString() : "",
                        "rescheduleReason", request.getReason() != null ? request.getReason() : ""
                ));

        return toDtoWithAccessMasking(saved, user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarEventRescheduleHistoryDto> getRescheduleHistory(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        List<CalendarEventRescheduleHistory> history = rescheduleHistoryRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        return history.stream().map(h -> CalendarEventRescheduleHistoryDto.builder()
                .id(h.getId())
                .eventId(h.getEvent().getId())
                .interviewId(h.getInterview() != null ? h.getInterview().getId() : null)
                .previousStartTime(h.getPreviousStartTime())
                .previousEndTime(h.getPreviousEndTime())
                .newStartTime(h.getNewStartTime())
                .newEndTime(h.getNewEndTime())
                .previousTimezone(h.getPreviousTimezone())
                .newTimezone(h.getNewTimezone())
                .reason(h.getReason())
                .rescheduledByUserId(h.getRescheduledBy() != null ? h.getRescheduledBy().getId() : null)
                .rescheduledByEmail(h.getRescheduledBy() != null ? h.getRescheduledBy().getEmail() : null)
                .rescheduledByName(h.getRescheduledBy() != null ? h.getRescheduledBy().getName() : null)
                .createdAt(h.getCreatedAt())
                .build()).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<EventAttendanceDto> getEventAttendance(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        // Seed PENDING attendance records for participants if not already present
        if (event.getParticipants() != null && !event.getParticipants().isEmpty()) {
            for (CalendarParticipant p : event.getParticipants()) {
                String email = p.getEmail() != null ? p.getEmail().toLowerCase() : (p.getUser() != null ? p.getUser().getEmail().toLowerCase() : null);
                if (email != null && eventAttendanceRepository.findByEventIdAndEmailIgnoreCase(eventId, email).isEmpty()) {
                    EventAttendance att = EventAttendance.builder()
                            .event(event)
                            .participant(p)
                            .user(p.getUser())
                            .email(email)
                            .name(p.getName() != null ? p.getName() : email)
                            .status(AttendanceStatus.PENDING)
                            .build();
                    eventAttendanceRepository.save(att);
                }
            }
        }

        List<EventAttendance> attendances = eventAttendanceRepository.findByEventIdOrderByEmailAsc(eventId);
        return attendances.stream().map(this::toAttendanceDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public EventAttendanceDto recordAttendance(Long eventId, Long participantId, RecordAttendanceRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        if (!canManageAttendance(event, user)) {
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "RECORD_ATTENDANCE", "CALENDAR_EVENT",
                    String.valueOf(eventId), "DENIED", "HIGH", "Unauthorized attempt to record attendance");
            throw new UnauthorizedException("You do not have permission to record attendance for this event");
        }

        if (event.getStatus() == CalendarEventStatus.CANCELLED) {
            throw new BadRequestException("Cannot record attendance for a cancelled event");
        }

        CalendarParticipant participant = calendarParticipantRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarParticipant", "id", participantId));

        if (!participant.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("Participant does not belong to the specified event");
        }

        if ((request.getStatus() == AttendanceStatus.PRESENT || request.getStatus() == AttendanceStatus.LATE)
                && event.getStartTime() != null
                && LocalDateTime.now().isBefore(event.getStartTime().minusMinutes(15))) {
            throw new BadRequestException("Cannot mark participant present or late before the event has started");
        }

        EventAttendance attendance = eventAttendanceRepository.findByEventIdAndParticipantId(eventId, participantId)
                .orElseGet(() -> {
                    String email = participant.getEmail() != null ? participant.getEmail().toLowerCase() : (participant.getUser() != null ? participant.getUser().getEmail().toLowerCase() : null);
                    return EventAttendance.builder()
                            .event(event)
                            .participant(participant)
                            .user(participant.getUser())
                            .email(email)
                            .name(participant.getName() != null ? participant.getName() : email)
                            .status(AttendanceStatus.PENDING)
                            .build();
                });

        AttendanceStatus prevStatus = attendance.getStatus();
        validateAttendanceTransition(prevStatus, request.getStatus(), request.getCorrectionReason());

        attendance.setStatus(request.getStatus());
        if (request.getCheckInTime() != null) {
            attendance.setCheckInTime(request.getCheckInTime());
        } else if (request.getStatus() == AttendanceStatus.PRESENT && attendance.getCheckInTime() == null) {
            attendance.setCheckInTime(LocalDateTime.now());
        }
        if (request.getCheckOutTime() != null) {
            attendance.setCheckOutTime(request.getCheckOutTime());
        }
        if (request.getNotes() != null) {
            attendance.setNotes(request.getNotes().trim());
        }
        if (request.getAbsenceReason() != null) {
            attendance.setAbsenceReason(request.getAbsenceReason().trim());
        }
        attendance.setRecordedBy(user);
        attendance.setRecordedAt(LocalDateTime.now());

        EventAttendance saved = eventAttendanceRepository.save(attendance);

        // Record history
        EventAttendanceHistory hist = EventAttendanceHistory.builder()
                .attendance(saved)
                .event(event)
                .participant(participant)
                .previousStatus(prevStatus)
                .newStatus(request.getStatus())
                .changedBy(user)
                .changedAt(LocalDateTime.now())
                .reason(request.getCorrectionReason() != null ? request.getCorrectionReason() : request.getAbsenceReason())
                .build();
        eventAttendanceHistoryRepository.save(hist);

        // Sync with linked Interview if candidate attendance is marked
        if (event.getInterview() != null) {
            Interview interview = event.getInterview();
            boolean isCandidate = (interview.getApplication() != null &&
                    interview.getApplication().getUser() != null &&
                    participant.getUser() != null &&
                    interview.getApplication().getUser().getId().equals(participant.getUser().getId())) ||
                    (interview.getApplication() != null &&
                     interview.getApplication().getUser() != null &&
                     interview.getApplication().getUser().getEmail() != null &&
                     interview.getApplication().getUser().getEmail().equalsIgnoreCase(participant.getEmail()));

            if (isCandidate) {
                if (request.getStatus() == AttendanceStatus.NO_SHOW && interview.getStatus() != InterviewStatus.NO_SHOW) {
                    InterviewStatus prevIvStatus = interview.getStatus();
                    interview.setStatus(InterviewStatus.NO_SHOW);
                    interviewRepository.save(interview);
                    recordInterviewHistory(interview, prevIvStatus, InterviewStatus.NO_SHOW, user);
                    log.info("Synchronized candidate NO_SHOW to linked interview ID {}", interview.getId());
                }
            }
        }

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "RECORD_ATTENDANCE", "CALENDAR_EVENT",
                String.valueOf(eventId), "ALLOWED", "LOW",
                String.format("Recorded attendance %s for participant %s", request.getStatus(), participant.getEmail()));

        calendarNotificationService.notifyAttendanceRecorded(participant, request.getStatus());

        return toAttendanceDto(saved);
    }

    @Override
    @Transactional
    public List<EventAttendanceDto> batchRecordAttendance(Long eventId, BatchRecordAttendanceRequest request, String userEmail) {
        if (request == null || request.getRecords() == null || request.getRecords().isEmpty()) {
            throw new BadRequestException("No attendance records provided in batch request");
        }
        List<EventAttendanceDto> results = new ArrayList<>();
        for (ParticipantAttendanceRecordDto rec : request.getRecords()) {
            RecordAttendanceRequest singleReq = RecordAttendanceRequest.builder()
                    .status(rec.getStatus())
                    .checkInTime(rec.getCheckInTime())
                    .checkOutTime(rec.getCheckOutTime())
                    .notes(rec.getNotes())
                    .absenceReason(rec.getAbsenceReason())
                    .correctionReason(rec.getCorrectionReason())
                    .build();

            Long partId = rec.getParticipantId();
            if (partId == null && rec.getEmail() != null) {
                CalendarParticipant p = calendarParticipantRepository.findByEventIdAndEmail(eventId, rec.getEmail().toLowerCase().trim()).orElse(null);
                if (p != null) partId = p.getId();
            }
            if (partId != null) {
                results.add(recordAttendance(eventId, partId, singleReq, userEmail));
            }
        }
        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventAttendanceHistoryDto> getAttendanceHistory(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        List<EventAttendanceHistory> history = eventAttendanceHistoryRepository.findByEventIdOrderByChangedAtDesc(eventId);
        return history.stream().map(this::toAttendanceHistoryDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteEvent(Long eventId, String scope, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceDeleteEvent(event, user);

        if (event.getCalendar() != null && event.getCalendar().getScope() == CalendarScope.SYSTEM) {
            if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
                throw new UnauthorizedException("Only platform administrators can delete system-managed events");
            }
        }

        boolean allEvents = "ALL_EVENTS".equalsIgnoreCase(scope) && (event.isRecurring() || event.getParentEventId() != null);
        boolean followingEvents = ("THIS_AND_FOLLOWING".equalsIgnoreCase(scope) || "FOLLOWING_EVENTS".equalsIgnoreCase(scope))
                && (event.isRecurring() || event.getParentEventId() != null);

        if (allEvents) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventId(rootId);

            for (CalendarEvent child : children) {
                if (child.getInterview() != null) {
                    child.setStatus(CalendarEventStatus.CANCELLED);
                    child.setCancellationReason("Cancelled due to series deletion");
                    calendarEventRepository.save(child);
                } else {
                    if (calendarReminderRepository != null) {
                        calendarReminderRepository.deleteByEventId(child.getId());
                    }
                    calendarEventRepository.delete(child);
                }
            }

            if (master.getInterview() != null) {
                master.setStatus(CalendarEventStatus.CANCELLED);
                master.setCancellationReason("Cancelled due to series deletion");
                calendarEventRepository.save(master);
            } else {
                if (calendarReminderRepository != null) {
                    calendarReminderRepository.deleteByEventId(master.getId());
                }
                calendarEventRepository.delete(master);
            }

            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "SERIES_DELETED", "CALENDAR_EVENT", String.valueOf(rootId), "ALLOWED", "MEDIUM", "Deleted entire recurring series root ID " + rootId);
            log.info("Deleted recurring series root ID {} by user {}", rootId, userEmail);
        } else if (followingEvents) {
            Long rootId = event.getParentEventId() != null ? event.getParentEventId() : event.getId();
            CalendarEvent master = calendarEventRepository.findById(rootId).orElse(event);
            List<CalendarEvent> children = calendarEventRepository.findByParentEventIdOrderByStartTimeAsc(rootId);
            List<CalendarEvent> allInSeries = new java.util.ArrayList<>();
            allInSeries.add(master);
            allInSeries.addAll(children);

            for (CalendarEvent item : allInSeries) {
                if (!item.getStartTime().isBefore(event.getStartTime())) {
                    if (item.getInterview() != null) {
                        item.setStatus(CalendarEventStatus.CANCELLED);
                        item.setCancellationReason("Cancelled due to deletion request");
                        calendarEventRepository.save(item);
                    } else {
                        if (calendarReminderRepository != null) {
                            calendarReminderRepository.deleteByEventId(item.getId());
                        }
                        calendarEventRepository.delete(item);
                    }
                }
            }
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "SERIES_FOLLOWING_DELETED", "CALENDAR_EVENT", String.valueOf(event.getId()), "ALLOWED", "MEDIUM", "Deleted following occurrences from " + event.getId());
            log.info("Deleted following occurrences from ID {} by user {}", event.getId(), userEmail);
        } else {
            // If linked to an interview, cancel rather than destroy to preserve interview history
            if (event.getInterview() != null) {
                event.setStatus(CalendarEventStatus.CANCELLED);
                event.setCancellationReason("Cancelled due to deletion request");
                calendarEventRepository.save(event);
                auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_CANCELLED", "CALENDAR_EVENT", String.valueOf(event.getId()), "ALLOWED", "MEDIUM", "Cancelled interview-linked event " + event.getId());
                log.info("Cancelled interview-linked event ID {} (Interview ID {})", event.getId(), event.getInterview().getId());
            } else {
                if (calendarReminderRepository != null) {
                    calendarReminderRepository.deleteByEventId(event.getId());
                }
                calendarEventRepository.delete(event);
                auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_DELETED", "CALENDAR_EVENT", String.valueOf(eventId), "ALLOWED", "MEDIUM", "Deleted event " + eventId);
                log.info("Deleted calendar event ID {} by user {}", eventId, userEmail);
            }
        }
        try {
            calendarIntegrationService.cancelCalendarEvent(event);
        } catch (Exception e) {
            log.warn("Failed to propagate event deletion to external calendar: {}", e.getMessage());
        }

        publishCalendarDomainEvent(event, com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_DELETED, user, null);
    }

    @Override
    @Transactional
    public void deleteEvent(Long eventId, String userEmail) {
        deleteEvent(eventId, "THIS_EVENT", userEmail);
    }


    @Override
    @Transactional
    public CalendarParticipantDto rsvpEvent(Long eventId, EventRsvpRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        Optional<CalendarParticipant> optParticipant = calendarParticipantRepository.findByEventIdAndUserId(eventId, user.getId());
        if (optParticipant.isEmpty() && user.getEmail() != null) {
            optParticipant = calendarParticipantRepository.findByEventIdAndEmail(eventId, user.getEmail().toLowerCase());
        }

        CalendarParticipant participant;
        if (optParticipant.isPresent()) {
            participant = optParticipant.get();
        } else {
            authorizationService.enforceViewEvent(event, user);
            participant = CalendarParticipant.builder()
                    .event(event)
                    .user(user)
                    .email(user.getEmail())
                    .name(user.getName())
                    .role(CalendarParticipantRole.ATTENDEE)
                    .invitedAt(LocalDateTime.now())
                    .build();
            event.getParticipants().add(participant);
        }

        participant.setStatus(request.getStatus());
        participant.setRespondedAt(LocalDateTime.now());
        CalendarParticipant saved = calendarParticipantRepository.save(participant);

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "EVENT_RSVP", "CALENDAR_EVENT", String.valueOf(eventId), "ALLOWED", "LOW", "User RSVP " + request.getStatus());
        log.info("User {} RSVP'd to event ID {} with status {}", userEmail, eventId, request.getStatus());

        if (calendarNotificationService != null) {
            try {
                calendarNotificationService.notifyInvitationResponse(saved, request.getStatus());
            } catch (Exception ex) {
                log.warn("Failed to dispatch RSVP notification for participant ID {}: {}", saved.getId(), ex.getMessage());
            }
        }

        com.hyrrapp.modules.automation.enums.EventType rsvpEventType = request.getStatus() == CalendarParticipantStatus.ACCEPTED
                ? com.hyrrapp.modules.automation.enums.EventType.CALENDAR_INVITATION_ACCEPTED
                : (request.getStatus() == CalendarParticipantStatus.DECLINED
                    ? com.hyrrapp.modules.automation.enums.EventType.CALENDAR_INVITATION_DECLINED
                    : com.hyrrapp.modules.automation.enums.EventType.CALENDAR_EVENT_UPDATED);
        publishCalendarDomainEvent(event, rsvpEventType, user, java.util.Map.of("rsvpStatus", request.getStatus().name()));

        return CalendarMapper.toParticipantDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarParticipantDto> getEventParticipants(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        return calendarParticipantRepository.findByEventId(eventId).stream()
                .map(CalendarMapper::toParticipantDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public EventParticipantSummaryDto getEventParticipantSummary(Long eventId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceViewEvent(event, user);

        List<CalendarParticipant> participants = calendarParticipantRepository.findByEventId(eventId);
        int total = participants.size();
        int accepted = 0;
        int declined = 0;
        int tentative = 0;
        int needsAction = 0;

        for (CalendarParticipant p : participants) {
            if (p.getStatus() == CalendarParticipantStatus.ACCEPTED) accepted++;
            else if (p.getStatus() == CalendarParticipantStatus.DECLINED) declined++;
            else if (p.getStatus() == CalendarParticipantStatus.TENTATIVE) tentative++;
            else needsAction++;
        }

        List<CalendarParticipantDto> dtos = participants.stream()
                .map(CalendarMapper::toParticipantDto)
                .collect(Collectors.toList());

        return EventParticipantSummaryDto.builder()
                .eventId(eventId)
                .totalCount(total)
                .acceptedCount(accepted)
                .declinedCount(declined)
                .tentativeCount(tentative)
                .needsActionCount(needsAction)
                .participants(dtos)
                .build();
    }

    @Override
    @Transactional
    public CalendarParticipantDto addParticipant(Long eventId, CalendarParticipantRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        if (request.getEmail() == null || request.getEmail().isBlank()) {
            throw new BadRequestException("Participant email is required");
        }
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        // 1. Prevent duplicate participant invitations
        boolean alreadyInvited = calendarParticipantRepository.existsByEventIdAndEmail(eventId, normalizedEmail);
        if (alreadyInvited) {
            throw new BadRequestException("Participant with email " + normalizedEmail + " is already invited to this event");
        }
        if (request.getUserId() != null) {
            if (calendarParticipantRepository.findByEventIdAndUserId(eventId, request.getUserId()).isPresent()) {
                throw new BadRequestException("Participant with user ID " + request.getUserId() + " is already invited to this event");
            }
        }

        // 2. Resolve target user if registered
        User targetUser = null;
        if (request.getUserId() != null) {
            targetUser = userRepository.findById(request.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getUserId()));
            normalizedEmail = targetUser.getEmail().toLowerCase();
        } else {
            targetUser = userRepository.findByEmail(normalizedEmail).orElse(null);
        }

        // 3. Organization boundary validation if calendar is company-scoped and role is INTERVIEWER/ORGANIZER
        if (event.getCalendar() != null && event.getCalendar().getCompany() != null && targetUser != null) {
            if (request.getRole() == CalendarParticipantRole.INTERVIEWER || request.getRole() == CalendarParticipantRole.ORGANIZER) {
                Long companyId = event.getCalendar().getCompany().getId();
                boolean isMember = companyMemberRepository.findByUserIdAndCompanyId(targetUser.getId(), companyId)
                        .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                        .isPresent();
                if (!isMember && targetUser.getRole() != Role.ADMIN && targetUser.getRole() != Role.SUPER_ADMIN) {
                    throw new BadRequestException("Interviewer must be an active member of company " + event.getCalendar().getCompany().getName());
                }
            }
        }

        String displayName = request.getName();
        if (displayName == null || displayName.isBlank()) {
            displayName = targetUser != null ? targetUser.getName() : normalizedEmail;
        }

        CalendarParticipantRole role = request.getRole() != null ? request.getRole() : CalendarParticipantRole.ATTENDEE;

        CalendarParticipant participant = CalendarParticipant.builder()
                .event(event)
                .user(targetUser)
                .email(normalizedEmail)
                .name(displayName)
                .role(role)
                .status(CalendarParticipantStatus.NEEDS_ACTION)
                .invitedAt(LocalDateTime.now())
                .build();

        CalendarParticipant saved = calendarParticipantRepository.save(participant);
        event.getParticipants().add(saved);

        calendarNotificationService.notifyParticipantInvited(saved);

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "PARTICIPANT_ADDED", "CALENDAR_EVENT",
                String.valueOf(eventId), "ALLOWED", "LOW", "Invited " + normalizedEmail + " as " + role);
        log.info("Added participant {} (role: {}) to event ID {} by {}", normalizedEmail, role, eventId, userEmail);

        return CalendarMapper.toParticipantDto(saved);
    }

    @Override
    @Transactional
    public void removeParticipant(Long eventId, Long participantId, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarEvent", "id", eventId));

        authorizationService.enforceEditEvent(event, user);

        CalendarParticipant participant = calendarParticipantRepository.findById(participantId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarParticipant", "id", participantId));

        if (!participant.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("Participant does not belong to event ID: " + eventId);
        }

        // Cannot remove the sole organizer of the event
        if (participant.getRole() == CalendarParticipantRole.ORGANIZER) {
            long organizerCount = calendarParticipantRepository.findByEventId(eventId).stream()
                    .filter(p -> p.getRole() == CalendarParticipantRole.ORGANIZER)
                    .count();
            if (organizerCount <= 1) {
                throw new BadRequestException("Cannot remove the sole organizer from the event");
            }
        }

        if (participant.getUser() != null) {
            calendarNotificationService.invalidateRemindersForUserAndEvent(participant.getUser().getId(), eventId);
        }

        event.getParticipants().remove(participant);
        calendarParticipantRepository.delete(participant);

        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "PARTICIPANT_REMOVED", "CALENDAR_EVENT",
                String.valueOf(eventId), "ALLOWED", "LOW", "Removed participant " + participant.getEmail());
        log.info("Removed participant ID {} ({}) from event ID {} by {}", participantId, participant.getEmail(), eventId, userEmail);
    }

    private User findUserByEmail(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalized));
    }

    private List<Long> getAccessibleCalendarIds(User user) {
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        List<Long> companyIds = memberships.stream()
                .map(m -> m.getCompany().getId())
                .collect(Collectors.toList());
        if (companyIds.isEmpty()) {
            companyIds = Collections.singletonList(-1L);
        }
        return calendarRepository.findAccessibleCalendars(user.getId(), companyIds).stream()
                .map(Calendar::getId)
                .collect(Collectors.toList());
    }

    private void validateEventTimes(LocalDateTime start, LocalDateTime end, Boolean isAllDay) {
        if (start == null || end == null) {
            throw new BadRequestException("Event start time and end time are required");
        }
        if (end.isBefore(start)) {
            throw new BadRequestException("Event end time (" + end + ") cannot be before start time (" + start + ")");
        }
        if (!Boolean.TRUE.equals(isAllDay) && end.isEqual(start)) {
            throw new BadRequestException("Event duration must be greater than zero for non-all-day events");
        }
    }

    private void validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return;
        }
        try {
            ZoneId.of(timezone.trim());
        } catch (Exception e) {
            throw new BadRequestException("Invalid timezone identifier: '" + timezone + "'. Expected a valid IANA timezone (e.g., 'UTC', 'America/New_York', 'Asia/Kolkata').");
        }
    }

    private Pageable ensureSort(Pageable pageable) {
        if (pageable.getSort().isSorted()) {
            return pageable;
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("startTime").ascending());
    }

    private boolean isDirectlyInvolved(CalendarEvent event, User user) {
        if (event == null || user == null) return false;
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) {
            return true;
        }
        if (calendarParticipantRepository.findByEventIdAndUserId(event.getId(), user.getId()).isPresent()) {
            return true;
        }
        if (user.getEmail() != null && calendarParticipantRepository.findByEventIdAndEmail(event.getId(), user.getEmail().toLowerCase()).isPresent()) {
            return true;
        }
        if (event.getInterview() != null) {
            if (event.getInterview().getApplication() != null &&
                event.getInterview().getApplication().getUser() != null &&
                event.getInterview().getApplication().getUser().getId().equals(user.getId())) {
                return true;
            }
            if (event.getInterview().getInterviewer() != null &&
                event.getInterview().getInterviewer().getId().equals(user.getId())) {
                return true;
            }
        }
        return false;
    }

    private CalendarEventDto toDtoWithAccessMasking(CalendarEvent event, User user) {
        CalendarAccessLevel level = authorizationService.resolveCalendarAccessLevel(event.getCalendar(), user);
        CalendarEventDto dto = CalendarMapper.toEventDto(event);
        if (level == CalendarAccessLevel.FREE_BUSY_ONLY && !isDirectlyInvolved(event, user)) {
            dto.setTitle("Busy");
            dto.setDescription(null);
            dto.setLocation(null);
            dto.setMeetingLink(null);
            dto.setConferenceId(null);
            dto.setDialInNumber(null);
            dto.setDialInPin(null);
            dto.setMeetingInstructions(null);
            dto.setParticipants(Collections.emptyList());
            dto.setCandidateName(null);
            dto.setCandidateEmail(null);
            dto.setApplicationId(null);
            dto.setJobTitle(null);
            dto.setCompanyName(null);
        } else if (dto.getParticipants() != null && !dto.getParticipants().isEmpty() && event.getId() != null) {
            List<EventAttendance> attendances = eventAttendanceRepository.findByEventIdOrderByEmailAsc(event.getId());
            Map<Long, AttendanceStatus> partAttendanceMap = attendances.stream()
                    .filter(a -> a.getParticipant() != null && a.getParticipant().getId() != null)
                    .collect(Collectors.toMap(a -> a.getParticipant().getId(), EventAttendance::getStatus, (s1, s2) -> s1));
            for (CalendarParticipantDto pDto : dto.getParticipants()) {
                if (pDto.getId() != null && partAttendanceMap.containsKey(pDto.getId())) {
                    pDto.setAttendanceStatus(partAttendanceMap.get(pDto.getId()));
                } else {
                    pDto.setAttendanceStatus(AttendanceStatus.PENDING);
                }
            }
        }
        return dto;
    }

    private boolean canManageAttendance(CalendarEvent event, User user) {
        if (event == null || user == null) return false;
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) {
            return true;
        }
        if (event.getCalendar() != null && event.getCalendar().getOwnerUser() != null && event.getCalendar().getOwnerUser().getId().equals(user.getId())) {
            return true;
        }
        if (calendarParticipantRepository.findByEventIdAndUserId(event.getId(), user.getId())
                .filter(p -> p.getRole() == CalendarParticipantRole.ORGANIZER).isPresent()) {
            return true;
        }
        if (event.getInterview() != null && event.getInterview().getInterviewer() != null
                && event.getInterview().getInterviewer().getId().equals(user.getId())) {
            return true;
        }
        return authorizationService.canEditEvent(event, user);
    }

    private void validateAttendanceTransition(AttendanceStatus prevStatus, AttendanceStatus newStatus, String correctionReason) {
        if (prevStatus == null || prevStatus == newStatus) {
            return;
        }
        if (prevStatus != AttendanceStatus.PENDING) {
            if (correctionReason == null || correctionReason.trim().isBlank()) {
                throw new BadRequestException("A correction reason is required when modifying finalized attendance status from " + prevStatus + " to " + newStatus);
            }
        }
    }

    private void recordInterviewHistory(Interview interview, InterviewStatus prevStatus, InterviewStatus newStatus, User user) {
        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(interview)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .changedBy(user)
                .changedAt(LocalDateTime.now())
                .build();
        interviewStatusHistoryRepository.save(history);
    }

    private EventAttendanceDto toAttendanceDto(EventAttendance att) {
        if (att == null) return null;
        CalendarParticipant p = att.getParticipant();
        return EventAttendanceDto.builder()
                .id(att.getId())
                .eventId(att.getEvent() != null ? att.getEvent().getId() : null)
                .participantId(p != null ? p.getId() : null)
                .userId(att.getUser() != null ? att.getUser().getId() : (p != null && p.getUser() != null ? p.getUser().getId() : null))
                .email(att.getEmail())
                .name(att.getName())
                .role(p != null ? p.getRole() : null)
                .status(att.getStatus())
                .checkInTime(att.getCheckInTime())
                .checkOutTime(att.getCheckOutTime())
                .notes(att.getNotes())
                .absenceReason(att.getAbsenceReason())
                .recordedByUserId(att.getRecordedBy() != null ? att.getRecordedBy().getId() : null)
                .recordedByEmail(att.getRecordedBy() != null ? att.getRecordedBy().getEmail() : null)
                .recordedByName(att.getRecordedBy() != null ? att.getRecordedBy().getName() : null)
                .recordedAt(att.getRecordedAt())
                .updatedAt(att.getUpdatedAt())
                .build();
    }

    private EventAttendanceHistoryDto toAttendanceHistoryDto(EventAttendanceHistory hist) {
        if (hist == null) return null;
        return EventAttendanceHistoryDto.builder()
                .id(hist.getId())
                .attendanceId(hist.getAttendance() != null ? hist.getAttendance().getId() : null)
                .eventId(hist.getEvent() != null ? hist.getEvent().getId() : null)
                .participantId(hist.getParticipant() != null ? hist.getParticipant().getId() : null)
                .previousStatus(hist.getPreviousStatus())
                .newStatus(hist.getNewStatus())
                .changedByUserId(hist.getChangedBy() != null ? hist.getChangedBy().getId() : null)
                .changedByEmail(hist.getChangedBy() != null ? hist.getChangedBy().getEmail() : null)
                .changedByName(hist.getChangedBy() != null ? hist.getChangedBy().getName() : null)
                .changedAt(hist.getChangedAt())
                .reason(hist.getReason())
                .build();
    }

    private void validateRecurrence(RecurrencePattern pattern, int interval, LocalDateTime start, LocalDateTime endDate, Integer count) {
        if (interval < 1) {
            throw new BadRequestException("Recurrence interval must be at least 1");
        }
        if (endDate != null && endDate.isBefore(start)) {
            throw new BadRequestException("Recurrence end date cannot be before event start time");
        }
        if (count != null && count < 1) {
            throw new BadRequestException("Recurrence count must be at least 1");
        }
    }

    private LocalDateTime calculateNextOccurrence(LocalDateTime base, RecurrencePattern pattern, int interval, int step) {
        long amount = (long) interval * step;
        return switch (pattern) {
            case DAILY -> base.plusDays(amount);
            case WEEKLY -> base.plusWeeks(amount);
            case MONTHLY -> base.plusMonths(amount);
            case YEARLY -> base.plusYears(amount);
            default -> base;
        };
    }

    private void publishCalendarDomainEvent(CalendarEvent event, com.hyrrapp.modules.automation.enums.EventType eventType, User actor, java.util.Map<String, Object> extra) {
        if (domainEventPublisher == null || event == null) {
            return;
        }
        try {
            java.util.Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("eventId", event.getId());
            payload.put("title", event.getTitle());
            payload.put("description", event.getDescription());
            payload.put("calendarId", event.getCalendar() != null ? event.getCalendar().getId() : null);
            payload.put("companyId", (event.getCalendar() != null && event.getCalendar().getCompany() != null) ? event.getCalendar().getCompany().getId() : null);
            payload.put("eventType", event.getEventType() != null ? event.getEventType().name() : "MEETING");
            payload.put("status", event.getStatus() != null ? event.getStatus().name() : "SCHEDULED");
            payload.put("startTime", event.getStartTime() != null ? event.getStartTime().toString() : null);
            payload.put("endTime", event.getEndTime() != null ? event.getEndTime().toString() : null);
            payload.put("isAllDay", event.isAllDay());
            payload.put("timezone", event.getTimezone());
            payload.put("location", event.getLocation());
            payload.put("meetingLink", event.getMeetingLink());
            payload.put("userEmail", actor != null ? actor.getEmail() : null);
            payload.put("userName", actor != null ? actor.getName() : null);
            if (event.getInterview() != null) {
                payload.put("interviewId", event.getInterview().getId());
                payload.put("interviewStatus", event.getInterview().getStatus() != null ? event.getInterview().getStatus().name() : null);
            }
            if (extra != null) {
                payload.putAll(extra);
            }

            domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("CALENDAR_EVENT")
                    .aggregateId(event.getId())
                    .userId(actor != null ? actor.getId() : (event.getCreatedBy() != null ? event.getCreatedBy().getId() : null))
                    .payload(payload)
                    .build());
            log.info("Published Calendar DomainEvent {} for event ID {}", eventType, event.getId());
        } catch (Exception ex) {
            log.warn("Failed to publish domain event {} for calendar event ID {}: {}", eventType, event.getId(), ex.getMessage());
        }
    }
}

