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

        if (variables == null || variables.isEmpty()) {
            return templateContent;
        }

        String rendered = templateContent;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            String key = entry.getKey();
            String placeholder = "{{" + key + "}}";
            String rawValue = entry.getValue() != null ? String.valueOf(entry.getValue()) : "";
            boolean isRawHtmlKey = key.equalsIgnoreCase("htmlMessage") 
                                || key.toLowerCase().endsWith("html") 
                                || key.equalsIgnoreCase("rawContent");
            String finalValue = isRawHtmlKey ? rawValue : escapeHtml(rawValue);
            rendered = rendered.replace(placeholder, finalValue);
        }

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
            case GENERAL -> variables != null && variables.get("subject") != null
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
            case COMPANY_REGISTRATION_RECEIVED -> "templates/email/company-registration-received.html";
            case COMPANY_VERIFICATION_APPROVED, COMPANY_APPROVED, COMPANY_ACTIVATED -> "templates/email/company-verification-approved.html";
            case COMPANY_VERIFICATION_ACTION_REQUIRED, CHANGES_REQUESTED, DOCUMENTS_REQUIRED, DOCUMENT_REJECTED -> "templates/email/company-verification-action-required.html";
            case DOCUMENT_APPROVED -> "templates/email/company-verification-approved.html";
            case COMPANY_REJECTED -> "templates/email/company-verification-action-required.html";
            case COMPANY_TEAM_INVITATION, COMPANY_INVITATION -> "templates/email/company-invitation.html";
            case INVITATION_REMINDER -> "templates/email/invitation-reminder.html";
            case INVITATION_EXPIRING_SOON -> "templates/email/invitation-expiring-soon.html";
            case INVITATION_ACCEPTED -> "templates/email/invitation-accepted.html";
            case INVITATION_REVOKED -> "templates/email/invitation-revoked.html";
            case INVITATION_EXPIRED -> "templates/email/invitation-expired.html";
            case ROLE_ACTIVATION_RESUME -> "templates/email/role-activation-resume.html";
            case ROLE_ACTIVATED -> "templates/email/role-activated.html";
            case INVITED_USER_ACCOUNT_CREATED -> "templates/email/invited-user-account-created.html";
            case GENERAL -> "templates/email/general.html";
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
