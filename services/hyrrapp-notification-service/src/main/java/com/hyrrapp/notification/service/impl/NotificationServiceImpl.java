package com.hyrrapp.notification.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyReasonCode;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailNotificationService;
import com.hyrrapp.notification.service.NotificationPolicyService;
import com.hyrrapp.notification.service.NotificationService;
import com.hyrrapp.notification.service.RealtimeNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final EmailNotificationService emailNotificationService;
    private final RealtimeNotificationService realtimeNotificationService;
    private final com.hyrrapp.notification.service.NotificationLifecycleManager lifecycleManager;
    private final com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private final NotificationPolicyService notificationPolicyService;
    private final com.hyrrapp.notification.service.QuietHoursEvaluationService quietHoursEvaluationService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.decision.NotificationDecisionEngine> decisionEngineProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.explainability.NotificationExplainabilityService> explainabilityServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> observabilityMetricsProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.redis.NotificationCacheService> cacheServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.recovery.NotificationRecoveryStateService> recoveryStateServiceProvider;

    public java.util.Collection<NotificationType> resolveCategoryTypes(String category, NotificationType specificType) {
        if (specificType != null) {
            return java.util.List.of(specificType);
        }
        if (category == null || category.isBlank() || "all".equalsIgnoreCase(category)) {
            return null;
        }
        String cat = category.trim().toLowerCase();
        return switch (cat) {
            case "application", "applications" -> java.util.List.of(
                    NotificationType.APPLICATION_CREATED,
                    NotificationType.APPLICATION_STATUS_CHANGED
            );
            case "interview", "interviews" -> java.util.List.of(
                    NotificationType.INTERVIEW_CREATED,
                    NotificationType.INTERVIEW_RESCHEDULED,
                    NotificationType.INTERVIEW_CANCELLED,
                    NotificationType.INTERVIEW_COMPLETED,
                    NotificationType.INTERVIEW_NO_SHOW,
                    NotificationType.INTERVIEW_REMINDER
            );
            case "jobs", "job", "alerts" -> java.util.List.of(
                    NotificationType.APPLICATION_CREATED,
                    NotificationType.APPLICATION_STATUS_CHANGED
            );
            case "calendar", "events" -> java.util.List.of(
                    NotificationType.CALENDAR_EVENT_CREATED,
                    NotificationType.CALENDAR_EVENT_UPDATED,
                    NotificationType.CALENDAR_EVENT_RESCHEDULED,
                    NotificationType.CALENDAR_EVENT_CANCELLED,
                    NotificationType.CALENDAR_PARTICIPANT_INVITED,
                    NotificationType.CALENDAR_INVITATION_ACCEPTED,
                    NotificationType.CALENDAR_INVITATION_DECLINED,
                    NotificationType.CALENDAR_ATTENDANCE_RECORDED,
                    NotificationType.CALENDAR_EVENT_REMINDER
            );
            case "network", "social" -> java.util.List.of(
                    NotificationType.NETWORK_NEW_FOLLOWER,
                    NotificationType.NETWORK_COMPANY_FOLLOWER,
                    NotificationType.COMPANY_INVITATION,
                    NotificationType.ROLE_ACTIVATED,
                    NotificationType.INVITATION_ACCEPTED
            );
            case "verification", "compliance" -> java.util.List.of(
                    NotificationType.VERIFICATION_CASE_CREATED,
                    NotificationType.VERIFICATION_STARTED,
                    NotificationType.VERIFICATION_STAGE_AVAILABLE,
                    NotificationType.VERIFICATION_STAGE_SUBMITTED,
                    NotificationType.VERIFICATION_STAGE_APPROVED,
                    NotificationType.VERIFICATION_STAGE_REJECTED,
                    NotificationType.VERIFICATION_ACTION_REQUIRED,
                    NotificationType.VERIFICATION_STATUS_CHANGED,
                    NotificationType.VERIFICATION_COMPLETED,
                    NotificationType.VERIFICATION_EVIDENCE_UPLOADED,
                    NotificationType.CORRECTION_REQUEST_CREATED,
                    NotificationType.CORRECTION_REQUEST_UPDATED,
                    NotificationType.CORRECTION_RESPONSE_SUBMITTED,
                    NotificationType.VERIFICATION_RESUBMITTED,
                    NotificationType.ADDITIONAL_CORRECTION_REQUIRED,
                    NotificationType.VERIFICATION_CASE_ASSIGNED,
                    NotificationType.VERIFICATION_REVIEWER_REASSIGNED,
                    NotificationType.VERIFICATION_REVIEWER_ACTION_REQUIRED,
                    NotificationType.VERIFICATION_MESSAGE_RECEIVED,
                    NotificationType.CLARIFICATION_REQUESTED,
                    NotificationType.COMPANY_APPROVED,
                    NotificationType.COMPANY_VERIFICATION_REJECTED,
                    NotificationType.COMPANY_SUSPENDED,
                    NotificationType.COMPANY_STATUS_CHANGED,
                    NotificationType.COMPANY_REGISTRATION_RECEIVED,
                    NotificationType.VERIFICATION_REVERIFICATION_REQUIRED,
                    NotificationType.VERIFICATION_SLA_WARNING,
                    NotificationType.VERIFICATION_SLA_BREACHED,
                    NotificationType.VERIFICATION_ESCALATED
            );
            case "general" -> java.util.List.of(
                    NotificationType.GENERAL,
                    NotificationType.EMAIL_VERIFICATION_COMPLETED
            );
            case "subscription", "subscriptions", "billing" -> java.util.List.of(
                    NotificationType.SUBSCRIPTION_ACTIVATED,
                    NotificationType.SUBSCRIPTION_UPDATED,
                    NotificationType.SUBSCRIPTION_CANCELLED,
                    NotificationType.SUBSCRIPTION_EXPIRED
            );
            default -> null;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(Long userId, NotificationStatus status, String category, NotificationType type, Pageable pageable) {
        Long tenantId = InternalTenantContext.getCompanyId();
        java.util.Collection<NotificationType> types = resolveCategoryTypes(category, type);
        Page<Notification> page = notificationRepository.findTenantSafeFiltered(userId, tenantId, status, types, pageable);
        return PageResponse.of(page, NotificationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(Long userId, Pageable pageable) {
        return getNotifications(userId, null, null, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getUnreadNotifications(Long userId, Pageable pageable) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Page<Notification> page = notificationRepository.findTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId, pageable);
        return PageResponse.of(page, NotificationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadNotificationCountResponse getUnreadCount(Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            var cached = cacheService.getCachedUnreadCount(userId, tenantId);
            if (cached.isPresent()) {
                return UnreadNotificationCountResponse.builder().count(cached.get()).build();
            }
        }
        long count = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
        if (cacheService != null) {
            cacheService.cacheUnreadCount(userId, tenantId, count);
        }
        return UnreadNotificationCountResponse.builder().count(count).build();
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(Long id, Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Notification notification = notificationRepository.findTenantSafeByIdAndUserId(id, userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
        return NotificationResponse.fromEntity(notification);
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long id, Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Notification notification = notificationRepository.findTenantSafeByIdAndUserId(id, userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (notification.getStatus() == NotificationStatus.UNREAD) {
            notification.setStatus(NotificationStatus.READ);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.save(notification);
            log.info("User ID {} marked notification {} as READ", userId, id);

            long unread = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
            var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
            if (cacheService != null) {
                cacheService.evictUnreadCount(userId, tenantId);
            }
            realtimeNotificationService.sendNotificationRead(userId, id, unread, tenantId);
        }

        return NotificationResponse.fromEntity(notification);
    }

    @Override
    @Transactional
    public NotificationResponse markAsUnread(Long id, Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Notification notification = notificationRepository.findTenantSafeByIdAndUserId(id, userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (notification.getStatus() == NotificationStatus.READ) {
            notification.setStatus(NotificationStatus.UNREAD);
            notification.setReadAt(null);
            notification = notificationRepository.save(notification);
            log.info("User ID {} marked notification {} as UNREAD", userId, id);

            long unread = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
            var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
            if (cacheService != null) {
                cacheService.evictUnreadCount(userId, tenantId);
            }
            realtimeNotificationService.sendNotificationUnread(userId, id, unread, tenantId);
        }

        return NotificationResponse.fromEntity(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead(Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        int count = notificationRepository.markAllAsReadTenantSafe(userId, tenantId, LocalDateTime.now());
        log.info("User ID {} marked {} notifications as READ", userId, count);
        long unread = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            cacheService.evictUnreadCount(userId, tenantId);
        }
        realtimeNotificationService.sendInboxChanged(userId, unread, tenantId, "MARK_ALL_READ");
        return count;
    }

    @Override
    @Transactional
    public void deleteNotification(Long id, Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Notification notification = notificationRepository.findTenantSafeByIdAndUserId(id, userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        notificationRepository.delete(notification);
        log.info("User ID {} deleted notification {}", userId, id);

        long unread = notificationRepository.countTenantSafeByUserIdAndStatus(userId, NotificationStatus.UNREAD, tenantId);
        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            cacheService.evictUnreadCount(userId, tenantId);
        }
        realtimeNotificationService.sendInboxChanged(userId, unread, tenantId, "DELETE");
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(CreateNotificationCommand command) {
        if (command == null || command.getUserId() == null || command.getType() == null) {
            throw new IllegalArgumentException("Notification command and recipient/type are required");
        }

        Long userId = command.getUserId();

        Long boundTenantId = InternalTenantContext.getCompanyId();
        if (boundTenantId != null && command.getTenantId() != null && !boundTenantId.equals(command.getTenantId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Cross-tenant notification creation is forbidden: caller tenant does not match target tenant");
        }
        if (command.getTenantId() == null && boundTenantId != null) {
            command.setTenantId(boundTenantId);
        }

        if (observabilityMetricsProvider != null && observabilityMetricsProvider.getIfAvailable() != null) {
            String ch = (command.getChannel() != null) ? command.getChannel().name() : "IN_APP";
            String pri = (command.getRequestedPriority() != null) ? command.getRequestedPriority().name() : "NORMAL";
            observabilityMetricsProvider.getIfAvailable().recordNotificationAccepted(command.getType().name(), ch, pri);
        }

        // Idempotency check
        if (command.getIdempotencyKey() != null && !command.getIdempotencyKey().isBlank()) {
            Optional<Notification> existing = notificationRepository.findByIdempotencyKey(command.getIdempotencyKey());
            if (existing.isPresent()) {
                if (observabilityMetricsProvider != null && observabilityMetricsProvider.getIfAvailable() != null) {
                    observabilityMetricsProvider.getIfAvailable().recordDuplicateEvent(command.getType().name());
                }
                return NotificationResponse.fromEntity(existing.get());
            }
        }

        // Module 38: Operational Disaster Recovery Dispatch Gating
        if (recoveryStateServiceProvider != null && recoveryStateServiceProvider.getIfAvailable() != null
                && !recoveryStateServiceProvider.getIfAvailable().isDispatchAllowed()) {
            Notification deferred = Notification.builder()
                    .tenantId(command.getTenantId())
                    .userId(userId)
                    .userEmail(command.getUserEmail() != null ? command.getUserEmail() : command.getRecipientEmail())
                    .type(command.getType())
                    .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                    .priority(command.getRequestedPriority() != null ? command.getRequestedPriority() : NotificationPriority.NORMAL)
                    .title(command.getTitle())
                    .message(command.getMessage())
                    .status(NotificationStatus.UNREAD)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .idempotencyKey(command.getIdempotencyKey())
                    .relatedResourceType(command.getRelatedResourceType())
                    .relatedResourceId(command.getRelatedResourceId())
                    .sourceEventId(command.getSourceEventId())
                    .correlationId(command.getCorrelationId())
                    .expiresAt(command.getExpiresAt())
                    .build();
            Notification saved = notificationRepository.save(deferred);
            log.info("Operational recovery mode active [{}]: notification ID {} safely deferred to PENDING without dispatch",
                    recoveryStateServiceProvider.getIfAvailable().getRecoveryMode(), saved.getId());
            return NotificationResponse.fromEntity(saved);
        }

        // Module 31: Centralized Decision Engine (Relevance, Delivery Prioritization & Channel Selection)
        if (decisionEngineProvider != null && decisionEngineProvider.getIfAvailable() != null) {
            com.hyrrapp.notification.decision.NotificationDecisionEngine decisionEngine = decisionEngineProvider.getIfAvailable();
            com.hyrrapp.notification.decision.NotificationDecisionRequest decisionRequest = com.hyrrapp.notification.decision.NotificationDecisionRequest.builder()
                    .tenantId(command.getTenantId())
                    .userId(userId)
                    .userEmail(command.getUserEmail() != null ? command.getUserEmail() : command.getRecipientEmail())
                    .type(command.getType())
                    .requestedChannel(command.getChannel())
                    .requestedPriority(command.getRequestedPriority())
                    .title(command.getTitle())
                    .message(command.getMessage())
                    .relatedResourceType(command.getRelatedResourceType())
                    .relatedResourceId(command.getRelatedResourceId())
                    .sourceEventId(command.getSourceEventId())
                    .correlationId(command.getCorrelationId())
                    .idempotencyKey(command.getIdempotencyKey())
                    .expiresAt(command.getExpiresAt())
                    .recipientRole(command.getRecipientRole())
                    .recipientAccountActive(command.getRecipientAccountActive())
                    .build();

            com.hyrrapp.notification.decision.NotificationDecisionResult decision = decisionEngine.evaluate(decisionRequest);

            if (explainabilityServiceProvider != null && explainabilityServiceProvider.getIfAvailable() != null) {
                explainabilityServiceProvider.getIfAvailable().recordDecisionAudit(
                        decision, null, command.getTenantId(), userId, command.getType() != null ? command.getType().name() : null);
            }

            if (decision.getOutcome() == com.hyrrapp.notification.decision.NotificationDecisionOutcome.REJECTED) {
                if (decision.getReasonCodes() != null && decision.getReasonCodes().contains(com.hyrrapp.notification.decision.NotificationDecisionReasonCode.CROSS_TENANT_VIOLATION)) {
                    throw new org.springframework.security.access.AccessDeniedException(decision.getExplanation());
                }
                log.warn("Notification rejected by decision engine: {}", decision.getExplanation());
                return null;
            }

            if (decision.getOutcome() == com.hyrrapp.notification.decision.NotificationDecisionOutcome.SUPPRESSED) {
                if (observabilityMetricsProvider != null && observabilityMetricsProvider.getIfAvailable() != null) {
                    observabilityMetricsProvider.getIfAvailable().recordNotificationSuppressed("IN_APP", "SUPPRESSED_BY_DECISION");
                }
                if (decision.getReasonCodes().contains(com.hyrrapp.notification.decision.NotificationDecisionReasonCode.IRRELEVANT_ALREADY_DELIVERED)) {
                    Optional<Notification> existing = notificationRepository.findByIdempotencyKey(command.getIdempotencyKey());
                    if (existing.isPresent()) {
                        return NotificationResponse.fromEntity(existing.get());
                    }
                }
                log.info("Notification suppressed by decision engine: {}", decision.getExplanation());
                return null;
            }

            if (decision.getOutcome() == com.hyrrapp.notification.decision.NotificationDecisionOutcome.INELIGIBLE) {
                log.info("Notification ineligible for delivery: {}", decision.getExplanation());
                return null;
            }

            String safeTitle = consentPolicyEvaluator.sanitizeSensitiveContent(command.getTitle());
            String safeMessage = consentPolicyEvaluator.sanitizeSensitiveContent(command.getMessage());
            NotificationPriority effectivePriority = decision.getEffectivePriority() != null
                    ? decision.getEffectivePriority()
                    : NotificationPriority.NORMAL;

            if (decision.isDeferred()) {
                Notification deferred = Notification.builder()
                        .tenantId(command.getTenantId())
                        .userId(userId)
                        .userEmail(command.getUserEmail())
                        .type(command.getType())
                        .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                        .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                        .priority(effectivePriority)
                        .policyKey(decision.getMatchedPolicyKey())
                        .policyVersion(decision.getMatchedPolicyVersion())
                        .title(safeTitle)
                        .message(safeMessage)
                        .status(NotificationStatus.UNREAD)
                        .relatedResourceType(command.getRelatedResourceType())
                        .relatedResourceId(command.getRelatedResourceId())
                        .idempotencyKey(command.getIdempotencyKey())
                        .sourceEventId(command.getSourceEventId())
                        .correlationId(command.getCorrelationId())
                        .expiresAt(command.getExpiresAt())
                        .build();
                Notification savedDeferred = notificationRepository.save(deferred);
                if (explainabilityServiceProvider != null && explainabilityServiceProvider.getIfAvailable() != null) {
                    explainabilityServiceProvider.getIfAvailable().linkDecisionToNotification(
                            decision.getDecisionId(), savedDeferred.getId());
                }
                log.info("Notification ID {} deferred (PENDING) for user ID {} by decision engine: {}",
                        savedDeferred.getId(), userId, decision.getExplanation());
                return NotificationResponse.fromEntity(savedDeferred);
            }

            boolean inAppSelected = decision.isChannelSelected(NotificationChannel.IN_APP);
            boolean emailSelected = decision.isChannelSelected(NotificationChannel.EMAIL);
            boolean websocketSelected = decision.isChannelSelected(NotificationChannel.WEBSOCKET);

            NotificationStatus initialStatus = inAppSelected ? NotificationStatus.UNREAD : NotificationStatus.READ;

            Notification notification = Notification.builder()
                    .tenantId(command.getTenantId())
                    .userId(userId)
                    .userEmail(command.getUserEmail())
                    .type(command.getType())
                    .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .priority(effectivePriority)
                    .policyKey(decision.getMatchedPolicyKey())
                    .policyVersion(decision.getMatchedPolicyVersion())
                    .title(safeTitle)
                    .message(safeMessage)
                    .status(initialStatus)
                    .relatedResourceType(command.getRelatedResourceType())
                    .relatedResourceId(command.getRelatedResourceId())
                    .idempotencyKey(command.getIdempotencyKey())
                    .sourceEventId(command.getSourceEventId())
                    .correlationId(command.getCorrelationId())
                    .expiresAt(command.getExpiresAt())
                    .build();

            Notification saved = notificationRepository.save(notification);
            if (observabilityMetricsProvider != null && observabilityMetricsProvider.getIfAvailable() != null) {
                String ch = (saved.getChannel() != null) ? saved.getChannel().name() : "IN_APP";
                observabilityMetricsProvider.getIfAvailable().recordNotificationProcessed(ch, "SUCCESS", java.time.Duration.ofMillis(5));
            }
            if (explainabilityServiceProvider != null && explainabilityServiceProvider.getIfAvailable() != null) {
                explainabilityServiceProvider.getIfAvailable().linkDecisionToNotification(
                        decision.getDecisionId(), saved.getId());
            }
            log.info("Notification ID {} created for user ID {} via Decision Engine [priority={}, channels={}]",
                    saved.getId(), userId, effectivePriority, decision.getSelectedChannels());

            if (recoveryStateServiceProvider != null && recoveryStateServiceProvider.getIfAvailable() != null
                    && !recoveryStateServiceProvider.getIfAvailable().isDispatchAllowed()) {
                log.info("Operational recovery mode active [{}]: dispatch paused for notification ID {}",
                        recoveryStateServiceProvider.getIfAvailable().getRecoveryMode(), saved.getId());
                if (lifecycleManager != null) {
                    lifecycleManager.transition(saved, NotificationLifecycleStatus.PENDING, "Dispatch paused due to disaster recovery mode");
                    saved = notificationRepository.save(saved);
                }
                return NotificationResponse.fromEntity(saved);
            }

            if (lifecycleManager != null) {
                lifecycleManager.transition(saved, NotificationLifecycleStatus.PROCESSING, "Dispatching channels");
            }

            if (emailSelected) {
                String email = command.getRecipientEmail() != null ? command.getRecipientEmail() : command.getUserEmail();
                emailNotificationService.dispatchEmail(userId, email, saved);
            }

            if (lifecycleManager != null) {
                lifecycleManager.transition(saved, NotificationLifecycleStatus.COMPLETED, "Channel dispatch completed");
                saved = notificationRepository.save(saved);
            }

            NotificationResponse response = NotificationResponse.fromEntity(saved);

            if (websocketSelected || inAppSelected) {
                realtimeNotificationService.sendRealtimeNotification(userId, response);
                long unread = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
                realtimeNotificationService.sendUnreadCountUpdate(userId, unread);
            }

            var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
            if (cacheService != null) {
                cacheService.evictUnreadCount(userId, command.getTenantId());
            }

            return response;
        }

        // Module 17: Deterministic Notification Policy & Module 15 Consent Evaluation
        PolicyDecisionResponse policyDecision = notificationPolicyService.evaluate(
                PolicyEvaluationRequest.builder()
                        .userId(userId)
                        .tenantId(command.getTenantId())
                        .callerTenantId(boundTenantId)
                        .notificationType(command.getType())
                        .recipientRole(command.getRecipientRole())
                        .recipientAccountActive(command.getRecipientAccountActive() != null ? command.getRecipientAccountActive() : Boolean.TRUE)
                        .requestedPriority(command.getRequestedPriority())
                        .correlationId(command.getCorrelationId())
                        .build()
        );

        if (policyDecision.getOutcome() == PolicyDecisionOutcome.REJECT) {
            if (policyDecision.getReasonCodes() != null
                    && policyDecision.getReasonCodes().contains(PolicyReasonCode.CROSS_TENANT_VIOLATION)) {
                throw new org.springframework.security.access.AccessDeniedException(policyDecision.getExplanation());
            }
            log.warn("Notification rejected by policy engine for user ID {} [type={}, reasons={}, explanation={}]",
                    userId, command.getType(), policyDecision.getReasonCodes(), policyDecision.getExplanation());
            return null;
        }

        if (policyDecision.getOutcome() == PolicyDecisionOutcome.SUPPRESS) {
            log.info("Notification suppressed for user ID {} [type={}, policy={}, reasons={}]",
                    userId, command.getType(), policyDecision.getMatchedPolicyKey(), policyDecision.getReasonCodes());
            return null;
        }

        String safeTitle = consentPolicyEvaluator.sanitizeSensitiveContent(command.getTitle());
        String safeMessage = consentPolicyEvaluator.sanitizeSensitiveContent(command.getMessage());
        NotificationPriority effectivePriority = policyDecision.getEffectivePriority() != null
                ? policyDecision.getEffectivePriority()
                : NotificationPriority.NORMAL;

        if (policyDecision.getOutcome() == PolicyDecisionOutcome.DEFER) {
            Notification deferred = Notification.builder()
                    .tenantId(command.getTenantId())
                    .userId(userId)
                    .userEmail(command.getUserEmail())
                    .type(command.getType())
                    .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .priority(effectivePriority)
                    .policyKey(policyDecision.getMatchedPolicyKey())
                    .policyVersion(policyDecision.getMatchedPolicyVersion())
                    .title(safeTitle)
                    .message(safeMessage)
                    .status(NotificationStatus.UNREAD)
                    .relatedResourceType(command.getRelatedResourceType())
                    .relatedResourceId(command.getRelatedResourceId())
                    .idempotencyKey(command.getIdempotencyKey())
                    .sourceEventId(command.getSourceEventId())
                    .correlationId(command.getCorrelationId())
                    .expiresAt(command.getExpiresAt())
                    .build();
            Notification savedDeferred = notificationRepository.save(deferred);
            log.info("Notification ID {} deferred (PENDING) for user ID {} by policy {} v{}",
                    savedDeferred.getId(), userId, policyDecision.getMatchedPolicyKey(), policyDecision.getMatchedPolicyVersion());
            return NotificationResponse.fromEntity(savedDeferred);
        }

        // Module 23: Quiet Hours Check
        Optional<NotificationPreference> userPrefOpt = preferenceRepository.findByUserId(userId);
        boolean inQuietHours = userPrefOpt.isPresent()
                && quietHoursEvaluationService.isInQuietHours(userPrefOpt.get())
                && !quietHoursEvaluationService.isExemptFromQuietHours(command.getType());

        if (inQuietHours) {
            Notification deferred = Notification.builder()
                    .tenantId(command.getTenantId())
                    .userId(userId)
                    .userEmail(command.getUserEmail())
                    .type(command.getType())
                    .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .priority(effectivePriority)
                    .policyKey(policyDecision.getMatchedPolicyKey())
                    .policyVersion(policyDecision.getMatchedPolicyVersion())
                    .title(safeTitle)
                    .message(safeMessage)
                    .status(NotificationStatus.UNREAD)
                    .relatedResourceType(command.getRelatedResourceType())
                    .relatedResourceId(command.getRelatedResourceId())
                    .idempotencyKey(command.getIdempotencyKey())
                    .sourceEventId(command.getSourceEventId())
                    .correlationId(command.getCorrelationId())
                    .expiresAt(command.getExpiresAt())
                    .build();
            Notification savedDeferred = notificationRepository.save(deferred);
            log.info("Notification ID {} deferred (PENDING) for user ID {} due to active QUIET HOURS",
                    savedDeferred.getId(), userId);
            return NotificationResponse.fromEntity(savedDeferred);
        }

        boolean inAppPermitted = policyDecision.getPermittedChannels() != null
                && policyDecision.getPermittedChannels().contains(NotificationChannel.IN_APP);
        boolean emailPermitted = policyDecision.getPermittedChannels() != null
                && policyDecision.getPermittedChannels().contains(NotificationChannel.EMAIL);
        boolean websocketPermitted = policyDecision.getPermittedChannels() != null
                && policyDecision.getPermittedChannels().contains(NotificationChannel.WEBSOCKET);

        NotificationStatus initialStatus = inAppPermitted ? NotificationStatus.UNREAD : NotificationStatus.READ;

        Notification notification = Notification.builder()
                .tenantId(command.getTenantId())
                .userId(userId)
                .userEmail(command.getUserEmail())
                .type(command.getType())
                .channel(command.getChannel() != null ? command.getChannel() : NotificationChannel.IN_APP)
                .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                .priority(effectivePriority)
                .policyKey(policyDecision.getMatchedPolicyKey())
                .policyVersion(policyDecision.getMatchedPolicyVersion())
                .title(safeTitle)
                .message(safeMessage)
                .status(initialStatus)
                .relatedResourceType(command.getRelatedResourceType())
                .relatedResourceId(command.getRelatedResourceId())
                .idempotencyKey(command.getIdempotencyKey())
                .sourceEventId(command.getSourceEventId())
                .correlationId(command.getCorrelationId())
                .expiresAt(command.getExpiresAt())
                .build();

        Notification saved = notificationRepository.save(notification);
        log.info("Notification ID {} created for user ID {} [purpose={}, policy={} v{}, priority={}]",
                saved.getId(), userId, policyDecision.getCommunicationPurpose(),
                policyDecision.getMatchedPolicyKey(), policyDecision.getMatchedPolicyVersion(), effectivePriority);

        if (recoveryStateServiceProvider != null && recoveryStateServiceProvider.getIfAvailable() != null
                && !recoveryStateServiceProvider.getIfAvailable().isDispatchAllowed()) {
            log.info("Operational recovery mode active [{}]: dispatch paused for notification ID {}",
                    recoveryStateServiceProvider.getIfAvailable().getRecoveryMode(), saved.getId());
            if (lifecycleManager != null) {
                lifecycleManager.transition(saved, NotificationLifecycleStatus.PENDING, "Dispatch paused due to disaster recovery mode");
                saved = notificationRepository.save(saved);
            }
            return NotificationResponse.fromEntity(saved);
        }

        if (lifecycleManager != null) {
            lifecycleManager.transition(saved, NotificationLifecycleStatus.PROCESSING, "Dispatching channels");
        }

        // Multi-channel dispatch: Email (only when permitted by both policy and recipient consent)
        if (emailPermitted) {
            String email = command.getRecipientEmail() != null ? command.getRecipientEmail() : command.getUserEmail();
            emailNotificationService.dispatchEmail(userId, email, saved);
        }

        if (lifecycleManager != null) {
            lifecycleManager.transition(saved, NotificationLifecycleStatus.COMPLETED, "Channel dispatch completed");
            saved = notificationRepository.save(saved);
        }

        NotificationResponse response = NotificationResponse.fromEntity(saved);

        // Multi-channel dispatch: Real-time WebSocket
        if (websocketPermitted || inAppPermitted) {
            realtimeNotificationService.sendRealtimeNotification(userId, response);
            long unread = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
            realtimeNotificationService.sendUnreadCountUpdate(userId, unread);
        }

        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            cacheService.evictUnreadCount(userId, command.getTenantId());
        }

        return response;
    }

    private boolean isCategoryEnabled(NotificationPreference pref, NotificationType type) {
        if (type == null) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED -> pref.isApplicationNotificationsEnabled();
            case APPLICATION_STATUS_CHANGED -> pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER -> pref.isInterviewReminderNotificationsEnabled();
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED, CALENDAR_EVENT_RESCHEDULED,
                 CALENDAR_EVENT_CANCELLED, CALENDAR_PARTICIPANT_INVITED, CALENDAR_INVITATION_ACCEPTED,
                 CALENDAR_INVITATION_DECLINED, CALENDAR_ATTENDANCE_RECORDED ->
                    pref.isCalendarEventNotificationsEnabled();
            case CALENDAR_EVENT_REMINDER ->
                    pref.isCalendarReminderNotificationsEnabled();
            case VERIFICATION_CASE_CREATED, VERIFICATION_STARTED, VERIFICATION_STAGE_AVAILABLE,
                    VERIFICATION_STAGE_SUBMITTED, VERIFICATION_STAGE_APPROVED, VERIFICATION_STAGE_REJECTED,
                    VERIFICATION_ACTION_REQUIRED, VERIFICATION_STATUS_CHANGED, VERIFICATION_COMPLETED,
                    VERIFICATION_EVIDENCE_UPLOADED, CORRECTION_REQUEST_CREATED, CORRECTION_REQUEST_UPDATED,
                    CORRECTION_RESPONSE_SUBMITTED, VERIFICATION_RESUBMITTED, ADDITIONAL_CORRECTION_REQUIRED,
                    VERIFICATION_CASE_ASSIGNED, VERIFICATION_REVIEWER_REASSIGNED,
                    VERIFICATION_REVIEWER_ACTION_REQUIRED, VERIFICATION_MESSAGE_RECEIVED,
                    CLARIFICATION_REQUESTED, COMPANY_APPROVED, COMPANY_VERIFICATION_REJECTED,
                    COMPANY_SUSPENDED, COMPANY_STATUS_CHANGED, COMPANY_REGISTRATION_RECEIVED,
                    VERIFICATION_REVERIFICATION_REQUIRED ->
                    pref.isVerificationNotificationsEnabled();
            case VERIFICATION_SLA_WARNING, VERIFICATION_SLA_BREACHED, VERIFICATION_ESCALATED ->
                    pref.isDeadlineReminderNotificationsEnabled();
            case GENERAL, COMPANY_INVITATION, ROLE_ACTIVATED, INVITATION_ACCEPTED, INVITATION_REVOKED, INVITATION_EXPIRED,
                    EMAIL_VERIFICATION_COMPLETED, NETWORK_NEW_FOLLOWER, NETWORK_COMPANY_FOLLOWER ->
                    pref.isGeneralNotificationsEnabled();
            default -> true;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPreferenceResponse getPreferences(Long userId) {
        Long tenantId = InternalTenantContext.getCompanyId();
        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            var cached = cacheService.getCachedPreferences(userId, tenantId);
            if (cached.isPresent()) {
                return cached.get();
            }
        }
        NotificationPreference preference = preferenceRepository.findByUserId(userId).orElse(null);
        NotificationPreferenceResponse response = NotificationPreferenceResponse.fromEntity(preference);
        if (cacheService != null && response != null) {
            cacheService.cachePreferences(userId, tenantId, response);
        }
        return response;
    }

    @Override
    @Transactional
    public NotificationPreferenceResponse updatePreferences(Long userId, UpdateNotificationPreferenceRequest request) {
        NotificationPreference preference = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> NotificationPreference.builder().userId(userId).build());

        preference.setEnabled(Boolean.TRUE.equals(request.getEnabled()));
        preference.setApplicationNotificationsEnabled(Boolean.TRUE.equals(request.getApplicationNotificationsEnabled()));
        preference.setApplicationStatusNotificationsEnabled(Boolean.TRUE.equals(request.getApplicationStatusNotificationsEnabled()));
        preference.setInterviewNotificationsEnabled(Boolean.TRUE.equals(request.getInterviewNotificationsEnabled()));
        preference.setInterviewReminderNotificationsEnabled(Boolean.TRUE.equals(request.getInterviewReminderNotificationsEnabled()));
        preference.setGeneralNotificationsEnabled(Boolean.TRUE.equals(request.getGeneralNotificationsEnabled()));

        if (request.getEmailNotificationsEnabled() != null) {
            preference.setEmailNotificationsEnabled(request.getEmailNotificationsEnabled());
        }
        if (request.getInAppNotificationsEnabled() != null) {
            preference.setInAppNotificationsEnabled(request.getInAppNotificationsEnabled());
        }
        if (request.getVerificationNotificationsEnabled() != null) {
            preference.setVerificationNotificationsEnabled(request.getVerificationNotificationsEnabled());
        }
        if (request.getDeadlineReminderNotificationsEnabled() != null) {
            preference.setDeadlineReminderNotificationsEnabled(request.getDeadlineReminderNotificationsEnabled());
        }
        if (request.getCalendarEventNotificationsEnabled() != null) {
            preference.setCalendarEventNotificationsEnabled(request.getCalendarEventNotificationsEnabled());
        }
        if (request.getCalendarReminderNotificationsEnabled() != null) {
            preference.setCalendarReminderNotificationsEnabled(request.getCalendarReminderNotificationsEnabled());
        }
        if (request.getCalendarReminderLeadTimeMinutes() != null) {
            preference.setCalendarReminderLeadTimeMinutes(request.getCalendarReminderLeadTimeMinutes());
        }

        if (request.getTimezone() != null && !request.getTimezone().isBlank()) {
            if (!quietHoursEvaluationService.isValidTimezone(request.getTimezone())) {
                throw new IllegalArgumentException("Invalid IANA timezone identifier: " + request.getTimezone());
            }
            preference.setTimezone(request.getTimezone().trim());
        }
        if (request.getQuietHoursStart() != null && !request.getQuietHoursStart().isBlank()) {
            if (!quietHoursEvaluationService.isValidTime(request.getQuietHoursStart())) {
                throw new IllegalArgumentException("Invalid quietHoursStart format (expected HH:mm): " + request.getQuietHoursStart());
            }
            preference.setQuietHoursStart(request.getQuietHoursStart().trim());
        }
        if (request.getQuietHoursEnd() != null && !request.getQuietHoursEnd().isBlank()) {
            if (!quietHoursEvaluationService.isValidTime(request.getQuietHoursEnd())) {
                throw new IllegalArgumentException("Invalid quietHoursEnd format (expected HH:mm): " + request.getQuietHoursEnd());
            }
            preference.setQuietHoursEnd(request.getQuietHoursEnd().trim());
        }
        if (request.getQuietHoursEnabled() != null) {
            preference.setQuietHoursEnabled(request.getQuietHoursEnabled());
        }
        if (request.getDigestEnabled() != null) {
            preference.setDigestEnabled(request.getDigestEnabled());
        }
        if (request.getDigestFrequency() != null && !request.getDigestFrequency().isBlank()) {
            String freq = request.getDigestFrequency().trim().toUpperCase();
            if (!java.util.List.of("DAILY", "WEEKLY", "NONE").contains(freq)) {
                throw new IllegalArgumentException("Invalid digestFrequency (expected DAILY, WEEKLY, or NONE): " + request.getDigestFrequency());
            }
            preference.setDigestFrequency(freq);
        }

        NotificationPreference saved = preferenceRepository.save(preference);
        log.info("Notification preferences updated for user ID {}", userId);
        var cacheService = cacheServiceProvider != null ? cacheServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            cacheService.evictPreferences(userId, InternalTenantContext.getCompanyId());
        }
        return NotificationPreferenceResponse.fromEntity(saved);
    }
}
