package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.improvement.dto.CoachingSessionDto;
import com.hyrrapp.modules.support.improvement.dto.CompleteCoachingRequest;
import com.hyrrapp.modules.support.improvement.dto.ScheduleCoachingRequest;
import com.hyrrapp.modules.support.improvement.entity.CoachingSessionEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementPlanEntity;
import com.hyrrapp.modules.support.improvement.repository.CoachingSessionRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementAuditEventRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementPlanRepository;
import com.hyrrapp.modules.support.improvement.service.AgentCoachingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentCoachingServiceImpl implements AgentCoachingService {

    private final CoachingSessionRepository sessionRepository;
    private final ImprovementPlanRepository planRepository;
    private final ImprovementAuditEventRepository auditEventRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public CoachingSessionDto scheduleSession(ScheduleCoachingRequest request, UserPrincipal principal) {
        Long coachId = principal != null ? principal.getId() : 1L;
        String coachName = principal != null ? principal.getUsername() : "Coach";

        if (request.getScheduledEndTime().isBefore(request.getScheduledStartTime())) {
            throw new IllegalArgumentException("scheduledEndTime cannot be before scheduledStartTime.");
        }

        ImprovementPlanEntity plan = null;
        if (request.getPlanId() != null && !request.getPlanId().isBlank()) {
            plan = planRepository.findByPlanId(request.getPlanId()).orElse(null);
        }

        String sessionId = "CS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        CoachingSessionEntity entity = CoachingSessionEntity.builder()
                .sessionId(sessionId)
                .plan(plan)
                .coachId(coachId)
                .agentId(request.getAgentId())
                .sessionTitle(request.getSessionTitle())
                .sessionType(request.getSessionType().toUpperCase())
                .scheduledStartTime(request.getScheduledStartTime())
                .scheduledEndTime(request.getScheduledEndTime())
                .timezone(request.getTimezone() != null ? request.getTimezone() : "UTC")
                .status("SCHEDULED")
                .agenda(request.getAgenda())
                .privateNotes(request.getPrivateNotes())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        CoachingSessionEntity saved = sessionRepository.save(entity);

        recordAudit("COACHING", sessionId, "COACHING_SCHEDULED", coachId, coachName,
                "Scheduled coaching session: " + entity.getSessionTitle() + " with agent " + request.getAgentId());

        sendNotification(request.getAgentId(), "Support Coaching Session Scheduled",
                "Coaching session '" + entity.getSessionTitle() + "' scheduled for " + entity.getScheduledStartTime(), sessionId);

        return toDto(saved, true);
    }

    @Override
    @Transactional
    public CoachingSessionDto rescheduleSession(String sessionId, LocalDateTime newStart, LocalDateTime newEnd, String reason, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        CoachingSessionEntity entity = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Coaching session not found: " + sessionId));

        if ("COMPLETED".equals(entity.getStatus()) || "CANCELLED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot reschedule a completed or cancelled coaching session.");
        }

        if (newEnd.isBefore(newStart)) {
            throw new IllegalArgumentException("newEnd cannot be before newStart.");
        }

        entity.setScheduledStartTime(newStart);
        entity.setScheduledEndTime(newEnd);
        entity.setStatus("RESCHEDULED");
        entity.setRescheduleReason(reason);
        entity.setUpdatedAt(LocalDateTime.now());
        CoachingSessionEntity saved = sessionRepository.save(entity);

        recordAudit("COACHING", sessionId, "COACHING_RESCHEDULED", actorId, actorName,
                "Rescheduled coaching session to " + newStart + ": " + reason);

        sendNotification(entity.getAgentId(), "Support Coaching Session Rescheduled",
                "Coaching session '" + entity.getSessionTitle() + "' rescheduled to " + newStart + ". Reason: " + reason, sessionId);

        return toDto(saved, canViewPrivateNotes(principal, entity));
    }

    @Override
    @Transactional
    public CoachingSessionDto cancelSession(String sessionId, String reason, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        CoachingSessionEntity entity = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Coaching session not found: " + sessionId));

        if ("COMPLETED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot cancel an already completed coaching session.");
        }

        entity.setStatus("CANCELLED");
        entity.setCancellationReason(reason != null ? reason : "Cancelled by supervisor");
        entity.setUpdatedAt(LocalDateTime.now());
        CoachingSessionEntity saved = sessionRepository.save(entity);

        recordAudit("COACHING", sessionId, "COACHING_CANCELLED", actorId, actorName,
                "Cancelled coaching session: " + reason);

        sendNotification(entity.getAgentId(), "Support Coaching Session Cancelled",
                "Coaching session '" + entity.getSessionTitle() + "' was cancelled. Reason: " + reason, sessionId);

        return toDto(saved, canViewPrivateNotes(principal, entity));
    }

    @Override
    @Transactional
    public CoachingSessionDto completeSession(String sessionId, CompleteCoachingRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        CoachingSessionEntity entity = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Coaching session not found: " + sessionId));

        if ("CANCELLED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot complete a cancelled coaching session.");
        }

        if (request.getPrivateNotes() != null) entity.setPrivateNotes(request.getPrivateNotes());
        entity.setAgentVisibleNotes(request.getAgentVisibleNotes());
        entity.setAgreedActions(request.getAgreedActions());
        entity.setFollowUpDate(request.getFollowUpDate());
        entity.setOutcomeSummary(request.getOutcomeSummary());
        entity.setStatus("COMPLETED");
        entity.setUpdatedAt(LocalDateTime.now());
        CoachingSessionEntity saved = sessionRepository.save(entity);

        recordAudit("COACHING", sessionId, "COACHING_COMPLETED", actorId, actorName,
                "Completed coaching session with outcome: " + request.getOutcomeSummary());

        sendNotification(entity.getAgentId(), "Support Coaching Session Completed",
                "Coaching session '" + entity.getSessionTitle() + "' marked completed. Check your workspace for agreed action items.", sessionId);

        return toDto(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CoachingSessionDto getSession(String sessionId, UserPrincipal principal) {
        CoachingSessionEntity entity = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Coaching session not found: " + sessionId));

        boolean allowPrivate = canViewPrivateNotes(principal, entity);
        return toDto(entity, allowPrivate);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CoachingSessionDto> searchSessions(Long coachId, Long agentId, String status, Pageable pageable, UserPrincipal principal) {
        return sessionRepository.searchSessions(coachId, agentId, status, pageable)
                .map(e -> toDto(e, canViewPrivateNotes(principal, e)));
    }

    private boolean canViewPrivateNotes(UserPrincipal principal, CoachingSessionEntity entity) {
        if (principal == null) return false;
        // Coach or admin can view private notes
        if (principal.getId().equals(entity.getCoachId())) return true;
        return principal.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                a.getAuthority().equals("ROLE_ADMIN") ||
                a.getAuthority().equals("ROLE_SUPPORT_ADMIN") ||
                a.getAuthority().equals("ROLE_SUPPORT_MANAGER"));
    }

    private CoachingSessionDto toDto(CoachingSessionEntity e, boolean includePrivateNotes) {
        if (e == null) return null;
        return CoachingSessionDto.builder()
                .sessionId(e.getSessionId())
                .planId(e.getPlan() != null ? e.getPlan().getPlanId() : null)
                .coachId(e.getCoachId())
                .agentId(e.getAgentId())
                .sessionTitle(e.getSessionTitle())
                .sessionType(e.getSessionType())
                .scheduledStartTime(e.getScheduledStartTime())
                .scheduledEndTime(e.getScheduledEndTime())
                .timezone(e.getTimezone())
                .status(e.getStatus())
                .agenda(e.getAgenda())
                .privateNotes(includePrivateNotes ? e.getPrivateNotes() : null) // Strictly redacted if not authorized
                .agentVisibleNotes(e.getAgentVisibleNotes())
                .agreedActions(e.getAgreedActions())
                .followUpDate(e.getFollowUpDate())
                .cancellationReason(e.getCancellationReason())
                .rescheduleReason(e.getRescheduleReason())
                .outcomeSummary(e.getOutcomeSummary())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String summary) {
        try {
            ImprovementAuditEventEntity event = ImprovementAuditEventEntity.builder()
                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .actorId(actorId)
                    .actorName(actorName)
                    .summary(summary)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Failed to record QIP audit event: {}", ex.getMessage());
        }
    }

    private void sendNotification(Long userId, String title, String message, String sessionId) {
        try {
            if (notificationService != null && userId != null) {
                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(userId)
                        .type(NotificationType.GENERAL)
                        .title(title)
                        .message(message)
                        .idempotencyKey("QIP-COACH-" + sessionId + "-" + System.currentTimeMillis())
                        .build();
                notificationService.createNotification(cmd);
            }
        } catch (Exception ex) {
            log.warn("Failed to send notification for coaching session {}: {}", sessionId, ex.getMessage());
        }
    }
}

