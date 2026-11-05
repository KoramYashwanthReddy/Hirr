package com.hyrrapp.notification.workflow;

import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Module 20: Canonical Catalog of Authentication, Identity, Account Recovery,
 * Recruitment, and Administrative Email Workflows.
 */
@Getter
@RequiredArgsConstructor
public enum EmailWorkflowType {

    // -------------------------------------------------------------------------
    // 1. Authentication, Identity & Account Recovery Workflows
    // -------------------------------------------------------------------------
    WF_AUTH_REGISTRATION_CONFIRMED(
            "AUTHENTICATION_AND_IDENTITY",
            NotificationType.AUTH_REGISTRATION_CONFIRMED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.HIGH,
            RelatedResourceType.GENERAL,
            true,
            List.of("USER_REGISTERED", "CANDIDATE_REGISTERED", "COMPANY_REGISTERED", "AUTH_REGISTRATION_CONFIRMED"),
            "Registration confirmation and initial onboarding notice"
    ),
    WF_AUTH_EMAIL_VERIFICATION_REQUESTED(
            "AUTHENTICATION_AND_IDENTITY",
            NotificationType.AUTH_EMAIL_VERIFICATION_REQUESTED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.CRITICAL,
            RelatedResourceType.GENERAL,
            true,
            List.of("EMAIL_VERIFICATION_REQUESTED", "EMAIL_VERIFICATION_RESENT", "AUTH_EMAIL_VERIFICATION_REQUESTED"),
            "Single-use time-bounded email verification link workflow"
    ),
    WF_AUTH_EMAIL_VERIFIED(
            "AUTHENTICATION_AND_IDENTITY",
            NotificationType.EMAIL_VERIFICATION_COMPLETED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.HIGH,
            RelatedResourceType.GENERAL,
            true,
            List.of("EMAIL_VERIFICATION_COMPLETED", "AUTH_EMAIL_VERIFIED"),
            "Confirmation that an account email address has been verified"
    ),
    WF_AUTH_PASSWORD_RESET_REQUESTED(
            "ACCOUNT_RECOVERY",
            NotificationType.AUTH_PASSWORD_RESET_REQUESTED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.CRITICAL,
            RelatedResourceType.GENERAL,
            true,
            List.of("PASSWORD_RESET_REQUESTED", "AUTH_PASSWORD_RESET_REQUESTED"),
            "Anti-enumeration single-use time-bounded password-reset link workflow"
    ),
    WF_AUTH_PASSWORD_RESET_COMPLETED(
            "ACCOUNT_RECOVERY",
            NotificationType.AUTH_PASSWORD_RESET_COMPLETED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.CRITICAL,
            RelatedResourceType.GENERAL,
            true,
            List.of("PASSWORD_RESET_COMPLETED", "AUTH_PASSWORD_RESET_COMPLETED"),
            "Security confirmation after a password reset is completed (never includes password)"
    ),
    WF_AUTH_SECURITY_ACCOUNT_CHANGED(
            "AUTHENTICATION_AND_IDENTITY",
            NotificationType.AUTH_SECURITY_ACCOUNT_CHANGED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.CRITICAL,
            RelatedResourceType.GENERAL,
            true,
            List.of("ACCOUNT_SECURITY_CHANGED", "EMAIL_ADDRESS_CHANGED", "PASSWORD_CHANGED", "AUTH_SECURITY_ACCOUNT_CHANGED"),
            "Mandatory security alert for sensitive account, credential, or email changes"
    ),

