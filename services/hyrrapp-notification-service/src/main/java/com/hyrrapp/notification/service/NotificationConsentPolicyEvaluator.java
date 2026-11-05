package com.hyrrapp.notification.service;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Module 15: Authoritative Notification Consent, Purpose Classification & Privacy Sanitizer.
 * Evaluates recipient preferences, communication purpose rules (essential security vs. optional),
 * fail-closed behavior on consent-store outages, and retry-time consent withdrawal.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationConsentPolicyEvaluator {

    private final NotificationPreferenceRepository preferenceRepository;

    private static final Pattern JWT_OR_BEARER_PATTERN = Pattern.compile(
            "(?i)(Bearer\\s+[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+|eyJ[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+\\.[A-Za-z0-9\\-_]+)"
    );
    private static final Pattern SECRET_KV_PATTERN = Pattern.compile(
            "(?i)(password|secret|api[_-]?key|internal[_-]?service[_-]?key)\\s*[:=]\\s*[^\\s,;\"']+"
    );

    public enum CommunicationPurpose {
        ESSENTIAL_SECURITY_AND_COMPLIANCE,
        RECRUITMENT_TRANSACTIONAL,
        SCHEDULE_AND_REMINDER,
        VERIFICATION_WORKFLOW,
        OPTIONAL_GENERAL_AND_SOCIAL
    }

    @Getter
    @Builder
    public static class ConsentDecision {
        private final boolean allowed;
        private final boolean inAppAllowed;
        private final boolean emailAllowed;
        private final CommunicationPurpose purpose;
        private final String policySource;
        private final String suppressionReason;
        private final LocalDateTime evaluatedAt;
    }

    public CommunicationPurpose classifyPurpose(NotificationType type) {
        if (type == null) {
            return CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL;
        }
        return switch (type) {
            case COMPANY_SUSPENDED,
                 VERIFICATION_ACTION_REQUIRED,
                 VERIFICATION_SLA_BREACHED,
                 EMAIL_VERIFICATION_COMPLETED,
                 AUTH_REGISTRATION_CONFIRMED,
                 AUTH_EMAIL_VERIFICATION_REQUESTED,
                 AUTH_PASSWORD_RESET_REQUESTED,
                 AUTH_PASSWORD_RESET_COMPLETED,
                 AUTH_SECURITY_ACCOUNT_CHANGED,
                 ADMIN_ACCOUNT_SUSPENDED,
                 ADMIN_ACCOUNT_REACTIVATED -> CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE;
            case APPLICATION_CREATED,
                 APPLICATION_STATUS_CHANGED,
                 INTERVIEW_CREATED,
                 INTERVIEW_RESCHEDULED,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_COMPLETED,
                 INTERVIEW_NO_SHOW -> CommunicationPurpose.RECRUITMENT_TRANSACTIONAL;
            case INTERVIEW_REMINDER,
                 CALENDAR_EVENT_CREATED,
                 CALENDAR_EVENT_UPDATED,
                 CALENDAR_EVENT_RESCHEDULED,
                 CALENDAR_EVENT_CANCELLED,
                 CALENDAR_PARTICIPANT_INVITED,
                 CALENDAR_INVITATION_ACCEPTED,
                 CALENDAR_INVITATION_DECLINED,
                 CALENDAR_ATTENDANCE_RECORDED,
                 CALENDAR_EVENT_REMINDER,
                 VERIFICATION_SLA_WARNING,
                 VERIFICATION_ESCALATED -> CommunicationPurpose.SCHEDULE_AND_REMINDER;
            case VERIFICATION_CASE_CREATED,
                 VERIFICATION_STARTED,
                 VERIFICATION_STAGE_AVAILABLE,
                 VERIFICATION_STAGE_SUBMITTED,
                 VERIFICATION_STAGE_APPROVED,
                 VERIFICATION_STAGE_REJECTED,
                 VERIFICATION_STATUS_CHANGED,
                 VERIFICATION_COMPLETED,
                 VERIFICATION_EVIDENCE_UPLOADED,
                 CORRECTION_REQUEST_CREATED,
                 CORRECTION_REQUEST_UPDATED,
                 CORRECTION_RESPONSE_SUBMITTED,
                 VERIFICATION_RESUBMITTED,
                 ADDITIONAL_CORRECTION_REQUIRED,
                 VERIFICATION_CASE_ASSIGNED,
                 VERIFICATION_REVIEWER_REASSIGNED,
                 VERIFICATION_REVIEWER_ACTION_REQUIRED,
                 VERIFICATION_MESSAGE_RECEIVED,
                 CLARIFICATION_REQUESTED,
                 COMPANY_APPROVED,
                 COMPANY_VERIFICATION_REJECTED,
                 COMPANY_STATUS_CHANGED,
                 COMPANY_REGISTRATION_RECEIVED,
                 VERIFICATION_REVERIFICATION_REQUIRED -> CommunicationPurpose.VERIFICATION_WORKFLOW;
            default -> CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL;
        };
    }

    public ConsentDecision evaluate(Long userId, NotificationType type) {
        CommunicationPurpose purpose = classifyPurpose(type);
        LocalDateTime now = LocalDateTime.now();

        Optional<NotificationPreference> prefOpt;
        try {
            prefOpt = preferenceRepository.findByUserId(userId);
        } catch (Exception ex) {
            log.error("Consent store unavailable while evaluating notification eligibility for user ID {} and purpose {}: {}",
                    userId, purpose, ex.getMessage());
            if (purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
                return ConsentDecision.builder()
                        .allowed(true)
                        .inAppAllowed(true)
                        .emailAllowed(true)
                        .purpose(purpose)
                        .policySource("MANDATORY_SECURITY_POLICY_FALLBACK")
                        .evaluatedAt(now)
                        .build();
            }
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(false)
                    .emailAllowed(false)
                    .purpose(purpose)
                    .policySource("FAIL_CLOSED_CONSENT_UNAVAILABLE")
                    .suppressionReason("CONSENT_SOURCE_UNAVAILABLE_FAIL_CLOSED")
                    .evaluatedAt(now)
                    .build();
        }

        // Essential security/compliance notifications bypass optional category/global opt-outs
        if (purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
            return ConsentDecision.builder()
                    .allowed(true)
                    .inAppAllowed(true)
                    .emailAllowed(true)
                    .purpose(purpose)
                    .policySource("MANDATORY_SECURITY_POLICY")
                    .evaluatedAt(now)
                    .build();
        }

        if (prefOpt.isEmpty()) {
            return ConsentDecision.builder()
                    .allowed(true)
                    .inAppAllowed(true)
                    .emailAllowed(true)
                    .purpose(purpose)
                    .policySource("DEFAULT_OPT_IN_POLICY")
                    .evaluatedAt(now)
                    .build();
        }

        NotificationPreference pref = prefOpt.get();
        if (!pref.isEnabled()) {
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(false)
                    .emailAllowed(false)
                    .purpose(purpose)
                    .policySource("USER_PREFERENCE_DB")
                    .suppressionReason("GLOBAL_NOTIFICATIONS_DISABLED")
                    .evaluatedAt(now)
                    .build();
        }

        if (!isCategoryEnabled(pref, type)) {
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(false)
                    .emailAllowed(false)
                    .purpose(purpose)
                    .policySource("USER_PREFERENCE_DB")
                    .suppressionReason("CATEGORY_OPT_OUT:" + (type != null ? type.name() : "UNKNOWN"))
                    .evaluatedAt(now)
                    .build();
        }

        boolean inApp = pref.isInAppNotificationsEnabled();
        boolean email = pref.isEmailNotificationsEnabled();
        if (!inApp && !email) {
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(false)
                    .emailAllowed(false)
                    .purpose(purpose)
                    .policySource("USER_PREFERENCE_DB")
                    .suppressionReason("ALL_CHANNELS_DISABLED")
                    .evaluatedAt(now)
                    .build();
        }

        return ConsentDecision.builder()
                .allowed(true)
                .inAppAllowed(inApp)
                .emailAllowed(email)
                .purpose(purpose)
                .policySource("USER_PREFERENCE_DB")
                .evaluatedAt(now)
                .build();
    }

    /**
     * Re-evaluates consent immediately prior to retrying a queued/failed delivery record.
     * Prevents TOCTOU delivery after consent withdrawal or notification deadline expiration.
     */
    public ConsentDecision evaluateForRetry(Long userId, Notification notification) {
        LocalDateTime now = LocalDateTime.now();
        if (notification != null && notification.getExpiresAt() != null && notification.getExpiresAt().isBefore(now)) {
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(false)
                    .emailAllowed(false)
                    .purpose(classifyPurpose(notification.getType()))
                    .policySource("EXPIRATION_POLICY")
                    .suppressionReason("NOTIFICATION_EXPIRED_BEFORE_RETRY")
                    .evaluatedAt(now)
                    .build();
        }
        NotificationType type = notification != null ? notification.getType() : NotificationType.GENERAL;
        ConsentDecision decision = evaluate(userId, type);
        if (decision.isAllowed() && !decision.isEmailAllowed()) {
            return ConsentDecision.builder()
                    .allowed(false)
                    .inAppAllowed(decision.isInAppAllowed())
                    .emailAllowed(false)
                    .purpose(decision.getPurpose())
                    .policySource(decision.getPolicySource())
                    .suppressionReason("EMAIL_CONSENT_WITHDRAWN_BEFORE_RETRY")
                    .evaluatedAt(now)
                    .build();
        }
        return decision;
    }

    public boolean isCategoryEnabled(NotificationPreference pref, NotificationType type) {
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

    /**
     * Redacts accidentally embedded JWTs, Bearer tokens, or key=secret pairs from notification text or logs.
     */
    public String sanitizeSensitiveContent(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        String sanitized = JWT_OR_BEARER_PATTERN.matcher(raw).replaceAll("[REDACTED_TOKEN]");
        sanitized = SECRET_KV_PATTERN.matcher(sanitized).replaceAll("$1=[REDACTED_SECRET]");
        return sanitized;
    }

    /**
     * Masks email addresses for privacy-safe operational logging (e.g., "alice@example.com" -> "al***@example.com").
     */
    public String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "[none]";
        }
        int atIdx = email.indexOf('@');
        if (atIdx <= 1) {
            return "***";
        }
        String prefix = email.substring(0, Math.min(2, atIdx));
        return prefix + "***" + email.substring(atIdx);
    }
}

