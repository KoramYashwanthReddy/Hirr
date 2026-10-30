package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.calendar.repository.CalendarSyncHistoryRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.calendar.ics.IcsGenerationService;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarIntegrationServiceImpl implements CalendarIntegrationService {

    private final UserRepository userRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final CalendarSyncHistoryRepository calendarSyncHistoryRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarRepository calendarRepository;
    private final CalendarAuthorizationService calendarAuthorizationService;
    private final CalendarProviderRegistry calendarProviderRegistry;
    private final TokenEncryptionService tokenEncryptionService;
    private final IcsGenerationService icsGenerationService;
    private final com.hyrrapp.modules.calendar.service.CalendarConflictReconciliationService conflictReconciliationService;
    private final com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService auditService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository interviewAssignmentRepository;

    @Override
    @Transactional(readOnly = true)
    public List<CalendarConnectionResponse> getConnections(String userEmail) {
        User user = getUser(userEmail);
        List<CalendarConnection> connections = calendarConnectionRepository.findByUserId(user.getId());
        return CalendarMapper.toConnectionResponseList(connections);
    }

    @Override
    @Transactional
    public void disconnect(Long connectionId, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        connection.setStatus(CalendarConnectionStatus.DISCONNECTED);
        connection.setAccessToken(null);
        connection.setRefreshToken(null);
        calendarConnectionRepository.save(connection);

        log.info("Calendar connection ID {} disconnected for user ID: {}", connectionId, user.getId());
    }

    @Override
    @Transactional
    public List<CalendarInfoResponse> listCalendars(Long connectionId, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        if (connection.getStatus() != CalendarConnectionStatus.CONNECTED) {
            throw new BadRequestException("Calendar connection is not in CONNECTED state");
        }

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
        String accessToken = getValidAccessToken(connection, providerService);
        return providerService.listCalendars(accessToken);
    }

    @Override
    @Transactional
    public CalendarConnectionResponse selectCalendar(Long connectionId, SelectCalendarRequest request, String userEmail) {
        if (request == null || request.getCalendarId() == null || request.getCalendarId().isBlank()) {
            throw new BadRequestException("calendarId is required");
        }

        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        connection.setSelectedCalendarId(request.getCalendarId().trim());
        if (request.getCalendarName() != null && !request.getCalendarName().isBlank()) {
            connection.setSelectedCalendarName(request.getCalendarName().trim());
        }

        CalendarConnection saved = calendarConnectionRepository.save(connection);
        log.info("Selected calendar updated to '{}' for connection ID: {}", request.getCalendarId(), connectionId);

        return CalendarMapper.toConnectionResponse(saved);
    }

    @Override
    @Transactional
    public CalendarConnectionResponse updateConnectionSettings(Long connectionId, UpdateConnectionSettingsRequest request, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        if (request.getSyncEnabled() != null) {
            connection.setSyncEnabled(request.getSyncEnabled());
        }
        if (request.getInboundSyncEnabled() != null) {
            connection.setInboundSyncEnabled(request.getInboundSyncEnabled());
        }
        if (request.getSyncIntervalMinutes() != null && request.getSyncIntervalMinutes() > 0) {
            connection.setSyncIntervalMinutes(request.getSyncIntervalMinutes());
        }

        CalendarConnection saved = calendarConnectionRepository.save(connection);
        log.info("Updated sync settings for connection ID: {}", connectionId);
        return CalendarMapper.toConnectionResponse(saved);
    }

    @Override
    @Transactional
    public CalendarSyncResponse syncInterview(Long interviewId, String userEmail) {
        User user = getUser(userEmail);
        Interview interview = getOwnedInterview(interviewId, user.getId());

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Cannot sync cancelled interview to external calendar");
        }

        List<CalendarConnection> connections = calendarConnectionRepository.findByUserId(user.getId());
        CalendarConnection connection = connections.stream()
                .filter(c -> c.getStatus() == CalendarConnectionStatus.CONNECTED && (c.getSyncEnabled() == null || Boolean.TRUE.equals(c.getSyncEnabled())))
                .findFirst()
                .orElse(null);

        if (connection == null) {
            log.info("No active calendar connection found for user ID: {} when syncing interview ID: {}", user.getId(), interviewId);
            return CalendarSyncResponse.builder()
                    .interviewId(interviewId)
                    .syncStatus(CalendarSyncStatus.PENDING)
                    .failureReason("No active calendar connection found for user. Please connect a provider.")
                    .build();
        }

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
        String accessToken = getValidAccessToken(connection, providerService);
        CalendarEventPayload payload = buildInterviewPayload(interview);

        ExternalCalendarEvent eventMapping = externalCalendarEventRepository
                .findByInterviewIdAndUserId(interviewId, user.getId())
                .orElseGet(() -> ExternalCalendarEvent.builder()
                        .user(user)
                        .interview(interview)
                        .calendarConnection(connection)
                        .provider(connection.getProvider())
                        .externalCalendarId(connection.getSelectedCalendarId())
                        .syncDirection("OUTBOUND")
                        .build());

        eventMapping.setLastSyncAttemptAt(LocalDateTime.now());

        try {
            if (eventMapping.getExternalEventId() != null && !eventMapping.getExternalEventId().isBlank()) {
                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(),
                        eventMapping.getExternalEventId(), payload);
            } else {
                String externalEventId = providerService.createEvent(accessToken,
                        connection.getSelectedCalendarId(), payload);
                eventMapping.setExternalEventId(externalEventId);
            }
            eventMapping.setSyncStatus(CalendarSyncStatus.SYNCED);
            eventMapping.setLastSyncedAt(LocalDateTime.now());
            eventMapping.setFailureReason(null);
            eventMapping.setRetryCount(0);
            eventMapping.setNextRetryAt(null);
            eventMapping.setEtag("etag-interview-" + System.currentTimeMillis());

            connection.setLastSyncedAt(LocalDateTime.now());
            connection.setLastSyncError(null);
            calendarConnectionRepository.save(connection);
        } catch (Exception ex) {
            log.error("Failed to sync interview ID: {} with external calendar: {}", interviewId, ex.getMessage());
            eventMapping.setSyncStatus(CalendarSyncStatus.FAILED);
            eventMapping.setFailureReason(ex.getMessage());
            eventMapping.setRetryCount(eventMapping.getRetryCount() + 1);
            long backoffSeconds = (long) Math.pow(2, Math.min(eventMapping.getRetryCount(), 5)) * 60L;
            eventMapping.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
            connection.setLastSyncError(ex.getMessage());
            calendarConnectionRepository.save(connection);
        }

        ExternalCalendarEvent saved = externalCalendarEventRepository.save(eventMapping);
        return CalendarMapper.toSyncResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarSyncResponse getInterviewSyncStatus(Long interviewId, String userEmail) {
        User user = getUser(userEmail);
        getOwnedInterview(interviewId, user.getId());

        return externalCalendarEventRepository.findByInterviewIdAndUserId(interviewId, user.getId())
                .map(CalendarMapper::toSyncResponse)
                .orElse(CalendarSyncResponse.builder()
                        .interviewId(interviewId)
                        .syncStatus(CalendarSyncStatus.PENDING)
                        .build());
    }

    @Override
    @Transactional
    public CalendarSyncResponse syncEvent(Long eventId, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));

        calendarAuthorizationService.enforceViewEvent(event, user);

        if (event.getStatus() == CalendarEventStatus.CANCELLED) {
            throw new BadRequestException("Cannot sync cancelled event to external calendar");
        }

        List<CalendarConnection> connections = calendarConnectionRepository.findByUserId(user.getId());
        CalendarConnection connection = connections.stream()
                .filter(c -> c.getStatus() == CalendarConnectionStatus.CONNECTED && (c.getSyncEnabled() == null || Boolean.TRUE.equals(c.getSyncEnabled())))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No active calendar connection found for user. Please connect a provider."));

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
        String accessToken = getValidAccessToken(connection, providerService);
        CalendarEventPayload payload = buildCalendarEventPayload(event);

        ExternalCalendarEvent eventMapping = externalCalendarEventRepository
                .findByEventIdAndUserId(eventId, user.getId())
                .orElseGet(() -> ExternalCalendarEvent.builder()
                        .user(user)
                        .event(event)
                        .calendarConnection(connection)
                        .provider(connection.getProvider())
                        .externalCalendarId(connection.getSelectedCalendarId())
                        .syncDirection("OUTBOUND")
                        .build());

        eventMapping.setLastSyncAttemptAt(LocalDateTime.now());

        try {
            if (eventMapping.getExternalEventId() != null && !eventMapping.getExternalEventId().isBlank()) {
                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(),
                        eventMapping.getExternalEventId(), payload);
            } else {
                String externalEventId = providerService.createEvent(accessToken,
                        connection.getSelectedCalendarId(), payload);
                eventMapping.setExternalEventId(externalEventId);
            }
            eventMapping.setSyncStatus(CalendarSyncStatus.SYNCED);
            eventMapping.setLastSyncedAt(LocalDateTime.now());
            eventMapping.setFailureReason(null);
            eventMapping.setEtag("etag-event-" + System.currentTimeMillis());

            connection.setLastSyncedAt(LocalDateTime.now());
            connection.setLastSyncError(null);
            calendarConnectionRepository.save(connection);
        } catch (Exception ex) {
            log.error("Failed to sync calendar event ID: {} with external calendar: {}", eventId, ex.getMessage());
            eventMapping.setSyncStatus(CalendarSyncStatus.FAILED);
            eventMapping.setFailureReason(ex.getMessage());
            connection.setLastSyncError(ex.getMessage());
            calendarConnectionRepository.save(connection);
        }

        ExternalCalendarEvent saved = externalCalendarEventRepository.save(eventMapping);
        return CalendarMapper.toSyncResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarSyncResponse getEventSyncStatus(Long eventId, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));
        calendarAuthorizationService.enforceViewEvent(event, user);

        return externalCalendarEventRepository.findByEventIdAndUserId(eventId, user.getId())
                .map(CalendarMapper::toSyncResponse)
                .orElse(CalendarSyncResponse.builder()
                        .eventId(eventId)
                        .syncStatus(CalendarSyncStatus.PENDING)
                        .build());
    }

    @Override
    @Transactional(readOnly = true)
    public String generateIcs(Long interviewId, String userEmail) {
        User user = getUser(userEmail);
        Interview interview = getOwnedInterview(interviewId, user.getId());
        return icsGenerationService.generateIcs(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public String generateEventIcs(Long eventId, String userEmail) {
        User user = getUser(userEmail);
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found with ID: " + eventId));
        calendarAuthorizationService.enforceViewEvent(event, user);

        DateTimeFormatter icsFormatter = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
        String start = event.getStartTime().format(icsFormatter);
        String end = event.getEndTime().format(icsFormatter);

        return "BEGIN:VCALENDAR\r\n" +
                "VERSION:2.0\r\n" +
                "PRODID:-//HirrApp//Calendar System//EN\r\n" +
                "CALSCALE:GREGORIAN\r\n" +
                "METHOD:REQUEST\r\n" +
                "BEGIN:VEVENT\r\n" +
                "UID:event-" + event.getId() + "@hirrapp.com\r\n" +
                "DTSTAMP:" + LocalDateTime.now().format(icsFormatter) + "\r\n" +
                "DTSTART:" + start + "\r\n" +
                "DTEND:" + end + "\r\n" +
                "SUMMARY:" + (event.getTitle() != null ? event.getTitle() : "Calendar Event") + "\r\n" +
                "DESCRIPTION:" + (event.getDescription() != null ? event.getDescription().replace("\n", "\\n") : "") + "\r\n" +
                "LOCATION:" + (event.getLocation() != null ? event.getLocation() : "") + "\r\n" +
                "STATUS:" + (event.getStatus() == CalendarEventStatus.CANCELLED ? "CANCELLED" : "CONFIRMED") + "\r\n" +
                "END:VEVENT\r\n" +
                "END:VCALENDAR\r\n";
    }

    @Override
    @Transactional
    public void updateInterviewEvent(Interview interview) {
        if (interview == null || interview.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> events = externalCalendarEventRepository.findByInterviewId(interview.getId());
        for (ExternalCalendarEvent event : events) {
            if (event.getCalendarConnection() != null 
                    && event.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED
                    && Boolean.TRUE.equals(event.getCalendarConnection().getSyncEnabled())) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(event.getProvider());
                    String accessToken = getValidAccessToken(event.getCalendarConnection(), providerService);
                    CalendarEventPayload payload = buildInterviewPayload(interview);
                    providerService.updateEvent(accessToken, event.getExternalCalendarId(), event.getExternalEventId(), payload);
                    event.setLastSyncedAt(LocalDateTime.now());
                    event.setSyncStatus(CalendarSyncStatus.SYNCED);
                    externalCalendarEventRepository.save(event);
                } catch (Exception ex) {
                    log.error("Failed to auto-update calendar event for interview ID {}: {}", interview.getId(), ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional
    public void updateInterviewEvent(Long interviewId) {
        if (interviewId == null) {
            return;
        }
        interviewRepository.findById(interviewId).ifPresent(this::updateInterviewEvent);
    }

    @Override
    @Transactional
    public void cancelInterviewEvent(Interview interview) {
        if (interview == null || interview.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> events = externalCalendarEventRepository.findByInterviewId(interview.getId());
        for (ExternalCalendarEvent event : events) {
            if (event.getCalendarConnection() != null && event.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(event.getProvider());
                    String accessToken = getValidAccessToken(event.getCalendarConnection(), providerService);
                    providerService.deleteEvent(accessToken, event.getExternalCalendarId(), event.getExternalEventId());
                    event.setSyncStatus(CalendarSyncStatus.CANCELLED);
                    event.setLastSyncedAt(LocalDateTime.now());
                    externalCalendarEventRepository.save(event);
                } catch (Exception ex) {
                    log.error("Failed to auto-cancel calendar event for interview ID {}: {}", interview.getId(), ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional
    public void cancelInterviewEvent(Long interviewId) {
        if (interviewId == null) {
            return;
        }
        interviewRepository.findById(interviewId).ifPresent(this::cancelInterviewEvent);
    }

    @Override
    @Transactional
    public void updateCalendarEvent(CalendarEvent event) {
        if (event == null || event.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> mappings = externalCalendarEventRepository.findByEventId(event.getId());
        for (ExternalCalendarEvent mapping : mappings) {
            if (mapping.getCalendarConnection() != null 
                    && mapping.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED
                    && Boolean.TRUE.equals(mapping.getCalendarConnection().getSyncEnabled())) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(mapping.getProvider());
                    String accessToken = getValidAccessToken(mapping.getCalendarConnection(), providerService);
                    CalendarEventPayload payload = buildCalendarEventPayload(event);
                    providerService.updateEvent(accessToken, mapping.getExternalCalendarId(), mapping.getExternalEventId(), payload);
                    mapping.setLastSyncedAt(LocalDateTime.now());
                    mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                    externalCalendarEventRepository.save(mapping);
                } catch (Exception ex) {
                    log.error("Failed to auto-update external calendar event ID {}: {}", event.getId(), ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional
    public void cancelCalendarEvent(CalendarEvent event) {
        if (event == null || event.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> mappings = externalCalendarEventRepository.findByEventId(event.getId());
        for (ExternalCalendarEvent mapping : mappings) {
            if (mapping.getCalendarConnection() != null && mapping.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(mapping.getProvider());
                    String accessToken = getValidAccessToken(mapping.getCalendarConnection(), providerService);
                    providerService.deleteEvent(accessToken, mapping.getExternalCalendarId(), mapping.getExternalEventId());
                    mapping.setSyncStatus(CalendarSyncStatus.CANCELLED);
                    mapping.setLastSyncedAt(LocalDateTime.now());
                    externalCalendarEventRepository.save(mapping);
                } catch (Exception ex) {
                    log.error("Failed to auto-cancel external calendar event ID {}: {}", event.getId(), ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional
    public CalendarSyncHistoryDto triggerSync(Long connectionId, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        if (connection.getStatus() != CalendarConnectionStatus.CONNECTED) {
            throw new BadRequestException("Calendar connection is not in CONNECTED state");
        }

        LocalDateTime startTime = LocalDateTime.now();
        String direction = Boolean.TRUE.equals(connection.getInboundSyncEnabled()) ? "BIDIRECTIONAL" : "OUTBOUND";

        CalendarSyncHistory history = CalendarSyncHistory.builder()
                .calendarConnection(connection)
                .user(user)
                .direction(direction)
                .status("IN_PROGRESS")
                .startedAt(startTime)
                .eventsSynced(0)
                .eventsFailed(0)
                .build();
        history = calendarSyncHistoryRepository.save(history);

        int synced = 0;
        int failed = 0;
        StringBuilder errorLog = new StringBuilder();

        try {
            CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
            String accessToken = getValidAccessToken(connection, providerService);

            // 1. Outbound sync: sync existing user events
            List<ExternalCalendarEvent> outboundEvents = externalCalendarEventRepository.findByCalendarConnectionId(connection.getId());
            for (ExternalCalendarEvent mapping : outboundEvents) {
                if (mapping.getSyncStatus() == CalendarSyncStatus.PENDING || mapping.getSyncStatus() == CalendarSyncStatus.FAILED) {
                    try {
                        if (mapping.getEvent() != null) {
                            CalendarEventPayload payload = buildCalendarEventPayload(mapping.getEvent());
                            if (mapping.getExternalEventId() != null) {
                                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(), mapping.getExternalEventId(), payload);
                            } else {
                                String extId = providerService.createEvent(accessToken, connection.getSelectedCalendarId(), payload);
                                mapping.setExternalEventId(extId);
                            }
                            mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                            mapping.setLastSyncedAt(LocalDateTime.now());
                            mapping.setRetryCount(0);
                            mapping.setNextRetryAt(null);
                            mapping.setFailureReason(null);
                            externalCalendarEventRepository.save(mapping);
                            synced++;
                        } else if (mapping.getInterview() != null) {
                            CalendarEventPayload payload = buildInterviewPayload(mapping.getInterview());
                            if (mapping.getExternalEventId() != null) {
                                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(), mapping.getExternalEventId(), payload);
                            } else {
                                String extId = providerService.createEvent(accessToken, connection.getSelectedCalendarId(), payload);
                                mapping.setExternalEventId(extId);
                            }
                            mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                            mapping.setLastSyncedAt(LocalDateTime.now());
                            mapping.setRetryCount(0);
                            mapping.setNextRetryAt(null);
                            mapping.setFailureReason(null);
                            externalCalendarEventRepository.save(mapping);
                            synced++;
                        }
                    } catch (Exception e) {
                        failed++;
                        errorLog.append("Event ").append(mapping.getId()).append(" failed: ").append(e.getMessage()).append("; ");
                        mapping.setRetryCount(mapping.getRetryCount() + 1);
                        long backoffSeconds = (long) Math.pow(2, Math.min(mapping.getRetryCount(), 5)) * 60L;
                        mapping.setNextRetryAt(LocalDateTime.now().plusSeconds(backoffSeconds));
                        mapping.setSyncStatus(CalendarSyncStatus.FAILED);
                        mapping.setFailureReason(e.getMessage());
                        externalCalendarEventRepository.save(mapping);
                    }
                }
            }

            // 2. Inbound sync: import external events if enabled
            if (Boolean.TRUE.equals(connection.getInboundSyncEnabled())) {
                List<CalendarEventPayload> externalItems = providerService.listEvents(
                        accessToken, connection.getSelectedCalendarId(), connection.getSyncCursor());

                Optional<Calendar> primaryCalOpt = calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(user.getId());
                Calendar primaryCal = primaryCalOpt.orElse(null);

                for (CalendarEventPayload extPayload : externalItems) {
                    if (extPayload.getExternalEventId() == null) continue;

                    Optional<ExternalCalendarEvent> existingOpt = externalCalendarEventRepository
                            .findByCalendarConnectionIdAndExternalEventId(connection.getId(), extPayload.getExternalEventId());

                    // Check if external provider cancelled or deleted the event
                    if ("cancelled".equalsIgnoreCase(extPayload.getStatus())) {
                        if (existingOpt.isPresent()) {
                            ExternalCalendarEvent mapped = existingOpt.get();
                            conflictReconciliationService.recordExternalDeletionConflict(mapped);
                            failed++;
                            errorLog.append("External deletion conflict on mapping ").append(mapped.getId()).append("; ");
                            continue;
                        }
                    }

                    if (existingOpt.isPresent()) {
                        ExternalCalendarEvent mapped = existingOpt.get();
                        boolean conflictDetected = false;

                        if (mapped.getEvent() != null) {
                            Optional<CalendarSyncConflict> cOpt = conflictReconciliationService
                                    .detectEventConflict(mapped, mapped.getEvent(), extPayload);
                            if (cOpt.isPresent()) {
                                conflictDetected = true;
                                failed++;
                                errorLog.append("Conflict on event ").append(mapped.getEvent().getId()).append("; ");
                            }
                        } else if (mapped.getInterview() != null) {
                            Optional<CalendarSyncConflict> cOpt = conflictReconciliationService
                                    .detectInterviewConflict(mapped, mapped.getInterview(), extPayload);
                            if (cOpt.isPresent()) {
                                conflictDetected = true;
                                failed++;
                                errorLog.append("Conflict on interview ").append(mapped.getInterview().getId()).append("; ");
                            }
                        }

                        if (!conflictDetected) {
                            // Non-conflicting update: apply changes safely for inbound imported events
                            if ("INBOUND".equalsIgnoreCase(mapped.getSyncDirection()) && mapped.getEvent() != null) {
                                CalendarEvent ev = mapped.getEvent();
                                if (extPayload.getTitle() != null) ev.setTitle(extPayload.getTitle());
                                if (extPayload.getDescription() != null) ev.setDescription(extPayload.getDescription());
                                if (extPayload.getLocation() != null) ev.setLocation(extPayload.getLocation());
                                if (extPayload.getStartDateTime() != null) ev.setStartTime(extPayload.getStartDateTime());
                                if (extPayload.getEndDateTime() != null) ev.setEndTime(extPayload.getEndDateTime());
                                calendarEventRepository.save(ev);
                            }
                            mapped.setEtag(extPayload.getEtag());
                            mapped.setLastSyncedAt(LocalDateTime.now());
                            mapped.setSyncStatus(CalendarSyncStatus.SYNCED);
                            mapped.setFailureReason(null);
                            externalCalendarEventRepository.save(mapped);
                            synced++;
                        }
                    } else if (primaryCal != null) {
                        // Create external-only calendar event representation (distinguishable from recruitment interviews)
                        CalendarEvent imported = CalendarEvent.builder()
                                .calendar(primaryCal)
                                .title(extPayload.getTitle() != null ? extPayload.getTitle() : "External Event")
                                .description(extPayload.getDescription() != null ? extPayload.getDescription() : "Imported from " + connection.getProvider())
                                .eventType(CalendarEventType.MEETING)
                                .startTime(extPayload.getStartDateTime() != null ? extPayload.getStartDateTime() : LocalDateTime.now())
                                .endTime(extPayload.getEndDateTime() != null ? extPayload.getEndDateTime() : LocalDateTime.now().plusHours(1))
                                .location(extPayload.getLocation())
                                .timezone(extPayload.getTimeZone() != null ? extPayload.getTimeZone() : "UTC")
                                .status(CalendarEventStatus.SCHEDULED)
                                .createdBy(user)
                                .build();
                        CalendarEvent savedEvent = calendarEventRepository.save(imported);

                        ExternalCalendarEvent newMapping = ExternalCalendarEvent.builder()
                                .user(user)
                                .event(savedEvent)
                                .calendarConnection(connection)
                                .provider(connection.getProvider())
                                .externalCalendarId(connection.getSelectedCalendarId())
                                .externalEventId(extPayload.getExternalEventId())
                                .etag(extPayload.getEtag())
                                .syncDirection("INBOUND")
                                .syncStatus(CalendarSyncStatus.SYNCED)
                                .lastSyncedAt(LocalDateTime.now())
                                .build();
                        externalCalendarEventRepository.save(newMapping);
                        synced++;
                    }
                }
            }

            history.setEventsSynced(synced);
            history.setEventsFailed(failed);
            history.setStatus(failed == 0 ? "SUCCESS" : (synced > 0 ? "PARTIAL" : "FAILED"));
            if (errorLog.length() > 0) {
                history.setErrorMessage(errorLog.toString());
                connection.setLastSyncError(errorLog.toString());
            } else {
                connection.setLastSyncError(null);
            }
            connection.setLastSyncedAt(LocalDateTime.now());
            calendarConnectionRepository.save(connection);

            auditService.recordAuditEvent(
                    user.getEmail(),
                    user.getRole() != null ? user.getRole().name() : "USER",
                    "SYNC_COMPLETED",
                    "CALENDAR_CONNECTION",
                    String.valueOf(connection.getId()),
                    "ALLOWED",
                    "LOW",
                    String.format("Sync completed for connection %d: %d synced, %d failed", connection.getId(), synced, failed)
            );

        } catch (Exception e) {
            log.error("Sync operation encountered an error: {}", e.getMessage(), e);
            history.setStatus("FAILED");
            history.setErrorMessage(e.getMessage());
            connection.setLastSyncError(e.getMessage());
            calendarConnectionRepository.save(connection);

            auditService.recordAuditEvent(
                    user.getEmail(),
                    user.getRole() != null ? user.getRole().name() : "USER",
                    "SYNC_FAILED",
                    "CALENDAR_CONNECTION",
                    String.valueOf(connection.getId()),
                    "ALLOWED",
                    "HIGH",
                    String.format("Sync failed for connection %d: %s", connection.getId(), e.getMessage())
            );
        }

        history.setCompletedAt(LocalDateTime.now());
        CalendarSyncHistory savedHistory = calendarSyncHistoryRepository.save(history);
        return CalendarMapper.toSyncHistoryDto(savedHistory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarSyncHistoryDto> getSyncHistory(Long connectionId, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        List<CalendarSyncHistory> historyList = calendarSyncHistoryRepository
                .findByCalendarConnectionIdOrderByStartedAtDesc(connection.getId());
        return CalendarMapper.toSyncHistoryDtoList(historyList);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarSyncHistoryDto> getUserSyncHistory(String userEmail) {
        User user = getUser(userEmail);
        List<CalendarSyncHistory> historyList = calendarSyncHistoryRepository.findTop20ByUserIdOrderByStartedAtDesc(user.getId());
        return CalendarMapper.toSyncHistoryDtoList(historyList);
    }

    @Override
    @Transactional
    public RetryFailedSyncResponse retryFailedSyncs(String userEmail) {
        User user = getUser(userEmail);
        List<CalendarConnection> connections = calendarConnectionRepository.findByUserId(user.getId());

        int attempted = 0;
        int succeeded = 0;
        int failed = 0;
        List<String> details = new ArrayList<>();

        for (CalendarConnection connection : connections) {
            if (connection.getStatus() != CalendarConnectionStatus.CONNECTED || !Boolean.TRUE.equals(connection.getSyncEnabled())) {
                continue;
            }

            List<ExternalCalendarEvent> failedEvents = externalCalendarEventRepository
                    .findByCalendarConnectionIdAndSyncStatus(connection.getId(), CalendarSyncStatus.FAILED);

            if (failedEvents.isEmpty()) {
                continue;
            }

            try {
                CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
                String accessToken = getValidAccessToken(connection, providerService);

                for (ExternalCalendarEvent mapping : failedEvents) {
                    attempted++;
                    try {
                        if (mapping.getEvent() != null) {
                            CalendarEventPayload payload = buildCalendarEventPayload(mapping.getEvent());
                            if (mapping.getExternalEventId() != null) {
                                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(), mapping.getExternalEventId(), payload);
                            } else {
                                String extId = providerService.createEvent(accessToken, connection.getSelectedCalendarId(), payload);
                                mapping.setExternalEventId(extId);
                            }
                        } else if (mapping.getInterview() != null) {
                            CalendarEventPayload payload = buildInterviewPayload(mapping.getInterview());
                            if (mapping.getExternalEventId() != null) {
                                providerService.updateEvent(accessToken, connection.getSelectedCalendarId(), mapping.getExternalEventId(), payload);
                            } else {
                                String extId = providerService.createEvent(accessToken, connection.getSelectedCalendarId(), payload);
                                mapping.setExternalEventId(extId);
                            }
                        }
                        mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                        mapping.setLastSyncedAt(LocalDateTime.now());
                        mapping.setRetryCount(0);
                        mapping.setNextRetryAt(null);
                        mapping.setFailureReason(null);
                        externalCalendarEventRepository.save(mapping);
                        succeeded++;
                        details.add("Mapping ID " + mapping.getId() + " retried successfully");
                    } catch (Exception ex) {
                        failed++;
                        mapping.setRetryCount(mapping.getRetryCount() + 1);
                        long backoff = (long) Math.pow(2, Math.min(mapping.getRetryCount(), 5)) * 60L;
                        mapping.setNextRetryAt(LocalDateTime.now().plusSeconds(backoff));
                        mapping.setFailureReason(ex.getMessage());
                        externalCalendarEventRepository.save(mapping);
                        details.add("Mapping ID " + mapping.getId() + " failed: " + ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                log.error("Failed to retry syncs for connection ID {}: {}", connection.getId(), ex.getMessage());
                details.add("Connection ID " + connection.getId() + " error: " + ex.getMessage());
            }
        }

        auditService.recordAuditEvent(
                user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "USER",
                "SYNC_RETRY",
                "CALENDAR_CONNECTION",
                "BATCH",
                "ALLOWED",
                "MEDIUM",
                String.format("Manual retry triggered: %d attempted, %d succeeded, %d failed", attempted, succeeded, failed)
        );

        return RetryFailedSyncResponse.builder()
                .totalAttempted(attempted)
                .totalSucceeded(succeeded)
                .totalFailed(failed)
                .retriedCount(attempted)
                .succeededCount(succeeded)
                .failedCount(failed)
                .details(details)
                .build();
    }

    @Override
    @Transactional
    public void handleInboundWebhook(CalendarProvider provider, String payload, Map<String, String> headers) {
        log.info("Received calendar webhook notification for provider: {}", provider);
        if (provider == CalendarProvider.GOOGLE) {
            String channelId = headers.get("x-goog-channel-id");
            String resourceState = headers.get("x-goog-resource-state");
            log.info("Google Webhook channel: {}, state: {}", channelId, resourceState);
            if ("sync".equalsIgnoreCase(resourceState)) {
                log.info("Google sync handshake verified for channel {}", channelId);
                return;
            }
            List<CalendarConnection> conns = calendarConnectionRepository.findByProviderAndStatus(
                    CalendarProvider.GOOGLE, CalendarConnectionStatus.CONNECTED);
            for (CalendarConnection conn : conns) {
                if (Boolean.TRUE.equals(conn.getInboundSyncEnabled())) {
                    try {
                        triggerSync(conn.getId(), conn.getUser().getEmail());
                    } catch (Exception ex) {
                        log.warn("Google webhook sync failed for connection {}: {}", conn.getId(), ex.getMessage());
                    }
                }
            }
        } else if (provider == CalendarProvider.MICROSOFT) {
            log.info("Microsoft Graph Webhook notification received");
            List<CalendarConnection> conns = calendarConnectionRepository.findByProviderAndStatus(
                    CalendarProvider.MICROSOFT, CalendarConnectionStatus.CONNECTED);
            for (CalendarConnection conn : conns) {
                if (Boolean.TRUE.equals(conn.getInboundSyncEnabled())) {
                    try {
                        triggerSync(conn.getId(), conn.getUser().getEmail());
                    } catch (Exception ex) {
                        log.warn("Microsoft webhook sync failed for connection {}: {}", conn.getId(), ex.getMessage());
                    }
                }
            }
        }
    }

    private String getValidAccessToken(CalendarConnection connection, CalendarProviderService providerService) {
        // Automatic token refresh if expired or about to expire in 5 minutes
        if (connection.getTokenExpiresAt() != null 
                && connection.getTokenExpiresAt().isBefore(LocalDateTime.now().plusMinutes(5))
                && connection.getRefreshToken() != null 
                && !connection.getRefreshToken().isBlank()) {
            try {
                String decryptedRefresh = tokenEncryptionService.decrypt(connection.getRefreshToken());
                OAuthTokenResult refreshResult = providerService.refreshAccessToken(decryptedRefresh);
                if (refreshResult != null && refreshResult.getAccessToken() != null) {
                    connection.setAccessToken(tokenEncryptionService.encrypt(refreshResult.getAccessToken()));
                    if (refreshResult.getRefreshToken() != null && !refreshResult.getRefreshToken().isBlank()) {
                        connection.setRefreshToken(tokenEncryptionService.encrypt(refreshResult.getRefreshToken()));
                    }
                    if (refreshResult.getExpiresInSeconds() != null) {
                        connection.setTokenExpiresAt(LocalDateTime.now().plusSeconds(refreshResult.getExpiresInSeconds()));
                    }
                    calendarConnectionRepository.save(connection);
                    log.info("Automatically refreshed expired token for connection ID: {}", connection.getId());
                    return refreshResult.getAccessToken();
                }
            } catch (Exception e) {
                log.error("Failed to automatically refresh access token: {}", e.getMessage());
                connection.setStatus(CalendarConnectionStatus.EXPIRED);
                connection.setLastSyncError("Access token expired and refresh failed. Please reconnect.");
                calendarConnectionRepository.save(connection);
                throw new BadRequestException("Calendar authorization expired. Please reconnect your account.");
            }
        }

        if (connection.getAccessToken() == null || connection.getAccessToken().isBlank()) {
            throw new BadRequestException("No access token found for connection");
        }
        return tokenEncryptionService.decrypt(connection.getAccessToken());
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private Interview getOwnedInterview(Long interviewId, Long userId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with ID: " + interviewId));

        User user = userRepository.findById(userId).orElse(null);

        boolean isCandidate = interview.getApplication() != null
                && interview.getApplication().getUser() != null
                && interview.getApplication().getUser().getId().equals(userId);

        boolean isInterviewer = interview.getInterviewer() != null
                && interview.getInterviewer().getId().equals(userId);

        boolean isPanelist = interviewAssignmentRepository != null
                && interviewAssignmentRepository.findByInterviewId(interviewId).stream()
                .anyMatch(a -> a.getInterviewer() != null && a.getInterviewer().getId().equals(userId));

        boolean isCompanyMember = false;
        if (user != null && interview.getCompanyId() != null && user.getCompanyMembers() != null) {
            isCompanyMember = user.getCompanyMembers().stream()
                    .anyMatch(m -> m.getCompany() != null && interview.getCompanyId().equals(m.getCompany().getId()));
        }

        boolean isAdmin = user != null && (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN
                || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN);

        if (!isCandidate && !isInterviewer && !isPanelist && !isCompanyMember && !isAdmin) {
            throw new ResourceNotFoundException("Interview not found with ID: " + interviewId);
        }
        return interview;
    }

    private CalendarEventPayload buildInterviewPayload(Interview interview) {
        String company = interview.getApplication() != null && interview.getApplication().getCompanyName() != null
                ? interview.getApplication().getCompanyName()
                : "Company";
        String jobTitle = interview.getApplication() != null && interview.getApplication().getJobTitle() != null
                ? interview.getApplication().getJobTitle()
                : "Position";
        String round = interview.getRound() != null ? interview.getRound().name() : "INTERVIEW";

        String title = String.format("Interview: %s — %s (%s)", company, jobTitle, round);

        StringBuilder desc = new StringBuilder();
        desc.append("Interview for ").append(jobTitle).append(" at ").append(company).append("\n");
        desc.append("Round: ").append(round).append("\n");
        if (interview.getInterviewType() != null) {
            desc.append("Interview Type: ").append(interview.getInterviewType().name()).append("\n");
        }
        if (interview.getLocation() != null && !interview.getLocation().isBlank()) {
            desc.append("Location: ").append(interview.getLocation()).append("\n");
        }
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            desc.append("Meeting Link: ").append(interview.getMeetingLink()).append("\n");
        }
        // Note: Recruiter internal notes and scorecards strictly excluded for candidate privacy
        desc.append("\nManaged via HirrApp");

        LocalDateTime start = interview.getScheduledAt() != null ? interview.getScheduledAt() : LocalDateTime.now();
        int durationMinutes = interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60;
        LocalDateTime end = start.plusMinutes(durationMinutes);

        String tz = interview.getTimezone() != null && !interview.getTimezone().isBlank()
                ? interview.getTimezone()
                : "UTC";

        return CalendarEventPayload.builder()
                .title(title)
                .description(desc.toString())
                .startDateTime(start)
                .endDateTime(end)
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .timeZone(tz)
                .build();
    }

    private CalendarEventPayload buildCalendarEventPayload(CalendarEvent event) {
        return CalendarEventPayload.builder()
                .title(event.getTitle() != null ? event.getTitle() : "Calendar Event")
                .description(event.getDescription() != null ? event.getDescription() : "")
                .startDateTime(event.getStartTime())
                .endDateTime(event.getEndTime())
                .location(event.getLocation())
                .meetingLink(event.getMeetingLink())
                .timeZone(event.getTimezone() != null ? event.getTimezone() : "UTC")
                .build();
    }
}
