package com.hyrrapp.modules.email.template.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class EmailTemplateServiceImpl implements EmailTemplateService {

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    @Override
    public String render(EmailType emailType, Map<String, Object> variables) {
        if (emailType == null) {
            throw new IllegalArgumentException("emailType must not be null");
        }

        String templatePath = getTemplatePath(emailType);
        String templateContent = loadTemplate(templatePath);

        Map<String, Object> safeVars = new java.util.HashMap<>();
        if (variables != null) {
            variables.forEach((k, v) -> {
                if (k != null && v != null) {
                    safeVars.put(k, v);
                }
            });
        }

        // Alias & default mapping for general template placeholders
        if (!safeVars.containsKey("name") && safeVars.containsKey("userName")) safeVars.put("name", safeVars.get("userName"));
        if (!safeVars.containsKey("userName") && safeVars.containsKey("name")) safeVars.put("userName", safeVars.get("name"));

        if (!safeVars.containsKey("noticeTitle") && safeVars.containsKey("title")) safeVars.put("noticeTitle", safeVars.get("title"));
        if (!safeVars.containsKey("title") && safeVars.containsKey("noticeTitle")) safeVars.put("title", safeVars.get("noticeTitle"));

        if (!safeVars.containsKey("toEmail") && safeVars.containsKey("recipientEmail")) safeVars.put("toEmail", safeVars.get("recipientEmail"));
        if (!safeVars.containsKey("toEmail") && safeVars.containsKey("email")) safeVars.put("toEmail", safeVars.get("email"));

        if (!safeVars.containsKey("htmlMessage") && safeVars.containsKey("message")) {
            String msg = String.valueOf(safeVars.get("message"));
            safeVars.put("htmlMessage", "<p style=\"margin:0; font-size:14.5px; color:#475569; line-height:1.65;\">" + escapeHtml(msg) + "</p>");
        }

        if (!safeVars.containsKey("noticeRef")) safeVars.put("noticeRef", "NTF-" + (System.currentTimeMillis() % 100000));
        if (!safeVars.containsKey("noticePriority")) safeVars.put("noticePriority", "Standard");
        if (!safeVars.containsKey("releaseNotesUrl")) safeVars.put("releaseNotesUrl", "/app/user/notifications/notifications.html");
        if (!safeVars.containsKey("statusPageUrl")) safeVars.put("statusPageUrl", "/app/user/dashboard/dashboard.html");
        if (!safeVars.containsKey("supportUrl")) safeVars.put("supportUrl", "/app/user/help/help.html");

        String rendered = templateContent;
        for (Map.Entry<String, Object> entry : safeVars.entrySet()) {
            String key = entry.getKey();
            String placeholder = "{{" + key + "}}";
            String rawValue = entry.getValue() != null ? String.valueOf(entry.getValue()) : "";
            boolean isRawHtmlKey = key.equalsIgnoreCase("htmlMessage") 
                                || key.toLowerCase().endsWith("html") 
                                || key.equalsIgnoreCase("rawContent");
            String finalValue = isRawHtmlKey ? rawValue : escapeHtml(rawValue);
            rendered = rendered.replace(placeholder, finalValue);
        }

        // Cleanly strip any remaining unreplaced {{...}} placeholders so raw template tags never leak
        rendered = rendered.replaceAll("\\{\\{[a-zA-Z0-9_]+\\}\\}", "");

        return rendered;
    }

    @Override
    public String getDefaultSubject(EmailType emailType, Map<String, Object> variables) {
        if (emailType == null) {
            return "Hyrr Notification";
        }

        String company = variables != null && variables.get("company") != null
                ? String.valueOf(variables.get("company")).trim()
                : "";

        return switch (emailType) {
            case WELCOME -> "Welcome to Hyrr";
            case ADMIN_WELCOME -> "Welcome to Hyrr - Administrator Account & Credentials";
            case PASSWORD_RESET -> "Hyrr - Password Reset Request";
            case OTP -> "Hyrr - Email Verification Code";
            case APPLICATION_CREATED -> company.isEmpty()
                    ? "Hyrr - New Application Tracked"
                    : "Hyrr - New Application Tracked: " + company;
            case APPLICATION_STATUS_CHANGED -> company.isEmpty()
                    ? "Hyrr - Application Status Updated"
                    : "Hyrr - Application Status Updated: " + company;
            case APPLICATION_WITHDRAWN -> company.isEmpty()
                    ? "Hyrr - Application Withdrawn"
                    : "Hyrr - Application Withdrawn: " + company;
            case RECRUITER_ASSIGNED -> "Hyrr - Candidate Assigned to Recruiter";
            case JOB_ALERT -> "Hyrr - New Matching Jobs Alert";
            case JOB_CLOSING_SOON -> "Hyrr - Job Posting Closing Soon";
            case JOB_PUBLISHED -> "Hyrr - Job Posting Published";
            case JOB_EXPIRED -> "Hyrr - Job Posting Expired";
            case INTERVIEW_CREATED -> company.isEmpty()
                    ? "Hyrr - Interview Scheduled"
                    : "Hyrr - Interview Scheduled with " + company;
            case INTERVIEW_RESCHEDULED -> company.isEmpty()
                    ? "Hyrr - Interview Rescheduled"
                    : "Hyrr - Interview Rescheduled with " + company;
            case INTERVIEW_CANCELLED -> company.isEmpty()
                    ? "Hyrr - Interview Cancelled"
                    : "Hyrr - Interview Cancelled with " + company;
            case INTERVIEW_COMPLETED -> company.isEmpty()
                    ? "Hyrr - Interview Completed"
                    : "Hyrr - Interview Completed: " + company;
            case INTERVIEW_NO_SHOW -> company.isEmpty()
                    ? "Hyrr - Interview Update"
                    : "Hyrr - Interview Update: " + company;
            case INTERVIEW_REMINDER -> company.isEmpty()
                    ? "Hyrr - Upcoming Interview Reminder"
                    : "Hyrr - Upcoming Interview Reminder: " + company;
            case CALENDAR_EVENT_CREATED -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Calendar Event Scheduled: " + eventTitle;
            }
            case CALENDAR_EVENT_UPDATED -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Calendar Event Updated: " + eventTitle;
            }
            case CALENDAR_EVENT_RESCHEDULED -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Calendar Event Rescheduled: " + eventTitle;
            }
            case CALENDAR_EVENT_CANCELLED -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Calendar Event Cancelled: " + eventTitle;
            }
            case CALENDAR_EVENT_REMINDER -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Upcoming Event Reminder: " + eventTitle;
            }
            case CALENDAR_PARTICIPANT_INVITED -> {
                String eventTitle = variables != null && variables.get("eventTitle") != null
                        ? String.valueOf(variables.get("eventTitle")).trim()
                        : "Event";
                yield "Hyrr - Invitation to Event: " + eventTitle;
            }
            case CALENDAR_INVITATION_ACCEPTED -> "Hyrr - Event Invitation Accepted";
            case CALENDAR_INVITATION_DECLINED -> "Hyrr - Event Invitation Declined";
            case COMPANY_REGISTRATION_RECEIVED -> "Welcome to HirrApp — Company Registration Received";
            case COMPANY_VERIFICATION_APPROVED -> "HirrApp — Company Verification Approved!";
            case COMPANY_VERIFICATION_ACTION_REQUIRED -> "HirrApp — Action Required: Company Verification Updates Needed";
            case COMPANY_TEAM_INVITATION, COMPANY_INVITATION -> {
                String compName = variables != null && variables.get("companyName") != null
                        ? String.valueOf(variables.get("companyName")).trim()
                        : company;
                yield compName.isEmpty()
                        ? "You're invited to join a company workspace on HirrApp"
                        : "You're invited to join " + compName + " on HirrApp";
            }
            case INVITATION_REMINDER -> "Reminder: Your HirrApp invitation is waiting";
            case INVITATION_EXPIRING_SOON -> "Your HirrApp invitation expires soon";
            case INVITATION_ACCEPTED -> {
                String uName = variables != null && variables.get("userName") != null
                        ? String.valueOf(variables.get("userName")).trim()
                        : "A user";
                yield uName + " accepted your HirrApp invitation";
            }
            case INVITATION_REVOKED -> "Your HirrApp invitation has been revoked";
            case INVITATION_EXPIRED -> "Your HirrApp invitation has expired";
            case ROLE_ACTIVATION_RESUME -> "Complete your HirrApp role setup";
            case ROLE_ACTIVATED -> {
                String rName = variables != null && variables.get("role") != null
                        ? String.valueOf(variables.get("role")).trim()
                        : "Team";
                String cName = variables != null && variables.get("companyName") != null
                        ? String.valueOf(variables.get("companyName")).trim()
                        : "the workspace";
                yield "Your " + rName + " role at " + cName + " is now active";
            }
            case INVITED_USER_ACCOUNT_CREATED -> "Welcome to HirrApp";
            case CHANGES_REQUESTED -> "HirrApp — Action Required: Verification Changes Requested";
            case DOCUMENTS_REQUIRED -> "HirrApp — Action Required: Verification Documents Required";
            case DOCUMENT_APPROVED -> "HirrApp — Verification Document Approved";
            case DOCUMENT_REJECTED -> "HirrApp — Verification Document Update Requested";
            case COMPANY_APPROVED, COMPANY_ACTIVATED -> "HirrApp — Company Workspace Approved & Activated!";
            case COMPANY_REJECTED -> "HirrApp — Company Verification Update";
            case PAYMENT_CONFIRMATION -> "Payment Receipt & Confirmation — HirrApp";
            case PAYMENT_FAILED -> "Action Required: Payment Attempt Failed — HirrApp";
            case PAYMENT_ACTION_REQUIRED -> "Action Required: Billing Verification Needed — HirrApp";
            case INVOICE_ISSUED -> "New Invoice Issued — HirrApp";
            case INVOICE_AVAILABLE -> "Your Invoice is Available — HirrApp";
            case RENEWAL_REMINDER -> "Upcoming Subscription Renewal Reminder — HirrApp";
            case RENEWAL_CONFIRMATION -> "Subscription Renewed Successfully — HirrApp";
            case RENEWAL_FAILED -> "Subscription Renewal Failed — HirrApp";
            case SUBSCRIPTION_ACTIVATED -> "Subscription Activated — HirrApp";
            case SUBSCRIPTION_UPDATED -> "Subscription Updated — HirrApp";
            case CANCELLATION_SCHEDULED -> "Subscription Cancellation Scheduled — HirrApp";
            case CANCELLATION_COMPLETED -> "Subscription Cancellation Completed — HirrApp";
            case SUBSCRIPTION_EXPIRED -> "Subscription Expired — HirrApp";
            case GRACE_PERIOD_STARTED -> "Grace Period Started: Payment Update Needed — HirrApp";
            case REFUND_REQUESTED -> "Refund Request Received — HirrApp";
            case REFUND_PROCESSED -> "Refund Processed — HirrApp";
            case REFUND_FAILED -> "Refund Processing Failed — HirrApp";
            case VERIFICATION_SUBMITTED -> "HirrApp — Company Verification Application Submitted";
            case VERIFICATION_REVIEW_STARTED -> "HirrApp — Company Verification Review In Progress";
            case VERIFICATION_RESUBMITTED -> "HirrApp — Company Verification Application Resubmitted";
            case VERIFICATION_ASSIGNED -> "HirrApp — Company Verification Case Assigned";
            case VERIFICATION_REASSIGNED -> "HirrApp — Company Verification Case Reassigned";
            case VERIFICATION_DEADLINE_APPROACHING -> "HirrApp — Verification Review Deadline Approaching";
            case VERIFICATION_OVERDUE -> "HirrApp — Urgent: Verification Review Overdue";
            case VERIFICATION_ESCALATED -> "HirrApp — Urgent: Verification Case Escalated";
            case VERIFICATION_REVERIFICATION_REQUIRED -> "HirrApp — Action Required: Company Reverification Required";
            case OFFER_DELIVERED -> "Formal Employment Offer Extended";
            case OFFER_ACCEPTED -> "Formal Offer Accepted";
            case OFFER_DECLINED -> "Offer Declined";
            case OFFER_NEGOTIATION_SUBMITTED -> "Offer Counterproposal Submitted";
            case OFFER_EXPIRED -> "Offer Response Deadline Expired";
            case OFFER_WITHDRAWN -> "Employment Offer Rescinded";
            case OFFER_DEADLINE_EXTENDED -> "Offer Deadline Extended";
            case PRE_HIRE_VERIFICATION_INITIATED -> "HirrApp — Onboarding & Pre-Hire Verification Initiated";
            case PRE_HIRE_ADDITIONAL_INFO_REQUIRED -> "Action Required: Additional Verification Information Needed — HirrApp";
            case FINAL_HIRING_CONFIRMED -> "Welcome to the Team! Final Hiring Confirmation — HirrApp";
            case REFERRAL_SUBMITTED -> "HirrApp — Candidate Referral Submitted";
            case REFERRAL_QUALIFIED -> "HirrApp — Candidate Referral Qualified";
            case REFERRAL_COMPLETED -> "HirrApp — Referral Milestone Completed";
            case REFERRAL_CREDIT_AWARD_ISSUED -> "HirrApp — New Referral Credits Awarded";
            case REFERRAL_CREDIT_AWARD_MATURED -> "HirrApp — Referral Credits Matured & Available";
            case REFERRAL_CREDIT_AWARD_EXPIRED -> "HirrApp Notice — Referral Credits Expired";
            case REFERRAL_CREDIT_CONSUMED -> "HirrApp — Hirr Credits Deducted";
            case REFERRAL_CREDIT_REFUNDED -> "HirrApp — Hirr Credits Refunded";
            case REFERRAL_CREDIT_REDEMPTION_SUCCEEDED -> "HirrApp — Credit Redemption Succeeded";
            case REFERRAL_CREDIT_REDEMPTION_FAILED -> "HirrApp Notice — Credit Redemption Failed";
            case REFERRAL_DISPUTE_ADJUSTED -> "HirrApp — Referral Dispute Resolution Adjustment";
            default -> variables != null && variables.get("subject") != null
                    ? String.valueOf(variables.get("subject")).trim()
                    : "Hyrr Notification";
        };
    }

    private String getTemplatePath(EmailType emailType) {
        return switch (emailType) {
            case WELCOME -> "templates/email/welcome.html";
            case ADMIN_WELCOME -> "templates/email/admin-welcome.html";
            case PASSWORD_RESET -> "templates/email/password-reset.html";
            case OTP -> "templates/email/otp.html";
            case APPLICATION_CREATED -> "templates/email/application-created.html";
            case APPLICATION_STATUS_CHANGED -> "templates/email/application-status-changed.html";
            case INTERVIEW_CREATED -> "templates/email/interview-created.html";
            case INTERVIEW_RESCHEDULED -> "templates/email/interview-rescheduled.html";
            case INTERVIEW_CANCELLED -> "templates/email/interview-cancelled.html";
            case INTERVIEW_COMPLETED -> "templates/email/interview-completed.html";
            case INTERVIEW_NO_SHOW -> "templates/email/interview-no-show.html";
            case INTERVIEW_REMINDER -> "templates/email/interview-reminder.html";
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED -> "templates/email/calendar-event-created.html";
            case CALENDAR_EVENT_RESCHEDULED -> "templates/email/calendar-event-rescheduled.html";
            case CALENDAR_EVENT_CANCELLED -> "templates/email/calendar-event-cancelled.html";
            case CALENDAR_EVENT_REMINDER -> "templates/email/calendar-event-reminder.html";
            case CALENDAR_PARTICIPANT_INVITED, CALENDAR_INVITATION_ACCEPTED, CALENDAR_INVITATION_DECLINED ->
                    "templates/email/calendar-participant-invited.html";
            case COMPANY_REGISTRATION_RECEIVED -> "templates/email/company-registration-received.html";
            case COMPANY_VERIFICATION_APPROVED, COMPANY_APPROVED, COMPANY_ACTIVATED -> "templates/email/company-verification-approved.html";
            case COMPANY_VERIFICATION_ACTION_REQUIRED, CHANGES_REQUESTED, DOCUMENTS_REQUIRED, DOCUMENT_REJECTED -> "templates/email/company-verification-action-required.html";
            case DOCUMENT_APPROVED -> "templates/email/company-verification-approved.html";
            case COMPANY_REJECTED -> "templates/email/company-verification-action-required.html";
            case VERIFICATION_SUBMITTED, VERIFICATION_REVIEW_STARTED, VERIFICATION_RESUBMITTED,
                    VERIFICATION_ASSIGNED, VERIFICATION_REASSIGNED, VERIFICATION_DEADLINE_APPROACHING,
                    VERIFICATION_OVERDUE, VERIFICATION_ESCALATED, VERIFICATION_REVERIFICATION_REQUIRED ->
                    "templates/email/company-verification-notice.html";
            case COMPANY_TEAM_INVITATION, COMPANY_INVITATION -> "templates/email/company-invitation.html";
            case INVITATION_REMINDER -> "templates/email/invitation-reminder.html";
            case INVITATION_EXPIRING_SOON -> "templates/email/invitation-expiring-soon.html";
            case INVITATION_ACCEPTED -> "templates/email/invitation-accepted.html";
            case INVITATION_REVOKED -> "templates/email/invitation-revoked.html";
            case INVITATION_EXPIRED -> "templates/email/invitation-expired.html";
            case ROLE_ACTIVATION_RESUME -> "templates/email/role-activation-resume.html";
            case ROLE_ACTIVATED -> "templates/email/role-activated.html";
            case INVITED_USER_ACCOUNT_CREATED -> "templates/email/invited-user-account-created.html";
            case INVOICE_ISSUED, INVOICE_AVAILABLE -> "templates/email/invoice-issued.html";
            default -> "templates/email/general.html";
        };
    }

    private String loadTemplate(String templatePath) {
        return templateCache.computeIfAbsent(templatePath, path -> {
            try {
                ClassPathResource resource = new ClassPathResource(path);
                try (InputStream inputStream = resource.getInputStream()) {
                    return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
                }
            } catch (Exception ex) {
                log.error("Failed to load email template from path: {}", path, ex);
                throw new ResourceNotFoundException("Email template not found: " + path);
            }
        });
    }

    private String escapeHtml(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(Math.max(16, input.length()));
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#x27;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
