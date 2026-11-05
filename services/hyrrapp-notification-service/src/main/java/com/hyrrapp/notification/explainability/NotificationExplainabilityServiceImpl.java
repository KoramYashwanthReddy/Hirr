package com.hyrrapp.notification.explainability;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.decision.NotificationDecisionAudit;
import com.hyrrapp.notification.decision.NotificationDecisionAuditRepository;
import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.decision.NotificationDecisionReasonCode;
import com.hyrrapp.notification.decision.NotificationDecisionResult;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.feedback.NotificationFeedbackRepository;
import com.hyrrapp.notification.feedback.NotificationFeedbackResponse;
import com.hyrrapp.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationExplainabilityServiceImpl implements NotificationExplainabilityService {

    private final NotificationDecisionAuditRepository decisionAuditRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationFeedbackRepository feedbackRepository;

    @Override
    @Transactional
    public NotificationDecisionAudit recordDecisionAudit(
            NotificationDecisionResult decision,
            Long notificationId,
            Long tenantId,
            Long userId,
            String eventType) {
        if (decision == null) {
            return null;
        }

        String channelsStr = decision.getSelectedChannels() != null
                ? decision.getSelectedChannels().stream().map(Enum::name).collect(Collectors.joining(","))
                : "";

        String suppressedStr = decision.getSuppressedChannels() != null
                ? decision.getSuppressedChannels().entrySet().stream()
                .map(e -> e.getKey().name() + ": " + e.getValue())
                .collect(Collectors.joining("; "))
                : "";

        String deferredStr = decision.getDeferredChannels() != null
                ? decision.getDeferredChannels().entrySet().stream()
                .map(e -> e.getKey().name() + ": " + e.getValue())
                .collect(Collectors.joining("; "))
                : "";

        String reasonsStr = decision.getReasonCodes() != null
                ? decision.getReasonCodes().stream().map(Enum::name).collect(Collectors.joining(","))
                : "";

        NotificationDecisionReasonCode primaryReason = null;
        if (decision.getReasonCodes() != null && !decision.getReasonCodes().isEmpty()) {
            primaryReason = decision.getReasonCodes().get(0);
        }

        NotificationDecisionAudit audit = NotificationDecisionAudit.builder()
                .decisionId(decision.getDecisionId() != null ? decision.getDecisionId() : "dec-" + UUID.randomUUID())
                .notificationId(notificationId)
                .tenantId(tenantId)
                .userId(userId)
                .eventType(eventType)
                .outcome(decision.getOutcome() != null ? decision.getOutcome() : NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                .effectivePriority(decision.getEffectivePriority())
                .selectedChannels(channelsStr)
                .suppressedChannels(suppressedStr)
                .deferredChannels(deferredStr)
                .reasonCodes(reasonsStr)
                .primaryReasonCode(primaryReason)
                .explanation(decision.getExplanation())
                .matchedPolicyKey(decision.getMatchedPolicyKey())
                .matchedPolicyVersion(decision.getMatchedPolicyVersion())
                .correlationId(decision.getCorrelationId())
                .idempotencyKey(decision.getIdempotencyKey())
                .fallbackApplied(decision.isFallbackApplied())
                .dryRun(decision.isDryRun())
                .evaluatedAt(decision.getDecisionTimestamp() != null ? decision.getDecisionTimestamp() : LocalDateTime.now())
                .build();

        NotificationDecisionAudit saved = decisionAuditRepository.save(audit);
        log.info("Persisted notification decision audit [id={}, decisionId={}, outcome={}]",
                saved.getId(), saved.getDecisionId(), saved.getOutcome());
        return saved;
    }

    @Override
    @Transactional
    public void linkDecisionToNotification(String decisionId, Long notificationId) {
        if (decisionId == null || notificationId == null) {
            return;
        }
        decisionAuditRepository.findByDecisionId(decisionId).ifPresent(audit -> {
            audit.setNotificationId(notificationId);
            decisionAuditRepository.save(audit);
            log.info("Linked decision audit {} to notification ID {}", decisionId, notificationId);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationExplanationResponse getExplanationForRecipient(Long notificationId, Long userId, Long tenantId) {
        if (notificationId == null || userId == null) {
            throw new IllegalArgumentException("notificationId and userId are required");
        }

        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", notificationId));

        // Enforce user authorization
        if (!notification.getUserId().equals(userId)) {
            log.warn("Access denied: User {} requested explanation for notification {} belonging to user {}",
                    userId, notificationId, notification.getUserId());
            throw new AccessDeniedException("You are not authorized to inspect this notification's explanation");
        }

        // Enforce tenant boundary
        if (tenantId != null && notification.getTenantId() != null && !tenantId.equals(notification.getTenantId())) {
            throw new AccessDeniedException("Tenant isolation violation: notification belongs to another company");
        }

        Optional<NotificationDecisionAudit> auditOpt = decisionAuditRepository.findByNotificationId(notificationId);

        NotificationDecisionOutcome outcome = auditOpt.map(NotificationDecisionAudit::getOutcome)
                .orElse(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE);

        Set<NotificationChannel> selectedChannels = new LinkedHashSet<>();
        if (auditOpt.isPresent() && auditOpt.get().getSelectedChannels() != null && !auditOpt.get().getSelectedChannels().isBlank()) {
            for (String ch : auditOpt.get().getSelectedChannels().split(",")) {
                try {
                    selectedChannels.add(NotificationChannel.valueOf(ch.trim()));
                } catch (IllegalArgumentException ignored) {}
            }
        } else {
            selectedChannels.add(notification.getChannel() != null ? notification.getChannel() : NotificationChannel.IN_APP);
        }

        boolean quietHours = auditOpt.map(a -> a.getReasonCodes() != null && a.getReasonCodes().contains("DEFERRED_QUIET_HOURS")).orElse(false);
        boolean fallback = auditOpt.map(NotificationDecisionAudit::isFallbackApplied).orElse(false);

        String userFriendlyExplanation;
        if (quietHours) {
            userFriendlyExplanation = "This notification was delayed or restricted to silent delivery during your configured quiet hours.";
        } else if (fallback) {
            userFriendlyExplanation = "Delivered to your in-app inbox to ensure delivery after an alternative channel was unavailable.";
        } else {
            userFriendlyExplanation = "Delivered to your active channels based on notification category and recipient preferences.";
        }

        NotificationFeedbackResponse feedback = feedbackRepository.findByNotificationIdAndUserId(notificationId, userId)
                .map(NotificationFeedbackResponse::fromEntity)
                .orElse(null);

        return NotificationExplanationResponse.builder()
                .notificationId(notification.getId())
                .title(notification.getTitle())
                .eventType(notification.getType() != null ? notification.getType().name() : null)
                .outcome(outcome)
                .effectivePriority(notification.getPriority())
                .selectedChannels(selectedChannels)
                .userVisibleExplanation(userFriendlyExplanation)
                .quietHoursApplied(quietHours)
                .fallbackApplied(fallback)
                .deliveryStatus(notification.getLifecycleStatus() != null ? notification.getLifecycleStatus().name() : "COMPLETED")
                .isRead(notification.getStatus() == NotificationStatus.READ)
                .createdAt(notification.getCreatedAt())
                .userFeedback(feedback)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDecisionExplanationResponse getAdminDecisionExplanation(String decisionId, Long callerTenantId, boolean isSuperAdmin) {
        if (decisionId == null) {
            throw new IllegalArgumentException("decisionId is required");
        }

        NotificationDecisionAudit audit = decisionAuditRepository.findByDecisionId(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationDecisionAudit", "decisionId", decisionId));

        if (!isSuperAdmin && callerTenantId != null && audit.getTenantId() != null && !callerTenantId.equals(audit.getTenantId())) {
            log.warn("Access denied: Tenant {} attempted to read decision {} belonging to tenant {}",
                    callerTenantId, decisionId, audit.getTenantId());
            throw new AccessDeniedException("Tenant isolation violation: access denied to other tenant's decision audit");
        }

        return AdminDecisionExplanationResponse.fromEntity(audit);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminDecisionExplanationResponse> searchDecisionAudits(
            Long tenantId, Long userId, NotificationDecisionOutcome outcome, String eventType, Pageable pageable) {
        Page<NotificationDecisionAudit> page = decisionAuditRepository.findTenantSafeFiltered(
                tenantId, userId, outcome, eventType, pageable);
        return PageResponse.of(page, AdminDecisionExplanationResponse::fromEntity);
    }
}

