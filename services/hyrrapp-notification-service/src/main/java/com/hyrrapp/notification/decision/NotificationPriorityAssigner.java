package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Module 31: Deterministic Notification Priority Assigner.
 * Assigns delivery priority based on explicit event rules, purpose classification,
 * and urgency deadlines, while enforcing safety fences against untrusted priority inflation.
 */
@Slf4j
@Component
public class NotificationPriorityAssigner {

    public NotificationPriority assignPriority(
            NotificationDecisionRequest request,
            CommunicationPurpose purpose,
            NotificationPriority policyDefault,
            NotificationPriority minPriority,
            NotificationPriority maxPriority
    ) {
        // 1. Determine baseline priority from purpose & type
        NotificationPriority calculated = determineBaselinePriority(request.getType(), purpose);

        // If policy default exists and is higher than calculated, consider policy default
        if (policyDefault != null && policyDefault.isHigherThan(calculated)) {
            calculated = policyDefault;
        }

        // 2. Evaluate client-requested priority if supplied
        if (request.getRequestedPriority() != null) {
            NotificationPriority requested = request.getRequestedPriority();
            // Platform safety rule: untrusted requests cannot promote optional/transactional events to CRITICAL
            if (requested == NotificationPriority.CRITICAL &&
                    purpose != CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
                log.warn("Priority inflation denied: non-security event type {} requested CRITICAL priority. Clamping to HIGH.",
                        request.getType());
                requested = NotificationPriority.HIGH;
            }

            // Clamp between min and max policy constraints
            NotificationPriority effectiveMin = minPriority != null ? minPriority : NotificationPriority.LOW;
            NotificationPriority effectiveMax = maxPriority != null ? maxPriority : NotificationPriority.CRITICAL;
            calculated = NotificationPriority.clamp(requested, effectiveMin, effectiveMax);
        }

        return calculated;
    }

    private NotificationPriority determineBaselinePriority(NotificationType type, CommunicationPurpose purpose) {
        if (type == null) {
            return NotificationPriority.NORMAL;
        }

        // Specific critical operational overrides
        switch (type) {
            case VERIFICATION_SLA_BREACHED,
                 COMPANY_SUSPENDED,
                 ADMIN_ACCOUNT_SUSPENDED,
                 AUTH_SECURITY_ACCOUNT_CHANGED,
                 AUTH_PASSWORD_RESET_REQUESTED -> {
                return NotificationPriority.CRITICAL;
            }
            case VERIFICATION_SLA_WARNING,
                 VERIFICATION_ESCALATED,
                 VERIFICATION_ACTION_REQUIRED,
                 CORRECTION_REQUEST_CREATED,
                 INTERVIEW_REMINDER,
                 CALENDAR_EVENT_REMINDER,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_RESCHEDULED -> {
                return NotificationPriority.HIGH;
            }
            case NETWORK_NEW_FOLLOWER,
                 NETWORK_COMPANY_FOLLOWER,
                 GENERAL -> {
                return NotificationPriority.LOW;
            }
            default -> {
            }
        }

        if (purpose != null) {
            return NotificationPriority.defaultForPurpose(purpose);
        }

        return NotificationPriority.NORMAL;
    }
}

