package com.hyrrapp.modules.calendar.mapper;

import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncHistoryDto;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarSyncHistory;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class CalendarMapper {

    private CalendarMapper() {
    }

    public static CalendarConnectionResponse toConnectionResponse(CalendarConnection connection) {
        if (connection == null) {
            return null;
        }

        return CalendarConnectionResponse.builder()
                .id(connection.getId())
                .provider(connection.getProvider())
                .providerAccountId(connection.getProviderAccountId())
                .status(connection.getStatus())
                .selectedCalendarId(connection.getSelectedCalendarId())
                .selectedCalendarName(connection.getSelectedCalendarName())
                .syncEnabled(connection.getSyncEnabled())
                .inboundSyncEnabled(connection.getInboundSyncEnabled())
                .syncIntervalMinutes(connection.getSyncIntervalMinutes())
                .lastSyncError(connection.getLastSyncError())
                .tokenExpiresAt(connection.getTokenExpiresAt())
                .lastSyncedAt(connection.getLastSyncedAt())
                .createdAt(connection.getCreatedAt())
                .build();
    }

    public static List<CalendarConnectionResponse> toConnectionResponseList(List<CalendarConnection> connections) {
        if (connections == null || connections.isEmpty()) {
            return Collections.emptyList();
        }

        return connections.stream()
                .map(CalendarMapper::toConnectionResponse)
                .collect(Collectors.toList());
    }

    public static CalendarSyncResponse toSyncResponse(ExternalCalendarEvent event) {
        if (event == null) {
            return null;
        }

        return CalendarSyncResponse.builder()
                .interviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                .eventId(event.getEvent() != null ? event.getEvent().getId() : null)
                .provider(event.getProvider())
                .externalEventId(event.getExternalEventId())
                .etag(event.getEtag())
                .syncDirection(event.getSyncDirection())
                .syncStatus(event.getSyncStatus())
                .lastSyncedAt(event.getLastSyncedAt())
                .failureReason(event.getFailureReason())
                .build();
    }

    public static CalendarSyncHistoryDto toSyncHistoryDto(CalendarSyncHistory history) {
        if (history == null) {
            return null;
        }

        return CalendarSyncHistoryDto.builder()
                .id(history.getId())
                .connectionId(history.getCalendarConnection() != null ? history.getCalendarConnection().getId() : null)
                .provider(history.getCalendarConnection() != null && history.getCalendarConnection().getProvider() != null
                        ? history.getCalendarConnection().getProvider().name() : null)
                .direction(history.getDirection())
                .status(history.getStatus())
                .eventsSynced(history.getEventsSynced())
                .eventsFailed(history.getEventsFailed())
                .errorMessage(history.getErrorMessage())
                .startedAt(history.getStartedAt())
                .completedAt(history.getCompletedAt())
                .build();
    }

    public static List<CalendarSyncHistoryDto> toSyncHistoryDtoList(List<CalendarSyncHistory> historyList) {
        if (historyList == null || historyList.isEmpty()) {
            return Collections.emptyList();
        }
        return historyList.stream()
                .map(CalendarMapper::toSyncHistoryDto)
                .collect(Collectors.toList());
    }

    public static com.hyrrapp.modules.calendar.dto.CalendarDto toCalendarDto(com.hyrrapp.modules.calendar.entity.Calendar calendar, Long eventCount) {
        if (calendar == null) {
            return null;
        }

        return com.hyrrapp.modules.calendar.dto.CalendarDto.builder()
                .id(calendar.getId())
                .name(calendar.getName())
                .description(calendar.getDescription())
                .scope(calendar.getScope())
                .ownerUserId(calendar.getOwnerUser() != null ? calendar.getOwnerUser().getId() : null)
                .ownerName(calendar.getOwnerUser() != null ? calendar.getOwnerUser().getName() : null)
                .companyId(calendar.getCompany() != null ? calendar.getCompany().getId() : null)
                .companyName(calendar.getCompany() != null ? calendar.getCompany().getName() : null)
                .timezone(calendar.getTimezone())
                .color(calendar.getColor())
                .isPrimary(calendar.isPrimary())
                .isActive(calendar.isActive())
                .eventCount(eventCount)
                .createdAt(calendar.getCreatedAt())
                .updatedAt(calendar.getUpdatedAt())
                .build();
    }

    public static com.hyrrapp.modules.calendar.dto.CalendarParticipantDto toParticipantDto(com.hyrrapp.modules.calendar.entity.CalendarParticipant participant) {
        if (participant == null) {
            return null;
        }

        return com.hyrrapp.modules.calendar.dto.CalendarParticipantDto.builder()
                .id(participant.getId())
                .eventId(participant.getEvent() != null ? participant.getEvent().getId() : null)
                .userId(participant.getUser() != null ? participant.getUser().getId() : null)
                .email(participant.getEmail())
                .name(participant.getName())
                .role(participant.getRole())
                .status(participant.getStatus())
                .invitedAt(participant.getInvitedAt())
                .respondedAt(participant.getRespondedAt())
                .build();
    }

    public static com.hyrrapp.modules.calendar.dto.CalendarEventDto toEventDto(com.hyrrapp.modules.calendar.entity.CalendarEvent event) {
        if (event == null) {
            return null;
        }
        List<com.hyrrapp.modules.calendar.dto.CalendarParticipantDto> participantDtos = event.getParticipants() != null
                ? event.getParticipants().stream().map(CalendarMapper::toParticipantDto).collect(Collectors.toList())
                : Collections.emptyList();
        return toEventDto(event, participantDtos);
    }

    public static com.hyrrapp.modules.calendar.dto.CalendarEventDto toEventDto(
            com.hyrrapp.modules.calendar.entity.CalendarEvent event,
            List<com.hyrrapp.modules.calendar.dto.CalendarParticipantDto> participantDtos
    ) {
        if (event == null) {
            return null;
        }

        return com.hyrrapp.modules.calendar.dto.CalendarEventDto.builder()
                .id(event.getId())
                .calendarId(event.getCalendar() != null ? event.getCalendar().getId() : null)
                .calendarName(event.getCalendar() != null ? event.getCalendar().getName() : null)
                .title(event.getTitle())
                .description(event.getDescription())
                .eventType(event.getEventType())
                .startTime(event.getStartTime())
                .endTime(event.getEndTime())
                .isAllDay(event.isAllDay())
                .timezone(event.getTimezone())
                .status(event.getStatus())
                .createdByUserId(event.getCreatedBy() != null ? event.getCreatedBy().getId() : null)
                .createdByName(event.getCreatedBy() != null ? event.getCreatedBy().getName() : null)
                .interviewId(event.getInterview() != null ? event.getInterview().getId() : null)
                .interviewRound(event.getInterview() != null ? event.getInterview().getRound() : null)
                .applicationId(event.getInterview() != null && event.getInterview().getApplication() != null ? event.getInterview().getApplication().getId() : null)
                .jobTitle(event.getInterview() != null && event.getInterview().getApplication() != null ? event.getInterview().getApplication().getJobTitle() : null)
                .companyName(event.getInterview() != null && event.getInterview().getApplication() != null ? event.getInterview().getApplication().getCompanyName() : null)
                .candidateName(event.getInterview() != null && event.getInterview().getApplication() != null && event.getInterview().getApplication().getUser() != null ? event.getInterview().getApplication().getUser().getName() : null)
                .candidateEmail(event.getInterview() != null && event.getInterview().getApplication() != null && event.getInterview().getApplication().getUser() != null ? event.getInterview().getApplication().getUser().getEmail() : null)
                .location(event.getLocation())
                .meetingLink(event.getMeetingLink())
                .meetingMode(event.getMeetingMode())
                .meetingProvider(event.getMeetingProvider())
                .meetingStatus(event.getMeetingStatus())
                .conferenceId(event.getConferenceId())
                .dialInNumber(event.getDialInNumber())
                .dialInPin(event.getDialInPin())
                .meetingInstructions(event.getMeetingInstructions())
                .providerError(event.getProviderError())
                .color(event.getColor() != null ? event.getColor() : (event.getCalendar() != null ? event.getCalendar().getColor() : "#4F46E5"))
                .idempotencyKey(event.getIdempotencyKey())
                .version(event.getVersion())
                .recurrencePattern(event.getRecurrencePattern())
                .recurrenceInterval(event.getRecurrenceInterval())
                .recurrenceEndDate(event.getRecurrenceEndDate())
                .recurrenceCount(event.getRecurrenceCount())
                .recurrenceDaysOfWeek(event.getRecurrenceDaysOfWeek())
                .monthlyPatternType(event.getMonthlyPatternType())
                .monthlyOrdinal(event.getMonthlyOrdinal())
                .monthlyDayOfWeek(event.getMonthlyDayOfWeek())
                .holidayPolicy(event.getHolidayPolicy())
                .isException(event.isException())
                .originalStartTime(event.getOriginalStartTime())
                .seriesId(event.getSeriesId())
                .parentEventId(event.getParentEventId())
                .isRecurring(event.isRecurring())
                .cancellationReason(event.getCancellationReason())
                .cancelledAt(event.getCancelledAt())
                .cancelledByUserId(event.getCancelledBy() != null ? event.getCancelledBy().getId() : null)
                .cancelledByName(event.getCancelledBy() != null ? event.getCancelledBy().getName() : null)
                .rescheduledCount(event.getRescheduledCount())
                .participants(participantDtos)
                .createdAt(event.getCreatedAt())
                .updatedAt(event.getUpdatedAt())
                .build();
    }

    public static com.hyrrapp.modules.calendar.dto.CalendarSyncConflictDto toConflictDto(com.hyrrapp.modules.calendar.entity.CalendarSyncConflict conflict) {
        if (conflict == null) {
            return null;
        }

        return com.hyrrapp.modules.calendar.dto.CalendarSyncConflictDto.builder()
                .id(conflict.getId())
                .connectionId(conflict.getCalendarConnection() != null ? conflict.getCalendarConnection().getId() : null)
                .userId(conflict.getUser() != null ? conflict.getUser().getId() : null)
                .eventId(conflict.getEvent() != null ? conflict.getEvent().getId() : null)
                .interviewId(conflict.getInterview() != null ? conflict.getInterview().getId() : null)
                .provider(conflict.getProvider())
                .externalCalendarId(conflict.getExternalCalendarId())
                .externalEventId(conflict.getExternalEventId())
                .conflictType(conflict.getConflictType())
                .conflictReason(conflict.getConflictReason())
                .internalData(conflict.getInternalData())
                .externalData(conflict.getExternalData())
                .resolutionStrategy(conflict.getResolutionStrategy())
                .resolutionStatus(conflict.getResolutionStatus())
                .resolvedByUserId(conflict.getResolvedBy() != null ? conflict.getResolvedBy().getId() : null)
                .resolvedAt(conflict.getResolvedAt())
                .resolutionNotes(conflict.getResolutionNotes())
                .createdAt(conflict.getCreatedAt())
                .updatedAt(conflict.getUpdatedAt())
                .build();
    }

    public static List<com.hyrrapp.modules.calendar.dto.CalendarSyncConflictDto> toConflictDtoList(List<com.hyrrapp.modules.calendar.entity.CalendarSyncConflict> conflicts) {
        if (conflicts == null || conflicts.isEmpty()) {
            return Collections.emptyList();
        }
        return conflicts.stream()
                .map(CalendarMapper::toConflictDto)
                .collect(Collectors.toList());
    }
}
