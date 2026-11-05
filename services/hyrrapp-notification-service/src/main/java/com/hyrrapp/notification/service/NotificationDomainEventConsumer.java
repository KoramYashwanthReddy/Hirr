package com.hyrrapp.notification.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contract.event.payload.SubscriptionLifecycleEventPayload;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import com.hyrrapp.notification.subscription.SubscriptionLifecycleEventProcessor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDomainEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-notification-service.domain-event-consumer";
    public static final int MAX_SUPPORTED_EVENT_VERSION = 2;

    private static final java.util.Set<String> APPROVED_EVENT_PRODUCERS = java.util.Set.of(
            "identity", "identity-service", "hyrrapp-identity-service", "hirrapp-identity-service",
            "profile", "profile-service", "hyrrapp-profile-service",
            "jobs", "jobs-service", "hyrrapp-jobs-service",
            "company", "company-service", "hyrrapp-company-service",
            "application", "application-service", "hyrrapp-application-service",
            "billing", "billing-service", "hyrrapp-billing-service",
            "interview", "interview-service", "hyrrapp-interview-service", "hirrapp-interview",
            "gateway", "hyrrapp-gateway", "hirrapp-gateway",
            "monolith", "hyrrapp-monolith", "notification", "hyrrapp-notification-service"
    );

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;
    private final NotificationConsumerInboxCoordinator inboxCoordinator;
    private final ObjectProvider<SubscriptionLifecycleEventProcessor> subscriptionProcessorProvider;
    private final ObjectProvider<com.hyrrapp.notification.automation.NotificationAutomationEngine> automationEngineProvider;
    private final ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider;
    private final ObjectProvider<com.hyrrapp.common.observability.tracing.Tracer> tracerProvider;

    @Data
    @Builder
    public static class IngestedDomainEvent {
        private String eventId;
        private String eventType;
        private String aggregateType;
        private Long aggregateId;
        private Long userId;
        private String userEmail;
        private Map<String, Object> payload;
    }

    @EventListener
    public void handleDomainEvent(IngestedDomainEvent event) {
        if (event == null || event.getUserId() == null || event.getEventType() == null) {
            return;
        }

        NotificationType type = mapEventType(event.getEventType());
        if (type == null) {
            return;
        }

        Map<String, Object> payload = event.getPayload() != null ? event.getPayload() : Map.of();
        String title = resolveTitle(event, type, payload);
        String message = resolveMessage(event, type, payload);
        RelatedResourceType resourceType = resolveResourceType(event.getAggregateType());

        String idempotencyKey = "notif-domain-" + (event.getEventId() != null ? event.getEventId() : System.currentTimeMillis());

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .userEmail(event.getUserEmail())
                .type(type)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(event.getAggregateId())
                .idempotencyKey(idempotencyKey)
                .build();

        try {
            notificationService.createNotification(command);
            log.info("Domain event [{}] processed into notification for user ID: {}", event.getEventType(), event.getUserId());
        } catch (Exception ex) {
            log.warn("Failed to create notification from domain event {}: {}", event.getEventId(), ex.getMessage());
        }

        // Module 33: Evaluate automated notification rules against inbound ingested domain event
        if (automationEngineProvider != null && automationEngineProvider.getIfAvailable() != null) {
            try {
                automationEngineProvider.getIfAvailable().processEvent(
                        event.getEventType(),
                        event.getEventId(),
                        null,
                        event.getUserId(),
                        event.getUserEmail(),
                        payload,
                        null
                );
            } catch (Exception ex) {
                log.warn("Failed to process automation rules for IngestedDomainEvent {}: {}", event.getEventId(), ex.getMessage());
            }
        }
    }

    @EventListener
    public void handleCanonicalEventEnvelope(EventEnvelope<?> envelope) {
        if (envelope == null || envelope.getEventType() == null) {
            log.warn("Received null or untyped canonical EventEnvelope. Discarding.");
            return;
        }

        // 1. Validate producer identity against approved internal event producers
        if (envelope.getProducer() != null && !envelope.getProducer().isBlank()) {
            String normalizedProducer = envelope.getProducer().trim().toLowerCase();
            if (!APPROVED_EVENT_PRODUCERS.contains(normalizedProducer)) {
                log.warn("Rejected EventEnvelope [id={}, type={}] from unauthorized producer '{}'",
                        envelope.getEventId(), envelope.getEventType(), envelope.getProducer());
                return;
            }
        }

        // 2. Validate supported event schema version
        if (envelope.getEventVersion() < 1 || envelope.getEventVersion() > MAX_SUPPORTED_EVENT_VERSION) {
            log.warn("Rejected EventEnvelope [id={}, type={}] with unsupported schema version {}",
                    envelope.getEventId(), envelope.getEventType(), envelope.getEventVersion());
            return;
        }

        // 3. Validate active tenant context boundary if bound
        Long boundTenantId = com.hyrrapp.common.communication.InternalTenantContext.getCompanyId();
        if (boundTenantId != null && envelope.getTenantId() != null && !boundTenantId.equals(envelope.getTenantId())) {
            log.warn("Rejected cross-tenant EventEnvelope [id={}, envelopeTenant={}, activeTenant={}]",
                    envelope.getEventId(), envelope.getTenantId(), boundTenantId);
            return;
        }

        NotificationType type = mapEventType(envelope.getEventType());
        if (type == null) {
            log.debug("Event type [{}] does not map to any notification type. Ignoring.", envelope.getEventType());
            return;
        }

        Map<String, Object> payloadMap = new HashMap<>();
        Long targetUserId = null;
        String targetUserEmail = null;

        Object payloadObj = envelope.getPayload();
        if (payloadObj instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> entry : m.entrySet()) {
                if (entry.getKey() != null) {
                    payloadMap.put(entry.getKey().toString(), entry.getValue());
                }
            }
        } else if (payloadObj != null && objectMapper != null) {
            try {
                payloadMap = objectMapper.convertValue(payloadObj, new TypeReference<Map<String, Object>>() {});
            } catch (Exception ex) {
                log.warn("Could not deserialize EventEnvelope payload to Map: {}", ex.getMessage());
            }
        }

        // 4. Reject forged cross-tenant overrides inside event payload
        if (payloadMap.get("tenantId") != null && envelope.getTenantId() != null) {
            Long payloadTenantId = parseLongSafe(String.valueOf(payloadMap.get("tenantId")));
            if (payloadTenantId != null && !payloadTenantId.equals(envelope.getTenantId())) {
                log.warn("Rejected EventEnvelope [id={}] due to conflicting payload tenantId {} vs envelope tenantId {}",
                        envelope.getEventId(), payloadTenantId, envelope.getTenantId());
                return;
            }
        }
        if (payloadMap.get("companyId") != null && envelope.getTenantId() != null) {
            Long payloadCompanyId = parseLongSafe(String.valueOf(payloadMap.get("companyId")));
            if (payloadCompanyId != null && !payloadCompanyId.equals(envelope.getTenantId())) {
                log.warn("Rejected EventEnvelope [id={}] due to conflicting payload companyId {} vs envelope tenantId {}",
                        envelope.getEventId(), payloadCompanyId, envelope.getTenantId());
                return;
            }
        }

        // Strip any untrusted privilege claims and confidential internal/security fields from payload
        payloadMap.remove("role");
        payloadMap.remove("isAdmin");
        payloadMap.remove("authorized");
        payloadMap.remove("internalNotes");
        payloadMap.remove("recruiterNotes");
        payloadMap.remove("privateAssessment");
        payloadMap.remove("interviewerNotes");
        payloadMap.remove("internalCancellationReason");
        payloadMap.remove("password");
        payloadMap.remove("newPassword");
        payloadMap.remove("rawToken");
        payloadMap.remove("resetToken");
        payloadMap.remove("verificationToken");

        if (payloadMap.containsKey("userId") && payloadMap.get("userId") != null) {
            try {
                targetUserId = Long.valueOf(payloadMap.get("userId").toString());
            } catch (NumberFormatException ignored) {}
        }
        if (payloadMap.containsKey("candidateId") && targetUserId == null && payloadMap.get("candidateId") != null) {
            try {
                targetUserId = Long.valueOf(payloadMap.get("candidateId").toString());
            } catch (NumberFormatException ignored) {}
        }
        if (payloadMap.containsKey("email") && payloadMap.get("email") != null) {
            targetUserEmail = String.valueOf(payloadMap.get("email"));
        } else if (payloadMap.containsKey("recipientEmail") && payloadMap.get("recipientEmail") != null) {
            targetUserEmail = String.valueOf(payloadMap.get("recipientEmail"));
        } else if (payloadMap.containsKey("userEmail") && payloadMap.get("userEmail") != null) {
            targetUserEmail = String.valueOf(payloadMap.get("userEmail"));
        }

        if (targetUserId == null && targetUserEmail == null) {
            // Check for company/tenant level subscription events
            if (payloadMap.containsKey("companyId") && payloadMap.get("companyId") != null) {
                targetUserId = parseLongSafe(String.valueOf(payloadMap.get("companyId")));
            } else if (envelope.getTenantId() != null) {
                targetUserId = envelope.getTenantId();
            }
            if (payloadMap.containsKey("billingEmail") && payloadMap.get("billingEmail") != null) {
                targetUserEmail = String.valueOf(payloadMap.get("billingEmail"));
            } else if (targetUserId != null) {
                targetUserEmail = "billing-admin@company" + targetUserId + ".hyrrapp.local";
            }
        }

        if (targetUserId == null && targetUserEmail == null) {
            log.warn("Cannot resolve target recipient from EventEnvelope [id={}, type={}]",
                    envelope.getEventId(), envelope.getEventType());
            return;
        }

        IngestedDomainEvent synthetic = IngestedDomainEvent.builder()
                .eventId(envelope.getEventId())
                .eventType(envelope.getEventType())
                .aggregateType(envelope.getAggregateType())
                .aggregateId(parseLongSafe(envelope.getAggregateId()))
                .userId(targetUserId != null ? targetUserId : 0L)
                .userEmail(targetUserEmail)
                .payload(payloadMap)
                .build();

        String title = resolveTitle(synthetic, type, payloadMap);
        String message = resolveMessage(synthetic, type, payloadMap);
        RelatedResourceType resourceType = resolveResourceType(envelope.getAggregateType());

        String idempotencyKey = "notif-envelope-" + envelope.getEventId();

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .tenantId(envelope.getTenantId())
                .userId(targetUserId != null ? targetUserId : 0L)
                .userEmail(targetUserEmail)
                .recipientEmail(targetUserEmail)
                .type(type)
                .channel(NotificationChannel.IN_APP)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(parseLongSafe(envelope.getAggregateId()))
                .sourceEventId(envelope.getEventId())
                .correlationId(envelope.getCorrelationId())
                .idempotencyKey(idempotencyKey)
                .build();

        Long aggregateVersion = null;
        if (payloadMap.get("aggregateVersion") != null) {
            aggregateVersion = parseLongSafe(String.valueOf(payloadMap.get("aggregateVersion")));
        } else if (payloadMap.get("planVersion") != null) {
            aggregateVersion = parseLongSafe(String.valueOf(payloadMap.get("planVersion")));
        } else if (payloadMap.get("version") != null) {
            aggregateVersion = parseLongSafe(String.valueOf(payloadMap.get("version")));
        }

        try {
            if (inboxCoordinator != null && envelope.getEventId() != null && !envelope.getEventId().isBlank()) {
                inboxCoordinator.executeIdempotently(
                        envelope.getEventId(),
                        CONSUMER_NAME,
                        envelope.getEventType(),
                        envelope.getEventVersion(),
                        envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null,
                        envelope.getAggregateId(),
                        aggregateVersion,
                        () -> notificationService.createNotification(command)
                );
            } else {
                notificationService.createNotification(command);
            }
            log.info("Canonical EventEnvelope [{}] processed into notification for user: {}",
                    envelope.getEventType(), targetUserId != null ? targetUserId : targetUserEmail);
        } catch (Exception ex) {
            log.warn("Failed to create notification from canonical EventEnvelope {}: {}",
                    envelope.getEventId(), ex.getMessage());
        }

        // Module 29: Process subscription lifecycle event to synchronize local projection
        if (isSubscriptionEvent(envelope.getEventType(), envelope.getAggregateType())) {
            try {
                processSubscriptionProjectionUpdate(envelope, payloadMap, aggregateVersion);
            } catch (Exception ex) {
                log.warn("Failed to update subscription projection from canonical EventEnvelope {}: {}",
                        envelope.getEventId(), ex.getMessage());
            }
        }

        // Module 33: Evaluate automated notification rules against inbound EventEnvelope
        if (automationEngineProvider != null && automationEngineProvider.getIfAvailable() != null) {
            try {
                automationEngineProvider.getIfAvailable().processEvent(
                        envelope.getEventType(),
                        envelope.getEventId(),
                        envelope.getTenantId(),
                        targetUserId,
                        targetUserEmail,
                        payloadMap,
                        envelope.getCorrelationId()
                );
            } catch (Exception ex) {
                log.warn("Failed to process automation rules for EventEnvelope {}: {}", envelope.getEventId(), ex.getMessage());
            }
        }
    }

    private boolean isSubscriptionEvent(String eventType, String aggregateType) {
        if (eventType != null && (eventType.toLowerCase().contains("subscription.") || eventType.toLowerCase().contains("subscription_"))) {
            return true;
        }
        return aggregateType != null && aggregateType.equalsIgnoreCase("SUBSCRIPTION");
    }

    private void processSubscriptionProjectionUpdate(EventEnvelope<?> envelope, Map<String, Object> payloadMap, Long aggregateVersion) {
        if (subscriptionProcessorProvider == null) return;
        SubscriptionLifecycleEventProcessor processor = subscriptionProcessorProvider.getIfAvailable();
        if (processor == null) return;

        SubscriptionLifecycleEventPayload payload = null;
        if (envelope.getPayload() instanceof SubscriptionLifecycleEventPayload p) {
            payload = p;
        } else if (envelope.getPayload() != null && objectMapper != null) {
            try {
                payload = objectMapper.convertValue(envelope.getPayload(), SubscriptionLifecycleEventPayload.class);
            } catch (Exception ignored) {}
        }
        if (payload == null && objectMapper != null && payloadMap != null) {
            try {
                payload = objectMapper.convertValue(payloadMap, SubscriptionLifecycleEventPayload.class);
            } catch (Exception ignored) {}
        }

        if (payload != null) {
            if (payload.getCompanyId() == null && envelope.getTenantId() != null) {
                payload.setCompanyId(envelope.getTenantId());
            }
            processor.processLifecycleEvent(
                    envelope.getEventId(),
                    envelope.getEventType(),
                    envelope.getEventVersion(),
                    payload,
                    aggregateVersion
            );
        }
    }

    private Long parseLongSafe(String str) {
        if (str == null || str.isBlank()) return null;
        try {
            return Long.parseLong(str.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public NotificationType mapEventType(String rawType) {
        if (rawType == null) return null;
        String type = rawType.toUpperCase();
        if (type.contains("APPLICATION_CREATED") || type.contains("APPLICATION_SUBMITTED")) {
            return NotificationType.APPLICATION_CREATED;
        } else if (type.contains("APPLICATION_STATUS_CHANGED") || type.contains("STAGE_CHANGED")) {
            return NotificationType.APPLICATION_STATUS_CHANGED;
        } else if (type.contains("INTERVIEW_CREATED")) {
            return NotificationType.INTERVIEW_CREATED;
        } else if (type.contains("INTERVIEW_RESCHEDULED")) {
            return NotificationType.INTERVIEW_RESCHEDULED;
        } else if (type.contains("INTERVIEW_CANCELLED")) {
            return NotificationType.INTERVIEW_CANCELLED;
        } else if (type.contains("INTERVIEW_REMINDER")) {
            return NotificationType.INTERVIEW_REMINDER;
        } else if (type.contains("CALENDAR_EVENT_CREATED")) {
            return NotificationType.CALENDAR_EVENT_CREATED;
        } else if (type.contains("CALENDAR_EVENT_UPDATED") || type.contains("CALENDAR_EVENT_RESCHEDULED")) {
            return NotificationType.CALENDAR_EVENT_UPDATED;
        } else if (type.contains("CALENDAR_EVENT_CANCELLED")) {
            return NotificationType.CALENDAR_EVENT_CANCELLED;
        } else if (type.contains("CALENDAR_REMINDER")) {
            return NotificationType.CALENDAR_EVENT_REMINDER;
        } else if (type.contains("COMPANY_APPROVED") || type.contains("COMPANY_ACTIVATED") || type.contains("ADMIN_ACCOUNT_REACTIVATED")) {
            return NotificationType.COMPANY_APPROVED;
        } else if (type.contains("COMPANY_SUSPENDED") || type.contains("ADMIN_ACCOUNT_SUSPENDED") || type.contains("ACCOUNT_SUSPENDED")) {
            return NotificationType.COMPANY_SUSPENDED;
        } else if (type.contains("USER_REGISTERED") || type.contains("CANDIDATE_REGISTERED") || type.contains("AUTH_REGISTRATION_CONFIRMED")) {
            return NotificationType.AUTH_REGISTRATION_CONFIRMED;
        } else if (type.contains("EMAIL_VERIFICATION_REQUESTED") || type.contains("AUTH_EMAIL_VERIFICATION_REQUESTED")) {
            return NotificationType.AUTH_EMAIL_VERIFICATION_REQUESTED;
        } else if (type.contains("EMAIL_VERIFICATION_COMPLETED") || type.contains("AUTH_EMAIL_VERIFIED")) {
            return NotificationType.EMAIL_VERIFICATION_COMPLETED;
        } else if (type.contains("PASSWORD_RESET_REQUESTED") || type.contains("AUTH_PASSWORD_RESET_REQUESTED")) {
            return NotificationType.AUTH_PASSWORD_RESET_REQUESTED;
        } else if (type.contains("PASSWORD_RESET_COMPLETED") || type.contains("AUTH_PASSWORD_RESET_COMPLETED")) {
            return NotificationType.AUTH_PASSWORD_RESET_COMPLETED;
        } else if (type.contains("ACCOUNT_SECURITY_CHANGED") || type.contains("AUTH_SECURITY_ACCOUNT_CHANGED") || type.contains("PASSWORD_CHANGED")) {
            return NotificationType.AUTH_SECURITY_ACCOUNT_CHANGED;
        } else if (type.contains("COMPANY_INVITATION")) {
            return NotificationType.COMPANY_INVITATION;
        } else if (type.contains("ROLE_ACTIVATED")) {
            return NotificationType.ROLE_ACTIVATED;
        } else if (type.contains("VERIFICATION_STAGE_APPROVED")) {
            return NotificationType.VERIFICATION_STAGE_APPROVED;
        } else if (type.contains("VERIFICATION_STAGE_REJECTED")) {
            return NotificationType.VERIFICATION_STAGE_REJECTED;
        } else if (type.contains("VERIFICATION_ACTION_REQUIRED")) {
            return NotificationType.VERIFICATION_ACTION_REQUIRED;
        } else if (type.contains("NETWORK") || type.contains("FOLLOWER")) {
            return NotificationType.NETWORK_NEW_FOLLOWER;
        } else if (type.contains("SUBSCRIPTION.ACTIVATED") || type.contains("SUBSCRIPTION_ACTIVATED")) {
            return NotificationType.SUBSCRIPTION_ACTIVATED;
        } else if (type.contains("SUBSCRIPTION.PLAN-CHANGED") || type.contains("SUBSCRIPTION.UPDATED") || type.contains("SUBSCRIPTION_UPDATED") || type.contains("SUBSCRIPTION.RESUMED") || type.contains("SUBSCRIPTION.CANCELLATION-REVERSED")) {
            return NotificationType.SUBSCRIPTION_UPDATED;
        } else if (type.contains("SUBSCRIPTION.CANCELLED") || type.contains("SUBSCRIPTION_CANCELLED") || type.contains("SUBSCRIPTION.CANCELLATION-SCHEDULED")) {
            return NotificationType.SUBSCRIPTION_CANCELLED;
        } else if (type.contains("SUBSCRIPTION.EXPIRED") || type.contains("SUBSCRIPTION_EXPIRED")) {
            return NotificationType.SUBSCRIPTION_EXPIRED;
        }
        return NotificationType.GENERAL;
    }

    private RelatedResourceType resolveResourceType(String aggregateType) {
        if (aggregateType == null) return RelatedResourceType.GENERAL;
        String upper = aggregateType.toUpperCase();
        if (upper.contains("CALENDAR")) return RelatedResourceType.CALENDAR_EVENT;
        if (upper.contains("INTERVIEW")) return RelatedResourceType.INTERVIEW;
        if (upper.contains("APPLICATION")) return RelatedResourceType.APPLICATION;
        if (upper.contains("VERIFICATION")) return RelatedResourceType.VERIFICATION_CASE;
        if (upper.contains("PROFILE") || upper.contains("NETWORK")) return RelatedResourceType.NETWORK_PROFILE;
        if (upper.contains("SUBSCRIPTION")) return RelatedResourceType.SUBSCRIPTION;
        return RelatedResourceType.GENERAL;
    }

    private String resolveTitle(IngestedDomainEvent event, NotificationType type, Map<String, Object> payload) {
        if (payload.containsKey("title") && payload.get("title") != null) {
            return String.valueOf(payload.get("title"));
        }
        return switch (type) {
            case APPLICATION_CREATED -> "Application Submitted Successfully";
            case APPLICATION_STATUS_CHANGED -> "Application Status Updated";
            case INTERVIEW_CREATED -> "New Interview Scheduled";
            case INTERVIEW_RESCHEDULED -> "Interview Rescheduled";
            case INTERVIEW_CANCELLED -> "Interview Cancelled";
            case INTERVIEW_REMINDER -> "Upcoming Interview Reminder";
            case CALENDAR_EVENT_CREATED -> "Calendar Event Added";
            case CALENDAR_EVENT_UPDATED -> "Calendar Event Modified";
            case CALENDAR_EVENT_CANCELLED -> "Calendar Event Cancelled";
            case CALENDAR_EVENT_REMINDER -> "Calendar Reminder";
            case COMPANY_APPROVED -> "Company Verification Approved";
            case COMPANY_SUSPENDED -> "Company Account Status Alert";
            case AUTH_REGISTRATION_CONFIRMED -> "Welcome to HirrApp: Registration Confirmed";
            case AUTH_EMAIL_VERIFICATION_REQUESTED -> "Verify Your HirrApp Email Address";
            case EMAIL_VERIFICATION_COMPLETED -> "Email Verification Completed";
            case AUTH_PASSWORD_RESET_REQUESTED -> "HirrApp Password Reset Requested";
            case AUTH_PASSWORD_RESET_COMPLETED -> "HirrApp Security Alert: Password Changed";
            case AUTH_SECURITY_ACCOUNT_CHANGED -> "HirrApp Security Alert: Account Settings Updated";
            case COMPANY_INVITATION -> "Workspace Collaboration Invitation";
            case ROLE_ACTIVATED -> "Workspace Role Activated";
            case SUBSCRIPTION_ACTIVATED -> "Workspace Subscription Activated";
            case SUBSCRIPTION_UPDATED -> "Subscription Plan Updated";
            case SUBSCRIPTION_CANCELLED -> "Subscription Cancellation Notice";
            case SUBSCRIPTION_EXPIRED -> "Subscription Period Expired";
            default -> "HirrApp Notification";
        };
    }

    private String resolveMessage(IngestedDomainEvent event, NotificationType type, Map<String, Object> payload) {
        if (payload.containsKey("message") && payload.get("message") != null) {
            return String.valueOf(payload.get("message"));
        }
        String company = String.valueOf(payload.getOrDefault("company", payload.getOrDefault("companyName", "the recruiting team")));
        String position = String.valueOf(payload.getOrDefault("jobTitle", "the role"));
        String status = String.valueOf(payload.getOrDefault("status", "in review"));

        return switch (type) {
            case APPLICATION_CREATED -> String.format("Your application for %s at %s has been received.", position, company);
            case APPLICATION_STATUS_CHANGED -> String.format("Your application for %s at %s has moved to status: %s.", position, company, status);
            case INTERVIEW_CREATED -> String.format("An interview has been scheduled for %s at %s.", position, company);
            case INTERVIEW_RESCHEDULED -> String.format("Your interview for %s at %s has been rescheduled.", position, company);
            case INTERVIEW_CANCELLED -> String.format("Your interview for %s at %s has been cancelled.", position, company);
            case INTERVIEW_REMINDER -> String.format("Reminder: You have an upcoming interview for %s.", position);
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED -> "Your recruitment calendar schedule has been updated.";
            case CALENDAR_EVENT_CANCELLED -> "A calendar event on your schedule has been cancelled.";
            case CALENDAR_EVENT_REMINDER -> "You have an upcoming event scheduled shortly.";
            case COMPANY_APPROVED -> "Your company account verification has been approved. You now have full access.";
            case COMPANY_SUSPENDED -> "Your company account status has been updated. Please contact support.";
            case AUTH_REGISTRATION_CONFIRMED -> "Your HirrApp account registration is confirmed.";
            case AUTH_EMAIL_VERIFICATION_REQUESTED -> "Please verify the email address associated with your HirrApp account.";
            case EMAIL_VERIFICATION_COMPLETED -> "Your HirrApp account email address has been verified.";
            case AUTH_PASSWORD_RESET_REQUESTED -> "A password reset was requested for your HirrApp account.";
            case AUTH_PASSWORD_RESET_COMPLETED -> "Your HirrApp account password was reset and prior tokens were invalidated.";
            case AUTH_SECURITY_ACCOUNT_CHANGED -> "A security-relevant setting on your HirrApp account was updated.";
            case COMPANY_INVITATION -> String.format("You have been invited to collaborate with %s on HirrApp.", company);
            case ROLE_ACTIVATED -> "Your organization workspace role has been activated.";
            case SUBSCRIPTION_ACTIVATED -> String.format("Workspace subscription for plan %s has been successfully activated.", payload.getOrDefault("planCode", "HirrApp"));
            case SUBSCRIPTION_UPDATED -> String.format("Subscription plan has been updated to %s.", payload.getOrDefault("planCode", "the new plan"));
            case SUBSCRIPTION_CANCELLED -> String.format("Subscription cancellation has been processed. Reason: %s.", payload.getOrDefault("transitionReason", "Customer request"));
            case SUBSCRIPTION_EXPIRED -> "Your workspace subscription period has expired. Please renew to restore uninterrupted access.";
            default -> "You have a new update regarding your recruitment activity.";
        };
    }
}
