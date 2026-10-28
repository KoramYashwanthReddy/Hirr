package com.hyrrapp.modules.calendar.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarSyncConflictDto;
import com.hyrrapp.modules.calendar.dto.ConflictSummaryDto;
import com.hyrrapp.modules.calendar.dto.OAuthTokenResult;
import com.hyrrapp.modules.calendar.dto.ResolveConflictRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarSyncConflictRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarConflictReconciliationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarConflictReconciliationServiceImpl implements CalendarConflictReconciliationService {

    private final CalendarSyncConflictRepository conflictRepository;
    private final ExternalCalendarEventRepository externalCalendarEventRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarConnectionRepository calendarConnectionRepository;
    private final UserRepository userRepository;
    private final CalendarProviderRegistry calendarProviderRegistry;
    private final CalendarSecurityAuditService auditService;
    private final TokenEncryptionService tokenEncryptionService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public Optional<CalendarSyncConflict> detectEventConflict(
            ExternalCalendarEvent mapping,
            CalendarEvent internalEvent,
            CalendarEventPayload externalPayload
    ) {
        if (mapping == null || internalEvent == null || externalPayload == null) {
            return Optional.empty();
        }

        // 1. Time divergence conflict check
        boolean startMismatch = externalPayload.getStartDateTime() != null
                && !externalPayload.getStartDateTime().equals(internalEvent.getStartTime());
        boolean endMismatch = externalPayload.getEndDateTime() != null
                && !externalPayload.getEndDateTime().equals(internalEvent.getEndTime());

        if (startMismatch || endMismatch) {
            String reason = String.format("Time conflict: External schedule is [%s - %s] while HirrApp is [%s - %s]",
                    externalPayload.getStartDateTime(), externalPayload.getEndDateTime(),
                    internalEvent.getStartTime(), internalEvent.getEndTime());

            return Optional.of(createAndSaveConflict(
                    mapping,
                    internalEvent,
                    null,
                    ConflictType.TIME_MODIFIED,
                    reason,
                    serializeInternalEvent(internalEvent),
                    serializeExternalPayload(externalPayload)
            ));
        }

        // 2. Status mismatch check (e.g. cancelled externally)
        if ("cancelled".equalsIgnoreCase(externalPayload.getStatus()) && internalEvent.getStatus() != CalendarEventStatus.CANCELLED) {
            String reason = "Status conflict: External provider marked event as cancelled while internal event is active.";
            return Optional.of(createAndSaveConflict(
                    mapping,
                    internalEvent,
                    null,
                    ConflictType.STATUS_MISMATCH,
                    reason,
                    serializeInternalEvent(internalEvent),
                    serializeExternalPayload(externalPayload)
            ));
        }

        // 3. Concurrent modification via ETag mismatch
        if (mapping.getEtag() != null && externalPayload.getEtag() != null && !mapping.getEtag().equals(externalPayload.getEtag())) {
            // If titles or descriptions changed concurrently
            boolean titleChanged = externalPayload.getTitle() != null && !externalPayload.getTitle().equals(internalEvent.getTitle());
            if (titleChanged) {
                String reason = String.format("Concurrent modification: External title '%s' diverged from internal title '%s'",
                        externalPayload.getTitle(), internalEvent.getTitle());
                return Optional.of(createAndSaveConflict(
                        mapping,
                        internalEvent,
                        null,
                        ConflictType.CONCURRENT_MODIFICATION,
                        reason,
                        serializeInternalEvent(internalEvent),
                        serializeExternalPayload(externalPayload)
                ));
            }
        }

        return Optional.empty();
    }

    @Override
    @Transactional
    public Optional<CalendarSyncConflict> detectInterviewConflict(
            ExternalCalendarEvent mapping,
            Interview internalInterview,
            CalendarEventPayload externalPayload
    ) {
        if (mapping == null || internalInterview == null || externalPayload == null) {
            return Optional.empty();
        }

        // Authoritative Recruitment Rule:
        // Candidates and interview status belong to HirrApp. External time changes are conflicts.
        boolean startMismatch = externalPayload.getStartDateTime() != null
                && !externalPayload.getStartDateTime().equals(internalInterview.getScheduledAt());

        if (startMismatch) {
            String reason = String.format("Recruitment schedule conflict: External calendar modified interview time to [%s] while HirrApp interview is scheduled at [%s]. Candidate interview preserved.",
                    externalPayload.getStartDateTime(), internalInterview.getScheduledAt());

            return Optional.of(createAndSaveConflict(
                    mapping,
                    null,
                    internalInterview,
                    ConflictType.TIME_MODIFIED,
                    reason,
                    serializeInternalInterview(internalInterview),
                    serializeExternalPayload(externalPayload)
            ));
        }

        if ("cancelled".equalsIgnoreCase(externalPayload.getStatus())) {
            String reason = "Recruitment interview cancelled on external provider calendar. Retaining interview in HirrApp for recruiter review.";
            return Optional.of(createAndSaveConflict(
                    mapping,
                    null,
                    internalInterview,
                    ConflictType.STATUS_MISMATCH,
                    reason,
                    serializeInternalInterview(internalInterview),
                    serializeExternalPayload(externalPayload)
            ));
        }

        return Optional.empty();
    }

    @Override
    @Transactional
    public Optional<CalendarSyncConflict> recordExternalDeletionConflict(ExternalCalendarEvent mapping) {
        if (mapping == null) return Optional.empty();

        String reason = mapping.getInterview() != null
                ? "Authoritative protection: Interview event was deleted on external calendar but retained in HirrApp."
                : "Calendar event was deleted on external calendar but retained in HirrApp for user resolution.";

        CalendarSyncConflict conflict = createAndSaveConflict(
                mapping,
                mapping.getEvent(),
                mapping.getInterview(),
                ConflictType.EVENT_DELETED_EXTERNALLY,
                reason,
                mapping.getInterview() != null ? serializeInternalInterview(mapping.getInterview()) : serializeInternalEvent(mapping.getEvent()),
                "{\"externalStatus\": \"DELETED\"}"
        );

        return Optional.of(conflict);
    }

    @Override
    @Transactional
    public CalendarSyncConflictDto resolveConflict(Long conflictId, ResolveConflictRequest request, String userEmail) {
        User user = getUser(userEmail);
        CalendarSyncConflict conflict = conflictRepository.findByIdAndUserId(conflictId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Sync conflict not found with ID: " + conflictId));

        if (conflict.getResolutionStatus() == ConflictResolutionStatus.RESOLVED) {
            throw new BadRequestException("Conflict is already resolved.");
        }

        ConflictResolutionStrategy strategy = request.getResolutionStrategy();
        log.info("Resolving calendar sync conflict {} with strategy: {}", conflictId, strategy);

        switch (strategy) {
            case KEEP_HIRRAPP -> applyKeepHirrapp(conflict);
            case APPLY_EXTERNAL -> applyExternalChanges(conflict);
            case DISCARD_EXTERNAL -> discardExternalChanges(conflict);
            default -> log.info("Applying custom/manual resolution for conflict {}", conflictId);
        }

        conflict.setResolutionStrategy(strategy);
        conflict.setResolutionStatus(ConflictResolutionStatus.RESOLVED);
        conflict.setResolvedBy(user);
        conflict.setResolvedAt(LocalDateTime.now());
        conflict.setResolutionNotes(request.getResolutionNotes());

        CalendarSyncConflict saved = conflictRepository.save(conflict);

        // Record audit
        auditService.recordAuditEvent(
                conflict.getUser().getEmail(),
                conflict.getUser().getRole() != null ? conflict.getUser().getRole().name() : "USER",
                "CONFLICT_RESOLVED",
                "CALENDAR_SYNC_CONFLICT",
                String.valueOf(conflictId),
                "ALLOWED",
                "MEDIUM",
                String.format("Resolved conflict %d with strategy %s", conflictId, strategy)
        );

        return CalendarMapper.toConflictDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CalendarSyncConflictDto> listConflicts(String userEmail, ConflictResolutionStatus status, Pageable pageable) {
        User user = getUser(userEmail);
        ConflictResolutionStatus targetStatus = (status == ConflictResolutionStatus.UNRESOLVED)
                ? ConflictResolutionStatus.PENDING
                : status;
        Page<CalendarSyncConflict> page = (targetStatus != null)
                ? conflictRepository.findByUserIdAndResolutionStatus(user.getId(), targetStatus, pageable)
                : conflictRepository.findByUserId(user.getId(), pageable);

        return page.map(CalendarMapper::toConflictDto);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarSyncConflictDto getConflict(Long conflictId, String userEmail) {
        User user = getUser(userEmail);
        CalendarSyncConflict conflict = conflictRepository.findByIdAndUserId(conflictId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Sync conflict not found with ID: " + conflictId));
        return CalendarMapper.toConflictDto(conflict);
    }

    @Override
    @Transactional(readOnly = true)
    public ConflictSummaryDto getConflictSummary(String userEmail) {
        User user = getUser(userEmail);
        long pending = conflictRepository.countByUserIdAndResolutionStatus(user.getId(), ConflictResolutionStatus.PENDING);
        long resolved = conflictRepository.countByUserIdAndResolutionStatus(user.getId(), ConflictResolutionStatus.RESOLVED);
        List<CalendarSyncConflict> latest = conflictRepository
                .findTop10ByUserIdAndResolutionStatusOrderByCreatedAtDesc(user.getId(), ConflictResolutionStatus.PENDING);

        return ConflictSummaryDto.builder()
                .totalPending(pending)
                .totalResolved(resolved)
                .latestConflicts(CalendarMapper.toConflictDtoList(latest))
                .build();
    }

    private void applyKeepHirrapp(CalendarSyncConflict conflict) {
        // Push internal event/interview to external calendar to overwrite external modification
        try {
            CalendarConnection conn = conflict.getCalendarConnection();
            if (conn.getStatus() == CalendarConnectionStatus.CONNECTED) {
                CalendarProviderService providerService = calendarProviderRegistry.getProvider(conflict.getProvider());
                String accessToken = getValidAccessToken(conn, providerService);

                if (conflict.getEvent() != null && conflict.getExternalEventId() != null) {
                    CalendarEventPayload payload = CalendarEventPayload.builder()
                            .title(conflict.getEvent().getTitle())
                            .description(conflict.getEvent().getDescription())
                            .startDateTime(conflict.getEvent().getStartTime())
                            .endDateTime(conflict.getEvent().getEndTime())
                            .location(conflict.getEvent().getLocation())
                            .timeZone(conflict.getEvent().getTimezone())
                            .build();
                    providerService.updateEvent(accessToken, conflict.getExternalCalendarId(), conflict.getExternalEventId(), payload);
                } else if (conflict.getInterview() != null && conflict.getExternalEventId() != null) {
                    Interview interview = conflict.getInterview();
                    LocalDateTime start = interview.getScheduledAt();
                    LocalDateTime end = start.plusMinutes(interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60);
                    CalendarEventPayload payload = CalendarEventPayload.builder()
                            .title("Interview: " + (interview.getApplication() != null && interview.getApplication().getJobTitle() != null ? interview.getApplication().getJobTitle() : "Candidate Round"))
                            .description("Recruitment round for HirrApp")
                            .startDateTime(start)
                            .endDateTime(end)
                            .build();
                    providerService.updateEvent(accessToken, conflict.getExternalCalendarId(), conflict.getExternalEventId(), payload);
                }

                // Restore mapping to SYNCED
                Optional<ExternalCalendarEvent> mappingOpt = externalCalendarEventRepository
                        .findByCalendarConnectionIdAndExternalEventId(conn.getId(), conflict.getExternalEventId());
                if (mappingOpt.isPresent()) {
                    ExternalCalendarEvent mapping = mappingOpt.get();
                    mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                    mapping.setLastSyncedAt(LocalDateTime.now());
                    externalCalendarEventRepository.save(mapping);
                }
            }
        } catch (Exception ex) {
            log.error("Failed to push HirrApp state to external calendar during KEEP_HIRRAPP: {}", ex.getMessage());
        }
    }

    private void applyExternalChanges(CalendarSyncConflict conflict) {
        // Parse external payload from conflict data and update internal event
        try {
            if (conflict.getExternalData() != null) {
                String extData = conflict.getExternalData().trim();
                if (extData.startsWith("{")) {
                    Map<String, Object> data = objectMapper.readValue(extData, Map.class);
                    String startStr = (String) data.get("startDateTime");
                    String endStr = (String) data.get("endDateTime");

                    if (conflict.getEvent() != null && startStr != null && endStr != null) {
                        CalendarEvent event = conflict.getEvent();
                        event.setStartTime(LocalDateTime.parse(startStr));
                        event.setEndTime(LocalDateTime.parse(endStr));
                        calendarEventRepository.save(event);
                    } else if (conflict.getInterview() != null && startStr != null) {
                        Interview interview = conflict.getInterview();
                        interview.setScheduledAt(LocalDateTime.parse(startStr));
                        interviewRepository.save(interview);
                    }
                }

                // Update mapping status to SYNCED
                Optional<ExternalCalendarEvent> mappingOpt = externalCalendarEventRepository
                        .findByCalendarConnectionIdAndExternalEventId(conflict.getCalendarConnection().getId(), conflict.getExternalEventId());
                if (mappingOpt.isPresent()) {
                    ExternalCalendarEvent mapping = mappingOpt.get();
                    mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
                    mapping.setLastSyncedAt(LocalDateTime.now());
                    externalCalendarEventRepository.save(mapping);
                }
            }
        } catch (Exception ex) {
            log.error("Failed to apply external change to internal entity during APPLY_EXTERNAL: {}", ex.getMessage());
            throw new BadRequestException("Failed to apply external changes: " + ex.getMessage());
        }
    }

    private void discardExternalChanges(CalendarSyncConflict conflict) {
        // Dismiss external update; mark mapping as SYNCED with current etag
        Optional<ExternalCalendarEvent> mappingOpt = externalCalendarEventRepository
                .findByCalendarConnectionIdAndExternalEventId(conflict.getCalendarConnection().getId(), conflict.getExternalEventId());
        if (mappingOpt.isPresent()) {
            ExternalCalendarEvent mapping = mappingOpt.get();
            mapping.setSyncStatus(CalendarSyncStatus.SYNCED);
            mapping.setLastSyncedAt(LocalDateTime.now());
            externalCalendarEventRepository.save(mapping);
        }
    }

    private CalendarSyncConflict createAndSaveConflict(
            ExternalCalendarEvent mapping,
            CalendarEvent event,
            Interview interview,
            ConflictType conflictType,
            String reason,
            String internalData,
            String externalData
    ) {
        List<CalendarSyncConflict> existingList = event != null
                ? conflictRepository.findByEventIdAndResolutionStatus(event.getId(), ConflictResolutionStatus.PENDING)
                : (interview != null ? conflictRepository.findByInterviewIdAndResolutionStatus(interview.getId(), ConflictResolutionStatus.PENDING) : List.of());

        CalendarSyncConflict conflict;
        if (!existingList.isEmpty()) {
            conflict = existingList.get(0);
            conflict.setConflictType(conflictType);
            conflict.setConflictReason(reason);
            conflict.setInternalData(internalData);
            conflict.setExternalData(externalData);
        } else {
            conflict = CalendarSyncConflict.builder()
                    .calendarConnection(mapping.getCalendarConnection())
                    .user(mapping.getUser())
                    .event(event)
                    .interview(interview)
                    .provider(mapping.getProvider())
                    .externalCalendarId(mapping.getExternalCalendarId())
                    .externalEventId(mapping.getExternalEventId())
                    .conflictType(conflictType)
                    .conflictReason(reason)
                    .internalData(internalData)
                    .externalData(externalData)
                    .resolutionStrategy(ConflictResolutionStrategy.UNRESOLVED)
                    .resolutionStatus(ConflictResolutionStatus.PENDING)
                    .build();
        }

        CalendarSyncConflict saved = conflictRepository.save(conflict);

        // Update mapping sync status to FAILED or CONFLICT
        mapping.setSyncStatus(CalendarSyncStatus.FAILED);
        mapping.setFailureReason("Conflict detected: " + reason);
        externalCalendarEventRepository.save(mapping);

        // Audit log
        auditService.recordAuditEvent(
                mapping.getUser().getEmail(),
                mapping.getUser().getRole() != null ? mapping.getUser().getRole().name() : "USER",
                "CONFLICT_DETECTED",
                "CALENDAR_SYNC_CONFLICT",
                String.valueOf(conflict.getId()),
                "ALLOWED",
                "MEDIUM",
                reason
        );

        return saved;
    }

    private String serializeInternalEvent(CalendarEvent event) {
        if (event == null) return null;
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("id", event.getId());
            map.put("title", event.getTitle());
            map.put("startTime", event.getStartTime() != null ? event.getStartTime().toString() : null);
            map.put("endTime", event.getEndTime() != null ? event.getEndTime().toString() : null);
            map.put("status", event.getStatus() != null ? event.getStatus().name() : null);
            map.put("location", event.getLocation());
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"title\": \"" + event.getTitle() + "\"}";
        }
    }

    private String serializeInternalInterview(Interview interview) {
        if (interview == null) return null;
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("id", interview.getId());
            map.put("scheduledAt", interview.getScheduledAt() != null ? interview.getScheduledAt().toString() : null);
            map.put("durationMinutes", interview.getDurationMinutes());
            map.put("status", interview.getStatus() != null ? interview.getStatus().name() : null);
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"interviewId\": " + interview.getId() + "}";
        }
    }

    private String serializeExternalPayload(CalendarEventPayload payload) {
        if (payload == null) return null;
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("title", payload.getTitle());
            map.put("startDateTime", payload.getStartDateTime() != null ? payload.getStartDateTime().toString() : null);
            map.put("endDateTime", payload.getEndDateTime() != null ? payload.getEndDateTime().toString() : null);
            map.put("status", payload.getStatus());
            map.put("etag", payload.getEtag());
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{\"title\": \"" + payload.getTitle() + "\"}";
        }
    }

    private String getValidAccessToken(CalendarConnection connection, CalendarProviderService providerService) {
        if (connection.getTokenExpiresAt() != null
                && connection.getTokenExpiresAt().isBefore(LocalDateTime.now().plusMinutes(5))
                && connection.getRefreshToken() != null) {
            try {
                String decryptedRefresh = tokenEncryptionService.decrypt(connection.getRefreshToken());
                OAuthTokenResult refreshResult = providerService.refreshAccessToken(decryptedRefresh);
                if (refreshResult != null && refreshResult.getAccessToken() != null) {
                    connection.setAccessToken(tokenEncryptionService.encrypt(refreshResult.getAccessToken()));
                    if (refreshResult.getExpiresInSeconds() != null) {
                        connection.setTokenExpiresAt(LocalDateTime.now().plusSeconds(refreshResult.getExpiresInSeconds()));
                    }
                    calendarConnectionRepository.save(connection);
                    return refreshResult.getAccessToken();
                }
            } catch (Exception e) {
                log.error("Failed to refresh token during conflict resolution: {}", e.getMessage());
            }
        }
        return tokenEncryptionService.decrypt(connection.getAccessToken());
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }
}