    // -------------------------------------------------------------------------
    // 2. Recruitment Workflows (Applications & Interviews)
    // -------------------------------------------------------------------------
    WF_REC_APPLICATION_SUBMITTED(
            "RECRUITMENT_APPLICATIONS",
            NotificationType.APPLICATION_CREATED,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE,
            NotificationPriority.NORMAL,
            RelatedResourceType.APPLICATION,
            false,
            List.of("APPLICATION_CREATED", "APPLICATION_SUBMITTED"),
            "Candidate application submission confirmation and recruiter alert"
    ),
    WF_REC_APPLICATION_STATUS_CHANGED(
            "RECRUITMENT_APPLICATIONS",
            NotificationType.APPLICATION_STATUS_CHANGED,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE,
            NotificationPriority.HIGH,
            RelatedResourceType.APPLICATION,
            false,
            List.of("APPLICATION_STATUS_CHANGED"),
            "Candidate-visible application stage transition (strips private recruiter notes)"
    ),
    WF_REC_INTERVIEW_SCHEDULED(
            "RECRUITMENT_INTERVIEWS",
            NotificationType.INTERVIEW_CREATED,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE,
            NotificationPriority.HIGH,
            RelatedResourceType.INTERVIEW,
            false,
            List.of("INTERVIEW_CREATED", "INTERVIEW_SCHEDULED"),
            "Interview invitation and timezone-explicit schedule confirmation"
    ),
    WF_REC_INTERVIEW_RESCHEDULED(
            "RECRUITMENT_INTERVIEWS",
            NotificationType.INTERVIEW_RESCHEDULED,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE,
            NotificationPriority.HIGH,
            RelatedResourceType.INTERVIEW,
            false,
            List.of("INTERVIEW_RESCHEDULED"),
            "Updated interview schedule notification with stale-schedule suppression"
    ),
    WF_REC_INTERVIEW_CANCELLED(
            "RECRUITMENT_INTERVIEWS",
            NotificationType.INTERVIEW_CANCELLED,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE,
            NotificationPriority.HIGH,
            RelatedResourceType.INTERVIEW,
            false,
            List.of("INTERVIEW_CANCELLED"),
            "Interview cancellation notice (strips internal cancellation notes)"
    ),
    WF_REC_INTERVIEW_REMINDER(
            "RECRUITMENT_INTERVIEWS",
            NotificationType.INTERVIEW_REMINDER,
            CommunicationPurpose.SCHEDULE_AND_REMINDER,
            EmailTemplateRenderingEngine.TPL_CALENDAR_REMINDER,
            NotificationPriority.HIGH,
            RelatedResourceType.INTERVIEW,
            false,
            List.of("INTERVIEW_REMINDER"),
            "Upcoming interview session reminder"
    ),

    // -------------------------------------------------------------------------
    // 3. Administrative & Company Verification Workflows
    // -------------------------------------------------------------------------
    WF_ADMIN_ACCOUNT_SUSPENDED(
            "ADMINISTRATIVE_GOVERNANCE",
            NotificationType.COMPANY_SUSPENDED,
            CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
            EmailTemplateRenderingEngine.TPL_SECURITY_ALERT,
            NotificationPriority.CRITICAL,
            RelatedResourceType.VERIFICATION_CASE,
            true,
            List.of("COMPANY_SUSPENDED", "ACCOUNT_SUSPENDED", "ADMIN_ACCOUNT_SUSPENDED"),
            "Mandatory administrative notice when a company workspace or user account is suspended"
    ),
    WF_ADMIN_ACCOUNT_REACTIVATED(
            "ADMINISTRATIVE_GOVERNANCE",
            NotificationType.COMPANY_APPROVED,
            CommunicationPurpose.VERIFICATION_WORKFLOW,
            EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW,
            NotificationPriority.HIGH,
            RelatedResourceType.VERIFICATION_CASE,
            false,
            List.of("COMPANY_APPROVED", "ACCOUNT_REACTIVATED", "ADMIN_ACCOUNT_REACTIVATED", "ROLE_ACTIVATED"),
            "Administrative notice when a company workspace or role is approved or reactivated"
    ),
    WF_ADMIN_COMPANY_INVITATION(
            "ADMINISTRATIVE_GOVERNANCE",
            NotificationType.COMPANY_INVITATION,
            CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
            EmailTemplateRenderingEngine.TPL_COMPANY_INVITATION,
            NotificationPriority.HIGH,
            RelatedResourceType.GENERAL,
            false,
            List.of("COMPANY_INVITATION", "INVITATION_ACCEPTED", "INVITATION_REVOKED"),
            "Company team member invitation and role onboarding workflow"
    ),
    WF_ADMIN_VERIFICATION_STAGE_UPDATE(
            "ADMINISTRATIVE_GOVERNANCE",
            NotificationType.VERIFICATION_STAGE_APPROVED,
            CommunicationPurpose.VERIFICATION_WORKFLOW,
            EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW,
            NotificationPriority.HIGH,
            RelatedResourceType.VERIFICATION_CASE,
            false,
            List.of("VERIFICATION_STAGE_APPROVED", "VERIFICATION_STAGE_REJECTED", "VERIFICATION_ACTION_REQUIRED", "VERIFICATION_COMPLETED"),
            "Company verification stage review decision or action-required workflow"
    );

    private final String category;
    private final NotificationType notificationType;
    private final CommunicationPurpose communicationPurpose;
    private final String canonicalTemplateKey;
    private final NotificationPriority defaultPriority;
    private final RelatedResourceType defaultResourceType;
    private final boolean essentialSecurityNonOptOut;
    private final List<String> supportedEventTypes;
    private final String description;

    public static Optional<EmailWorkflowType> fromEventOrWorkflowKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawKey.trim().toUpperCase(Locale.ROOT);
        for (EmailWorkflowType wf : values()) {
            if (wf.name().equals(normalized)) {
                return Optional.of(wf);
            }
            if (wf.supportedEventTypes.contains(normalized)) {
                return Optional.of(wf);
            }
        }
        return Optional.empty();
    }
}

