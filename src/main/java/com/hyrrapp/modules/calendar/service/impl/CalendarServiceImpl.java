package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus;
import com.hyrrapp.modules.calendar.entity.CalendarPermission;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarPermissionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.calendar.service.CalendarService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class CalendarServiceImpl implements CalendarService {

    private final CalendarRepository calendarRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CalendarPermissionRepository calendarPermissionRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarAuthorizationService calendarAuthorizationService;
    private final CalendarSecurityAuditService auditService;

    @Override
    @Transactional
    public CalendarDto getOrCreatePrimaryCalendar(String userEmail) {
        User user = getUser(userEmail);
        List<Calendar> primaries = calendarRepository.findAllByOwnerUserIdAndIsPrimaryTrue(user.getId());
        Calendar primary;
        if (primaries.isEmpty()) {
            primary = createDefaultPersonalCalendar(user);
        } else {
            primary = primaries.get(0);
            if (primaries.size() > 1) {
                for (int i = 1; i < primaries.size(); i++) {
                    primaries.get(i).setPrimary(false);
                }
                calendarRepository.saveAll(primaries.subList(1, primaries.size()));
            }
        }

        long eventCount = calendarEventRepository.countByCalendarId(primary.getId());
        return CalendarMapper.toCalendarDto(primary, eventCount);
    }

    @Override
    @Transactional
    public PageResponse<CalendarDto> listCalendars(CalendarScope scope, Boolean active, Pageable pageable, String userEmail) {
        User user = getUser(userEmail);
        getOrCreatePrimaryCalendar(userEmail);

        Page<Calendar> calendarPage;
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            calendarPage = calendarRepository.findAllCalendars(scope, active, pageable);
        } else {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            List<Long> companyIds = memberships.stream()
                    .map(cm -> cm.getCompany().getId())
                    .collect(Collectors.toList());
            if (companyIds.isEmpty()) {
                companyIds = Collections.singletonList(-1L);
            }
            calendarPage = calendarRepository.findAccessibleCalendars(user.getId(), companyIds, scope, active, pageable);
        }

        return PageResponse.of(calendarPage, c -> {
            long count = calendarEventRepository.countByCalendarId(c.getId());
            return CalendarMapper.toCalendarDto(c, count);
        });
    }

    @Override
    @Transactional
    public List<CalendarDto> listAccessibleCalendars(String userEmail) {
        User user = getUser(userEmail);
        // Ensure user has at least primary calendar
        getOrCreatePrimaryCalendar(userEmail);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        List<Long> companyIds = memberships.stream()
                .map(cm -> cm.getCompany().getId())
                .collect(Collectors.toList());

        List<Calendar> allPotential = calendarRepository.findAccessibleCalendars(user.getId(), companyIds.isEmpty() ? List.of(-1L) : companyIds);

        return allPotential.stream()
                .filter(c -> calendarAuthorizationService.canViewCalendar(c, user))
                .map(c -> {
                    long count = calendarEventRepository.countByCalendarId(c.getId());
                    return CalendarMapper.toCalendarDto(c, count);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarDto getCalendar(Long calendarId, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceViewCalendar(calendar, user);
        long count = calendarEventRepository.countByCalendarId(calendar.getId());
        return CalendarMapper.toCalendarDto(calendar, count);
    }

    @Override
    @Transactional
    public CalendarDto createCalendar(CreateCalendarRequest request, String userEmail) {
        User user = getUser(userEmail);

        calendarAuthorizationService.enforceCreateCalendar(request, user);

        if (request.getScope() == null) {
            throw new BadRequestException("Calendar scope must be specified");
        }

        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            validateTimezone(request.getTimezone());
        }

        Calendar.CalendarBuilder builder = Calendar.builder()
                .name(request.getName())
                .description(request.getDescription())
                .scope(request.getScope())
                .timezone(request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone().trim() : (user.getTimezone() != null ? user.getTimezone() : "UTC"))
                .color(request.getColor() != null && !request.getColor().isBlank() ? request.getColor() : "#4F46E5")
                .isPrimary(Boolean.TRUE.equals(request.getIsPrimary()))
                .isActive(true);

        if (request.getScope() == CalendarScope.PERSONAL) {
            builder.ownerUser(user);
        } else if (request.getScope() == CalendarScope.ORGANIZATION) {
            if (request.getCompanyId() == null) {
                throw new BadRequestException("Company ID is required for ORGANIZATION calendar");
            }
            Company company = companyRepository.findById(request.getCompanyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + request.getCompanyId()));

            // Authorization: User must be COMPANY_OWNER or COMPANY_ADMIN or ADMIN/SUPER_ADMIN
            if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
                Optional<CompanyMember> memberOpt = companyMemberRepository.findByUserIdAndCompanyId(user.getId(), company.getId());
                if (memberOpt.isEmpty() || (memberOpt.get().getRole() != CompanyRole.COMPANY_OWNER && memberOpt.get().getRole() != CompanyRole.COMPANY_ADMIN)) {
                    throw new UnauthorizedException("Only company owner or admin can create an organization calendar");
                }
            }
            builder.company(company);
        } else if (request.getScope() == CalendarScope.SYSTEM) {
            if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
                throw new UnauthorizedException("Only platform administrators can create system calendars");
            }
        } else if (request.getScope() == CalendarScope.SHARED) {
            builder.ownerUser(user);
        }

        if (Boolean.TRUE.equals(request.getIsPrimary())) {
            if (request.getScope() == CalendarScope.PERSONAL) {
                List<Calendar> prevPrimaries = calendarRepository.findAllByOwnerUserIdAndIsPrimaryTrue(user.getId());
                for (Calendar prev : prevPrimaries) {
                    prev.setPrimary(false);
                }
                if (!prevPrimaries.isEmpty()) {
                    calendarRepository.saveAll(prevPrimaries);
                }
            } else if (request.getScope() == CalendarScope.ORGANIZATION && request.getCompanyId() != null) {
                List<Calendar> prevPrimaries = calendarRepository.findAllByCompanyIdAndIsPrimaryTrue(request.getCompanyId());
                for (Calendar prev : prevPrimaries) {
                    prev.setPrimary(false);
                }
                if (!prevPrimaries.isEmpty()) {
                    calendarRepository.saveAll(prevPrimaries);
                }
            }
        }

        Calendar saved = calendarRepository.save(builder.build());
        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "CALENDAR_CREATED", "CALENDAR", String.valueOf(saved.getId()), "ALLOWED", "LOW", "Created calendar " + saved.getName());
        log.info("Created calendar ID {} with scope {} by user {}", saved.getId(), saved.getScope(), user.getEmail());
        return CalendarMapper.toCalendarDto(saved, 0L);
    }

    @Override
    @Transactional
    public CalendarDto updateCalendar(Long calendarId, UpdateCalendarRequest request, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceEditCalendar(calendar, user);

        if (request.getName() != null && !request.getName().isBlank()) {
            calendar.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            calendar.setDescription(request.getDescription());
        }
        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            validateTimezone(request.getTimezone());
            calendar.setTimezone(request.getTimezone().trim());
        }
        if (request.getColor() != null && !request.getColor().isBlank()) {
            calendar.setColor(request.getColor());
        }
        if (request.getIsActive() != null) {
            calendar.setActive(request.getIsActive());
        }
        if (request.getIsPrimary() != null && Boolean.TRUE.equals(request.getIsPrimary())) {
            // Unset previous primary for this owner
            if (calendar.getScope() == CalendarScope.PERSONAL && calendar.getOwnerUser() != null) {
                List<Calendar> prevPrimaries = calendarRepository.findAllByOwnerUserIdAndIsPrimaryTrue(calendar.getOwnerUser().getId());
                for (Calendar prev : prevPrimaries) {
                    if (!prev.getId().equals(calendar.getId())) {
                        prev.setPrimary(false);
                    }
                }
                if (!prevPrimaries.isEmpty()) {
                    calendarRepository.saveAll(prevPrimaries);
                }
            } else if (calendar.getScope() == CalendarScope.ORGANIZATION && calendar.getCompany() != null) {
                List<Calendar> prevPrimaries = calendarRepository.findAllByCompanyIdAndIsPrimaryTrue(calendar.getCompany().getId());
                for (Calendar prev : prevPrimaries) {
                    if (!prev.getId().equals(calendar.getId())) {
                        prev.setPrimary(false);
                    }
                }
                if (!prevPrimaries.isEmpty()) {
                    calendarRepository.saveAll(prevPrimaries);
                }
            }
            calendar.setPrimary(true);
        }

        Calendar updated = calendarRepository.save(calendar);
        auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "CALENDAR_UPDATED", "CALENDAR", String.valueOf(updated.getId()), "ALLOWED", "LOW", "Updated calendar " + updated.getName());
        long count = calendarEventRepository.countByCalendarId(updated.getId());
        return CalendarMapper.toCalendarDto(updated, count);
    }

    @Override
    @Transactional
    public void deleteCalendar(Long calendarId, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        if (calendar.isPrimary()) {
            throw new BadRequestException("Primary calendar cannot be deleted");
        }
        if (calendar.getScope() == CalendarScope.SYSTEM) {
            throw new BadRequestException("System calendars cannot be deleted");
        }

        calendarAuthorizationService.enforceDeleteCalendar(calendar, user);

        long eventCount = calendarEventRepository.countByCalendarId(calendar.getId());
        if (eventCount > 0) {
            calendar.setActive(false);
            calendarRepository.save(calendar);
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "CALENDAR_ARCHIVED", "CALENDAR", String.valueOf(calendarId), "ALLOWED", "MEDIUM", "Archived calendar " + calendar.getName());
            log.info("Archived calendar ID {} (has {} events) by user {}", calendarId, eventCount, user.getEmail());
        } else {
            calendarRepository.delete(calendar);
            auditService.recordAuditEvent(user.getEmail(), user.getRole().name(), "CALENDAR_DELETED", "CALENDAR", String.valueOf(calendarId), "ALLOWED", "MEDIUM", "Deleted empty calendar " + calendar.getName());
            log.info("Deleted empty calendar ID {} by user {}", calendarId, user.getEmail());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarEventDto> listEvents(Long calendarId, LocalDateTime start, LocalDateTime end, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceViewCalendar(calendar, user);

        LocalDateTime rangeStart = start != null ? start : LocalDateTime.now().minusMonths(1);
        LocalDateTime rangeEnd = end != null ? end : LocalDateTime.now().plusMonths(2);

        List<CalendarEvent> events = calendarEventRepository.findEventsInRange(calendarId, rangeStart, rangeEnd);
        return events.stream()
                .filter(e -> calendarAuthorizationService.canViewEvent(e, user))
                .map(CalendarMapper::toEventDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<CalendarEventDto> listUnifiedEvents(LocalDateTime start, LocalDateTime end, String userEmail) {
        User user = getUser(userEmail);
        LocalDateTime rangeStart = start != null ? start : LocalDateTime.now().minusMonths(1);
        LocalDateTime rangeEnd = end != null ? end : LocalDateTime.now().plusMonths(2);

        // 1. Gather all accessible calendar IDs
        List<CalendarDto> accessibleCalendars = listAccessibleCalendars(userEmail);
        Set<Long> calendarIds = accessibleCalendars.stream().map(CalendarDto::getId).collect(Collectors.toSet());

        List<CalendarEvent> nativeEvents = calendarIds.isEmpty() ? Collections.emptyList() :
                calendarEventRepository.findEventsInRangeForCalendars(calendarIds, rangeStart, rangeEnd);

        List<CalendarEventDto> result = new ArrayList<>();
        Set<Long> processedInterviewIds = new HashSet<>();

        for (CalendarEvent event : nativeEvents) {
            if (calendarAuthorizationService.canViewEvent(event, user)) {
                result.add(CalendarMapper.toEventDto(event));
                if (event.getInterview() != null) {
                    processedInterviewIds.add(event.getInterview().getId());
                }
            }
        }

        // 2. Integration with authoritative Interview records:
        // Ensure that any Interview where user is candidate or interviewer, or company member, is represented
        Calendar primaryCal = calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(user.getId())
                .orElseGet(() -> createDefaultPersonalCalendar(user));

        List<Interview> userInterviews = new ArrayList<>();
        // Candidate interviews
        List<Interview> candidateInterviews = interviewRepository.findByApplicationUserIdAndStatusIn(
                user.getId(),
                List.of(InterviewStatus.SCHEDULED, InterviewStatus.COMPLETED)
        );
        userInterviews.addAll(candidateInterviews);

        for (Interview interview : userInterviews) {
            if (interview.getScheduledAt() == null) continue;
            if (processedInterviewIds.contains(interview.getId())) continue;

            LocalDateTime interviewStart = interview.getScheduledAt();
            int duration = interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 45;
            LocalDateTime interviewEnd = interviewStart.plusMinutes(duration);

            if (interviewEnd.isBefore(rangeStart) || interviewStart.isAfter(rangeEnd)) {
                continue;
            }

            // Synthesize or materialize calendar event for this interview
            Optional<CalendarEvent> existingEventOpt = calendarEventRepository.findByInterviewId(interview.getId());
            CalendarEvent event;
            if (existingEventOpt.isPresent()) {
                event = existingEventOpt.get();
                // Ensure synchronization with authoritative interview timing
                event.setStartTime(interviewStart);
                event.setEndTime(interviewEnd);
            } else {
                String title = interview.getInterviewTitle() != null && !interview.getInterviewTitle().isBlank() ?
                        interview.getInterviewTitle() :
                        ("Interview: " + (interview.getApplication() != null && interview.getApplication().getJobTitle() != null ?
                                interview.getApplication().getJobTitle() : "Round"));

                event = CalendarEvent.builder()
                        .calendar(primaryCal)
                        .title(title)
                        .description(interview.getDescription())
                        .eventType(CalendarEventType.INTERVIEW)
                        .startTime(interviewStart)
                        .endTime(interviewEnd)
                        .isAllDay(false)
                        .status(mapInterviewStatus(interview.getStatus()))
                        .createdBy(user)
                        .interview(interview)
                        .location(interview.getLocation())
                        .meetingLink(interview.getMeetingLink())
                        .timezone(primaryCal.getTimezone())
                        .color("#2563EB")
                        .build();

                event = calendarEventRepository.save(event);

                // Add candidate participant
                if (interview.getApplication() != null && interview.getApplication().getUser() != null) {
                    User cand = interview.getApplication().getUser();
                    CalendarParticipant candPart = CalendarParticipant.builder()
                            .event(event)
                            .user(cand)
                            .email(cand.getEmail())
                            .name(cand.getName())
                            .role(CalendarParticipantRole.CANDIDATE)
                            .status(CalendarParticipantStatus.ACCEPTED)
                            .invitedAt(LocalDateTime.now())
                            .respondedAt(LocalDateTime.now())
                            .build();
                    calendarParticipantRepository.save(candPart);
                }

                // Add interviewer participant if available
                if (interview.getInterviewer() != null) {
                    User interviewerUser = interview.getInterviewer();
                    CalendarParticipant intPart = CalendarParticipant.builder()
                            .event(event)
                            .user(interviewerUser)
                            .email(interviewerUser.getEmail())
                            .name(interviewerUser.getName())
                            .role(CalendarParticipantRole.INTERVIEWER)
                            .status(CalendarParticipantStatus.ACCEPTED)
                            .invitedAt(LocalDateTime.now())
                            .respondedAt(LocalDateTime.now())
                            .build();
                    calendarParticipantRepository.save(intPart);
                }
            }

            result.add(CalendarMapper.toEventDto(event));
            processedInterviewIds.add(interview.getId());
        }

        result.sort(Comparator.comparing(CalendarEventDto::getStartTime));
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarEventDto getEvent(Long eventId, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));

        calendarAuthorizationService.enforceViewEvent(event, user);
        return CalendarMapper.toEventDto(event);
    }

    @Override
    @Transactional
    public CalendarEventDto createEvent(Long calendarId, CreateCalendarEventRequest request, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceCreateEvent(calendar, user);

        if (request.getStartTime() == null || request.getEndTime() == null) {
            throw new BadRequestException("Start time and end time are required");
        }
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BadRequestException("Event end time must be after start time");
        }

        Interview interview = null;
        if (request.getInterviewId() != null) {
            interview = interviewRepository.findById(request.getInterviewId())
                    .orElseThrow(() -> new ResourceNotFoundException("Interview not found with ID: " + request.getInterviewId()));
        }

        CalendarEvent event = CalendarEvent.builder()
                .calendar(calendar)
                .title(request.getTitle())
                .description(request.getDescription())
                .eventType(request.getEventType() != null ? request.getEventType() : CalendarEventType.MEETING)
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .isAllDay(Boolean.TRUE.equals(request.getIsAllDay()))
                .timezone(request.getTimezone() != null ? request.getTimezone() : calendar.getTimezone())
                .status(request.getStatus() != null ? request.getStatus() : CalendarEventStatus.SCHEDULED)
                .createdBy(user)
                .interview(interview)
                .location(request.getLocation())
                .meetingLink(request.getMeetingLink())
                .color(request.getColor() != null ? request.getColor() : calendar.getColor())
                .build();

        CalendarEvent saved = calendarEventRepository.save(event);

        if (request.getParticipants() != null && !request.getParticipants().isEmpty()) {
            for (CalendarParticipantRequest pReq : request.getParticipants()) {
                User participantUser = null;
                if (pReq.getUserId() != null) {
                    participantUser = userRepository.findById(pReq.getUserId()).orElse(null);
                }
                CalendarParticipant participant = CalendarParticipant.builder()
                        .event(saved)
                        .user(participantUser)
                        .email(pReq.getEmail())
                        .name(pReq.getName() != null ? pReq.getName() : (participantUser != null ? participantUser.getName() : pReq.getEmail()))
                        .role(pReq.getRole() != null ? pReq.getRole() : CalendarParticipantRole.ATTENDEE)
                        .status(CalendarParticipantStatus.NEEDS_ACTION)
                        .invitedAt(LocalDateTime.now())
                        .build();
                calendarParticipantRepository.save(participant);
                saved.getParticipants().add(participant);
            }
        }

        log.info("Created calendar event ID {} on calendar ID {} by user {}", saved.getId(), calendar.getId(), user.getEmail());
        return CalendarMapper.toEventDto(saved);
    }

    @Override
    @Transactional
    public CalendarEventDto updateEvent(Long eventId, UpdateCalendarEventRequest request, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));

        calendarAuthorizationService.enforceEditEvent(event, user);

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            event.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            event.setDescription(request.getDescription());
        }
        if (request.getEventType() != null) {
            event.setEventType(request.getEventType());
        }
        if (request.getStartTime() != null) {
            event.setStartTime(request.getStartTime());
        }
        if (request.getEndTime() != null) {
            event.setEndTime(request.getEndTime());
        }
        if (event.getEndTime().isBefore(event.getStartTime())) {
            throw new BadRequestException("Event end time must be after start time");
        }
        if (request.getIsAllDay() != null) {
            event.setAllDay(request.getIsAllDay());
        }
        if (request.getTimezone() != null) {
            event.setTimezone(request.getTimezone());
        }
        if (request.getStatus() != null) {
            event.setStatus(request.getStatus());
        }
        if (request.getLocation() != null) {
            event.setLocation(request.getLocation());
        }
        if (request.getMeetingLink() != null) {
            event.setMeetingLink(request.getMeetingLink());
        }
        if (request.getColor() != null) {
            event.setColor(request.getColor());
        }

        CalendarEvent updated = calendarEventRepository.save(event);
        log.info("Updated calendar event ID {} by user {}", updated.getId(), user.getEmail());
        return CalendarMapper.toEventDto(updated);
    }

    @Override
    @Transactional
    public void deleteEvent(Long eventId, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));

        calendarAuthorizationService.enforceDeleteEvent(event, user);

        // If event is linked to an interview, do not delete the interview itself, but mark the event as CANCELLED
        if (event.getInterview() != null) {
            event.setStatus(CalendarEventStatus.CANCELLED);
            calendarEventRepository.save(event);
            log.info("Cancelled interview-linked event ID {} by user {}", eventId, user.getEmail());
        } else {
            calendarEventRepository.delete(event);
            log.info("Deleted calendar event ID {} by user {}", eventId, user.getEmail());
        }
    }

    @Override
    @Transactional
    public CalendarParticipantDto rsvpEvent(Long eventId, EventRsvpRequest request, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));

        CalendarParticipant participant = calendarParticipantRepository.findByEventIdAndUserId(eventId, user.getId())
                .or(() -> calendarParticipantRepository.findByEventIdAndEmail(eventId, user.getEmail()))
                .orElseGet(() -> {
                    // Auto-register as participant if user has view access to the event
                    calendarAuthorizationService.enforceViewEvent(event, user);
                    return CalendarParticipant.builder()
                            .event(event)
                            .user(user)
                            .email(user.getEmail())
                            .name(user.getName())
                            .role(CalendarParticipantRole.ATTENDEE)
                            .invitedAt(LocalDateTime.now())
                            .build();
                });

        participant.setStatus(request.getStatus());
        participant.setRespondedAt(LocalDateTime.now());
        CalendarParticipant saved = calendarParticipantRepository.save(participant);

        log.info("User {} RSVP'd to event ID {} with status {}", user.getEmail(), eventId, request.getStatus());
        return CalendarMapper.toParticipantDto(saved);
    }

    @Override
    @Transactional
    public CalendarOverviewResponse getOverview(String userEmail) {
        User user = getUser(userEmail);
        CalendarDto primaryDto = getOrCreatePrimaryCalendar(userEmail);
        Calendar primary = calendarRepository.findById(primaryDto.getId())
                .orElseGet(() -> calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(user.getId())
                        .orElseGet(() -> createDefaultPersonalCalendar(user)));

        List<CalendarDto> accessible = listAccessibleCalendars(userEmail);

        LocalDateTime now = LocalDateTime.now();
        List<Long> calIds = accessible.stream().map(CalendarDto::getId).collect(Collectors.toList());
        long upcomingCount = calIds.isEmpty() ? 0 : calendarEventRepository.findUpcomingEvents(calIds, now).size();

        var connections = calendarConnectionRepository.findByUserId(user.getId());
        List<String> connectedProviders = connections.stream()
                .filter(c -> c.getStatus() == CalendarConnectionStatus.CONNECTED)
                .map(c -> c.getProvider().name())
                .collect(Collectors.toList());

        return CalendarOverviewResponse.builder()
                .primaryCalendar(CalendarMapper.toCalendarDto(primary, calendarEventRepository.countByCalendarId(primary.getId())))
                .totalCalendars(accessible.size())
                .upcomingEventCount(upcomingCount)
                .userRole(user.getRole().name())
                .userTimezone(primary.getTimezone())
                .supportedScopes(List.of(CalendarScope.PERSONAL.name(), CalendarScope.ORGANIZATION.name(), CalendarScope.SHARED.name(), CalendarScope.SYSTEM.name()))
                .connectedProviders(connectedProviders)
                .accessibleCalendars(accessible)
                .build();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private Calendar createDefaultPersonalCalendar(User user) {
        String calName = (user.getName() != null && !user.getName().isBlank()) ?
                user.getName() + "'s Calendar" : "Primary Calendar";
        String tz = (user.getTimezone() != null && !user.getTimezone().isBlank()) ?
                user.getTimezone() : "UTC";

        Calendar primary = Calendar.builder()
                .name(calName)
                .description("Default personal calendar for " + user.getEmail())
                .scope(CalendarScope.PERSONAL)
                .ownerUser(user)
                .timezone(tz)
                .color("#4F46E5")
                .isPrimary(true)
                .isActive(true)
                .build();

        return calendarRepository.save(primary);
    }

    private CalendarEventStatus mapInterviewStatus(InterviewStatus status) {
        if (status == null) return CalendarEventStatus.SCHEDULED;
        return switch (status) {
            case SCHEDULED, RESCHEDULED -> CalendarEventStatus.SCHEDULED;
            case COMPLETED -> CalendarEventStatus.COMPLETED;
            case CANCELLED -> CalendarEventStatus.CANCELLED;
            default -> CalendarEventStatus.SCHEDULED;
        };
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

    @Override
    public List<CalendarPermissionDto> getCalendarPermissions(Long calendarId, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceViewCalendar(calendar, user);

        List<CalendarPermission> permissions = calendarPermissionRepository.findByCalendarId(calendarId);
        return permissions.stream()
                .map(p -> CalendarPermissionDto.builder()
                        .id(p.getId())
                        .calendarId(p.getCalendar().getId())
                        .granteeUserId(p.getGranteeUser() != null ? p.getGranteeUser().getId() : null)
                        .granteeName(p.getGranteeUser() != null ? p.getGranteeUser().getName() : null)
                        .granteeEmail(p.getGranteeUser() != null ? p.getGranteeUser().getEmail() : null)
                        .granteeRole(p.getGranteeRole())
                        .permissionLevel(p.getPermissionLevel())
                        .grantedByUserId(p.getGrantedBy() != null ? p.getGrantedBy().getId() : null)
                        .grantedByName(p.getGrantedBy() != null ? p.getGrantedBy().getName() : null)
                        .createdAt(p.getCreatedAt())
                        .updatedAt(p.getUpdatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CalendarPermissionDto grantCalendarPermission(Long calendarId, GrantCalendarPermissionRequest request, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceManagePermissions(calendar, user);

        User grantee = null;
        if (request.getGranteeUserId() != null) {
            grantee = userRepository.findById(request.getGranteeUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Grantee user not found with ID: " + request.getGranteeUserId()));
        } else if (request.getGranteeEmail() != null && !request.getGranteeEmail().isBlank()) {
            grantee = userRepository.findByEmail(request.getGranteeEmail().trim().toLowerCase())
                    .orElseThrow(() -> new ResourceNotFoundException("Grantee user not found with email: " + request.getGranteeEmail()));
        } else {
            throw new BadRequestException("Either granteeUserId or granteeEmail must be provided");
        }

        if (calendar.getOwnerUser() != null && calendar.getOwnerUser().getId().equals(grantee.getId())) {
            throw new BadRequestException("Calendar owner already has full administrative access to this calendar");
        }

        CalendarPermission permission = calendarPermissionRepository.findByCalendarIdAndGranteeUserId(calendarId, grantee.getId())
                .orElse(CalendarPermission.builder()
                        .calendar(calendar)
                        .granteeUser(grantee)
                        .grantedBy(user)
                        .build());

        permission.setPermissionLevel(request.getPermissionLevel());
        permission.setGranteeRole(request.getGranteeRole() != null ? request.getGranteeRole() : grantee.getRole().name());
        CalendarPermission saved = calendarPermissionRepository.save(permission);

        auditService.recordPermissionChange(user.getEmail(), "CALENDAR_PERMISSION_GRANTED", calendarId, grantee.getId(), request.getPermissionLevel().name());
        log.info("Granted permission {} on calendar ID {} to user ID {} by user {}",
                request.getPermissionLevel(), calendarId, grantee.getId(), user.getEmail());

        return CalendarPermissionDto.builder()
                .id(saved.getId())
                .calendarId(calendar.getId())
                .granteeUserId(grantee.getId())
                .granteeName(grantee.getName())
                .granteeEmail(grantee.getEmail())
                .granteeRole(saved.getGranteeRole())
                .permissionLevel(saved.getPermissionLevel())
                .grantedByUserId(user.getId())
                .grantedByName(user.getName())
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
    public void revokeCalendarPermission(Long calendarId, Long permissionId, String userEmail) {
        User user = getUser(userEmail);
        Calendar calendar = calendarRepository.findById(calendarId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar not found with ID: " + calendarId));

        calendarAuthorizationService.enforceManagePermissions(calendar, user);

        CalendarPermission permission = calendarPermissionRepository.findById(permissionId)
                .orElseThrow(() -> new ResourceNotFoundException("CalendarPermission not found with ID: " + permissionId));

        if (!permission.getCalendar().getId().equals(calendarId)) {
            throw new BadRequestException("Permission ID " + permissionId + " does not belong to calendar ID " + calendarId);
        }

        calendarPermissionRepository.delete(permission);
        Long granteeId = permission.getGranteeUser() != null ? permission.getGranteeUser().getId() : null;
        auditService.recordPermissionChange(user.getEmail(), "CALENDAR_PERMISSION_REVOKED", calendarId, granteeId, "NONE");
        log.info("Revoked permission ID {} on calendar ID {} by user {}", permissionId, calendarId, user.getEmail());
    }
}
