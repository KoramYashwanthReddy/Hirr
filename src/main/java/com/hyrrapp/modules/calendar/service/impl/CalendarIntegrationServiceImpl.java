package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.ics.IcsGenerationService;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarIntegrationServiceImpl implements CalendarIntegrationService {

    private final UserRepository userRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final CalendarProviderRegistry calendarProviderRegistry;
    private final TokenEncryptionService tokenEncryptionService;
    private final IcsGenerationService icsGenerationService;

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
    @Transactional(readOnly = true)
    public List<CalendarInfoResponse> listCalendars(Long connectionId, String userEmail) {
        User user = getUser(userEmail);
        CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));

        if (connection.getStatus() != CalendarConnectionStatus.CONNECTED) {
            throw new BadRequestException("Calendar connection is not in CONNECTED state");
        }

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
        String decryptedToken = tokenEncryptionService.decrypt(connection.getAccessToken());
        return providerService.listCalendars(decryptedToken);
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

        connection.setSelectedCalendarId(request.getCalendarId());
        if (request.getCalendarName() != null && !request.getCalendarName().isBlank()) {
            connection.setSelectedCalendarName(request.getCalendarName());
        }

        CalendarConnection saved = calendarConnectionRepository.save(connection);
        log.info("Selected calendar updated to '{}' for connection ID: {}", request.getCalendarId(), connectionId);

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
                .filter(c -> c.getStatus() == CalendarConnectionStatus.CONNECTED)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No active calendar connection found. Please connect a calendar provider first."));

        CalendarProviderService providerService = calendarProviderRegistry.getProvider(connection.getProvider());
        String decryptedToken = tokenEncryptionService.decrypt(connection.getAccessToken());
        CalendarEventPayload payload = buildPayload(interview);

        ExternalCalendarEvent eventMapping = externalCalendarEventRepository
                .findByInterviewIdAndUserId(interviewId, user.getId())
                .orElseGet(() -> ExternalCalendarEvent.builder()
                        .user(user)
                        .interview(interview)
                        .calendarConnection(connection)
                        .provider(connection.getProvider())
                        .externalCalendarId(connection.getSelectedCalendarId())
                        .build());

        eventMapping.setLastSyncAttemptAt(LocalDateTime.now());

        try {
            if (eventMapping.getExternalEventId() != null && !eventMapping.getExternalEventId().isBlank()) {
                providerService.updateEvent(decryptedToken, connection.getSelectedCalendarId(),
                        eventMapping.getExternalEventId(), payload);
            } else {
                String externalEventId = providerService.createEvent(decryptedToken,
                        connection.getSelectedCalendarId(), payload);
                eventMapping.setExternalEventId(externalEventId);
            }
            eventMapping.setSyncStatus(CalendarSyncStatus.SYNCED);
            eventMapping.setLastSyncedAt(LocalDateTime.now());
            eventMapping.setFailureReason(null);
            connection.setLastSyncedAt(LocalDateTime.now());
            calendarConnectionRepository.save(connection);
        } catch (Exception ex) {
            log.error("Failed to sync interview ID: {} with external calendar: {}", interviewId, ex.getMessage());
            eventMapping.setSyncStatus(CalendarSyncStatus.FAILED);
            eventMapping.setFailureReason(ex.getMessage());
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
    @Transactional(readOnly = true)
    public String generateIcs(Long interviewId, String userEmail) {
        User user = getUser(userEmail);
        Interview interview = getOwnedInterview(interviewId, user.getId());
        return icsGenerationService.generateIcs(interview);
    }

    @Override
    @Transactional
    public void updateInterviewEvent(Interview interview) {
        if (interview == null || interview.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> events = externalCalendarEventRepository.findByInterviewId(interview.getId());
        for (ExternalCalendarEvent event : events) {
            if (event.getCalendarConnection() != null && event.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(event.getProvider());
                    String decryptedToken = tokenEncryptionService.decrypt(event.getCalendarConnection().getAccessToken());
                    CalendarEventPayload payload = buildPayload(interview);
                    providerService.updateEvent(decryptedToken, event.getExternalCalendarId(), event.getExternalEventId(), payload);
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
    public void cancelInterviewEvent(Interview interview) {
        if (interview == null || interview.getId() == null) {
            return;
        }

        List<ExternalCalendarEvent> events = externalCalendarEventRepository.findByInterviewId(interview.getId());
        for (ExternalCalendarEvent event : events) {
            if (event.getCalendarConnection() != null && event.getCalendarConnection().getStatus() == CalendarConnectionStatus.CONNECTED) {
                try {
                    CalendarProviderService providerService = calendarProviderRegistry.getProvider(event.getProvider());
                    String decryptedToken = tokenEncryptionService.decrypt(event.getCalendarConnection().getAccessToken());
                    providerService.deleteEvent(decryptedToken, event.getExternalCalendarId(), event.getExternalEventId());
                    event.setSyncStatus(CalendarSyncStatus.CANCELLED);
                    event.setLastSyncedAt(LocalDateTime.now());
                    externalCalendarEventRepository.save(event);
                } catch (Exception ex) {
                    log.error("Failed to auto-cancel calendar event for interview ID {}: {}", interview.getId(), ex.getMessage());
                }
            }
        }
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private Interview getOwnedInterview(Long interviewId, Long userId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with ID: " + interviewId));

        if (interview.getApplication() == null || interview.getApplication().getUser() == null
                || !interview.getApplication().getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Interview not found with ID: " + interviewId);
        }
        return interview;
    }

    private CalendarEventPayload buildPayload(Interview interview) {
        String company = interview.getApplication() != null && interview.getApplication().getCompanyName() != null
                ? interview.getApplication().getCompanyName()
                : "Company";
        String jobTitle = interview.getApplication() != null && interview.getApplication().getJobTitle() != null
                ? interview.getApplication().getJobTitle()
                : "Position";
        String round = interview.getRound() != null ? interview.getRound().name() : "INTERVIEW";

        String title = String.format("Interview — %s — %s (%s)", company, jobTitle, round);

        StringBuilder desc = new StringBuilder();
        desc.append("Company: ").append(company).append("\n");
        desc.append("Job Title: ").append(jobTitle).append("\n");
        desc.append("Round: ").append(round).append("\n");
        if (interview.getInterviewType() != null) {
            desc.append("Interview Type: ").append(interview.getInterviewType().name()).append("\n");
        }
        if (interview.getInterviewerName() != null && !interview.getInterviewerName().isBlank()) {
            desc.append("Interviewer: ").append(interview.getInterviewerName()).append("\n");
        }
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            desc.append("Meeting Link: ").append(interview.getMeetingLink()).append("\n");
        }
        if (interview.getNotes() != null && !interview.getNotes().isBlank()) {
            desc.append("Notes: ").append(interview.getNotes()).append("\n");
        }
        desc.append("\nManaged via HYRRAPP");

        LocalDateTime start = interview.getScheduledAt() != null ? interview.getScheduledAt() : LocalDateTime.now();
        int durationMinutes = interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60;
        LocalDateTime end = start.plusMinutes(durationMinutes);

        return CalendarEventPayload.builder()
                .title(title)
                .description(desc.toString())
                .startDateTime(start)
                .endDateTime(end)
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .timeZone("UTC")
                .build();
    }
}
