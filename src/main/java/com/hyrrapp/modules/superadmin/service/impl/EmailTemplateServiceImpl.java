package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.modules.superadmin.dto.CreateEmailTemplateRequest;
import com.hyrrapp.modules.superadmin.dto.EmailTemplateResponse;
import com.hyrrapp.modules.superadmin.dto.SendTestEmailRequest;
import com.hyrrapp.modules.superadmin.dto.UpdateEmailTemplateRequest;
import com.hyrrapp.modules.superadmin.entity.EmailTemplate;
import com.hyrrapp.modules.superadmin.repository.EmailTemplateRepository;
import com.hyrrapp.modules.superadmin.service.EmailTemplateService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service("superAdminEmailTemplateServiceImpl")
@RequiredArgsConstructor
public class EmailTemplateServiceImpl implements EmailTemplateService {

    private final EmailTemplateRepository emailTemplateRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public List<EmailTemplateResponse> getEmailTemplates(String search, String category) {
        List<EmailTemplate> templates = emailTemplateRepository.filterTemplates(search, category);
        return templates.stream()
                .map(EmailTemplateResponse::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EmailTemplateResponse getEmailTemplateById(Long id) {
        EmailTemplate template = emailTemplateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Email template not found with id: " + id));
        return EmailTemplateResponse.fromEntity(template);
    }

    @Override
    @Transactional
    public EmailTemplateResponse createEmailTemplate(CreateEmailTemplateRequest request) {
        String key = request.getTemplateKey();
        if (key == null || key.isBlank()) {
            key = request.getName().toUpperCase().replaceAll("[^A-Z0-9]", "_");
        }
        if (emailTemplateRepository.findByTemplateKey(key).isPresent()) {
            throw new IllegalArgumentException("Template with key '" + key + "' already exists.");
        }

        EmailTemplate template = new EmailTemplate();
        template.setTemplateKey(key);
        template.setName(request.getName());
        template.setDescription(request.getDescription());
        template.setCategory(request.getCategory() != null ? request.getCategory() : "User Onboarding");
        template.setSubject(request.getSubject());
        template.setHtmlContent(request.getHtmlContent());
        template.setAvailableVariables(request.getAvailableVariables());
        template.setActive(Boolean.TRUE.equals(request.getActive()));
        template.setCreatedAt(LocalDateTime.now());
        template.setUpdatedAt(LocalDateTime.now());

        EmailTemplate saved = emailTemplateRepository.save(template);

        try {
            auditLogService.logAction(1L, "superadmin@hyrrapp.com", saved.getId(), saved.getTemplateKey(),
                    "CREATE_EMAIL_TEMPLATE", "Created email template: " + saved.getName());
        } catch (Exception e) {
            log.warn("Failed to record audit log for template creation", e);
        }

        return EmailTemplateResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public EmailTemplateResponse updateEmailTemplate(Long id, UpdateEmailTemplateRequest request) {
        EmailTemplate template = emailTemplateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Email template not found with id: " + id));

        if (request.getName() != null) template.setName(request.getName());
        if (request.getDescription() != null) template.setDescription(request.getDescription());
        if (request.getCategory() != null) template.setCategory(request.getCategory());
        if (request.getSubject() != null) template.setSubject(request.getSubject());
        if (request.getHtmlContent() != null) template.setHtmlContent(request.getHtmlContent());
        if (request.getAvailableVariables() != null) template.setAvailableVariables(request.getAvailableVariables());
        template.setUpdatedAt(LocalDateTime.now());

        EmailTemplate saved = emailTemplateRepository.save(template);

        try {
            auditLogService.logAction(1L, "superadmin@hyrrapp.com", saved.getId(), saved.getTemplateKey(),
                    "UPDATE_EMAIL_TEMPLATE", "Updated email template: " + saved.getName());
        } catch (Exception e) {
            log.warn("Failed to record audit log for template update", e);
        }

        return EmailTemplateResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public EmailTemplateResponse toggleEmailTemplateStatus(Long id) {
        EmailTemplate template = emailTemplateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Email template not found with id: " + id));

        template.setActive(!template.isActive());
        template.setUpdatedAt(LocalDateTime.now());

        EmailTemplate saved = emailTemplateRepository.save(template);

        try {
            auditLogService.logAction(1L, "superadmin@hyrrapp.com", saved.getId(), saved.getTemplateKey(),
                    "TOGGLE_EMAIL_TEMPLATE", "Toggled template " + saved.getName() + " status to " + (saved.isActive() ? "Active" : "Inactive"));
        } catch (Exception e) {
            log.warn("Failed to record audit log for template toggle", e);
        }

        return EmailTemplateResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public void deleteEmailTemplate(Long id) {
        EmailTemplate template = emailTemplateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Email template not found with id: " + id));

        emailTemplateRepository.delete(template);

        try {
            auditLogService.logAction(1L, "superadmin@hyrrapp.com", template.getId(), template.getTemplateKey(),
                    "DELETE_EMAIL_TEMPLATE", "Deleted email template: " + template.getName());
        } catch (Exception e) {
            log.warn("Failed to record audit log for template deletion", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void sendTestEmail(Long id, SendTestEmailRequest request) {
        EmailTemplate template = emailTemplateRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Email template not found with id: " + id));

        log.info("Sending test email for template '{}' ({}) to recipient: {}",
                template.getName(), template.getTemplateKey(), request.getRecipientEmail());

        try {
            auditLogService.logAction(1L, "superadmin@hyrrapp.com", template.getId(), request.getRecipientEmail(),
                    "SEND_TEST_EMAIL", "Sent test email template '" + template.getName() + "' to " + request.getRecipientEmail());
        } catch (Exception e) {
            log.warn("Failed to record audit log for test email", e);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initDefaultTemplates() {
        if (emailTemplateRepository.count() > 0) {
            return;
        }

        log.info("Initializing default system email templates...");

        createIfNotExists("WELCOME_EMAIL", "Welcome Email", "Sent to new users upon account creation", "User Onboarding",
                "Welcome to Hyrr Platform, {{user_name}}!",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #dc2626;\">Welcome to Hyrr, {{user_name}}!</h2>\n" +
                        "  <p>Thank you for joining Hyrr Recruitment Platform. We are excited to have you on board.</p>\n" +
                        "  <p>Your registered email address is: <strong>{{user_email}}</strong></p>\n" +
                        "  <div style=\"margin: 25px 0;\">\n" +
                        "    <a href=\"{{login_url}}\" style=\"background-color: #dc2626; color: white; padding: 10px 20px; text-decoration: none; border-radius: 6px; font-weight: bold;\">Get Started</a>\n" +
                        "  </div>\n" +
                        "  <p style=\"color: #64748b; font-size: 13px;\">If you did not create this account, please contact support at {{support_email}}.</p>\n" +
                        "</div>",
                "{{user_name}}, {{user_email}}, {{login_url}}, {{support_email}}");

        createIfNotExists("PASSWORD_RESET", "Password Reset Request", "Sent when a user requests to reset their password", "Authentication",
                "Reset Your Hyrr Account Password",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #dc2626;\">Password Reset Request</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>We received a request to reset your password. Click the button below to set up a new password:</p>\n" +
                        "  <div style=\"margin: 25px 0;\">\n" +
                        "    <a href=\"{{reset_url}}\" style=\"background-color: #dc2626; color: white; padding: 10px 20px; text-decoration: none; border-radius: 6px; font-weight: bold;\">Reset Password</a>\n" +
                        "  </div>\n" +
                        "  <p>This link will expire in <strong>{{expire_minutes}} minutes</strong>.</p>\n" +
                        "  <p style=\"color: #64748b; font-size: 13px;\">If you did not request a password reset, please ignore this email.</p>\n" +
                        "</div>",
                "{{user_name}}, {{reset_url}}, {{expire_minutes}}, {{support_email}}");

        createIfNotExists("OTP_VERIFICATION", "OTP Security Code", "Sent when 2FA or email verification code is generated", "Authentication",
                "Your Hyrr Verification Code: {{otp_code}}",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #dc2626;\">Verification Code</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>Your one-time verification code is:</p>\n" +
                        "  <div style=\"background-color: #f8fafc; border: 1px dashed #cbd5e1; padding: 15px; text-align: center; font-size: 28px; font-weight: bold; letter-spacing: 5px; color: #0f172a; margin: 20px 0; border-radius: 6px;\">\n" +
                        "    {{otp_code}}\n" +
                        "  </div>\n" +
                        "  <p>This code is valid for <strong>{{valid_minutes}} minutes</strong>.</p>\n" +
                        "</div>",
                "{{user_name}}, {{otp_code}}, {{valid_minutes}}");

        createIfNotExists("SUSPENSION_NOTICE", "Account Suspension Notice", "Sent to users when their account is suspended", "Security",
                "Important: Notice Regarding Your Hyrr Account",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #fee2e2; background-color: #fff5f5; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #991b1b;\">Account Status Update</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>Your account ({{user_email}}) has been temporarily suspended by an administrator.</p>\n" +
                        "  <p><strong>Reason:</strong> {{suspension_reason}}</p>\n" +
                        "  <p style=\"color: #7f1d1d;\">If you believe this is an error, please reach out to {{support_email}}.</p>\n" +
                        "</div>",
                "{{user_name}}, {{user_email}}, {{suspension_reason}}, {{support_email}}");

        createIfNotExists("ACCOUNT_ACTIVATION", "Account Activation Confirmed", "Sent when an account is activated or verified", "User Onboarding",
                "Your Hyrr Account is Active",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #16a34a;\">Account Activated!</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>Great news! Your account is now fully active and ready to use.</p>\n" +
                        "  <div style=\"margin: 25px 0;\">\n" +
                        "    <a href=\"{{dashboard_url}}\" style=\"background-color: #16a34a; color: white; padding: 10px 20px; text-decoration: none; border-radius: 6px; font-weight: bold;\">Go to Dashboard</a>\n" +
                        "  </div>\n" +
                        "</div>",
                "{{user_name}}, {{dashboard_url}}");

        createIfNotExists("ADMIN_INVITATION", "Admin Portal Invitation", "Sent when a user is invited as an administrator", "System Notifications",
                "You are invited to join Hyrr Admin Portal",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #dc2626;\">Admin Invitation</h2>\n" +
                        "  <p>Hello {{invitee_name}},</p>\n" +
                        "  <p>You have been invited by {{inviter_name}} to join as an admin with role <strong>{{role_name}}</strong>.</p>\n" +
                        "  <div style=\"margin: 25px 0;\">\n" +
                        "    <a href=\"{{invite_accept_url}}\" style=\"background-color: #dc2626; color: white; padding: 10px 20px; text-decoration: none; border-radius: 6px; font-weight: bold;\">Accept Invitation</a>\n" +
                        "  </div>\n" +
                        "</div>",
                "{{invitee_name}}, {{inviter_name}}, {{role_name}}, {{invite_accept_url}}");

        createIfNotExists("PAYMENT_CONFIRMATION", "Payment Confirmation & Receipt", "Sent when payment transaction is successfully verified", "Billing & Subscriptions",
                "Payment Receipt & Confirmation — {{invoice_number}}",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #16a34a;\">Payment Received!</h2>\n" +
                        "  <p>Hello {{customer_name}},</p>\n" +
                        "  <p>Thank you for your payment. We have successfully processed your transaction.</p>\n" +
                        "  <table style=\"width: 100%; border-collapse: collapse; margin: 20px 0;\">\n" +
                        "    <tr><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9; font-weight: bold;\">Invoice No:</td><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9;\">{{invoice_number}}</td></tr>\n" +
                        "    <tr><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9; font-weight: bold;\">Amount Paid:</td><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9;\">{{currency}} {{amount}}</td></tr>\n" +
                        "    <tr><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9; font-weight: bold;\">Plan Name:</td><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9;\">{{plan_name}}</td></tr>\n" +
                        "    <tr><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9; font-weight: bold;\">Transaction ID:</td><td style=\"padding: 8px 0; border-bottom: 1px solid #f1f5f9;\">{{transaction_id}}</td></tr>\n" +
                        "  </table>\n" +
                        "  <p style=\"color: #64748b; font-size: 13px;\">If you have any billing inquiries, contact us at {{support_email}}.</p>\n" +
                        "</div>",
                "{{customer_name}}, {{invoice_number}}, {{amount}}, {{currency}}, {{plan_name}}, {{transaction_id}}, {{support_email}}");

        createIfNotExists("PAYMENT_FAILED", "Payment Failed Notice", "Sent when payment processing fails", "Billing & Subscriptions",
                "Action Required: Payment Attempt Failed — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #fee2e2; background-color: #fff5f5; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #dc2626;\">Payment Attempt Failed</h2>\n" +
                        "  <p>Hello {{customer_name}},</p>\n" +
                        "  <p>We were unable to process your recent payment of <strong>{{currency}} {{amount}}</strong> for subscription <strong>{{plan_name}}</strong>.</p>\n" +
                        "  <p><strong>Reason:</strong> {{failure_reason}}</p>\n" +
                        "  <p style=\"margin-top: 20px;\">Please update your payment method or retry the transaction to prevent service interruption.</p>\n" +
                        "</div>",
                "{{customer_name}}, {{amount}}, {{currency}}, {{plan_name}}, {{failure_reason}}, {{support_email}}");

        createIfNotExists("INVOICE_ISSUED", "Invoice Issued Notice", "Sent when a new tax invoice is generated", "Billing & Subscriptions",
                "New Invoice Issued: {{invoice_number}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #0284c7;\">Tax Invoice Issued</h2>\n" +
                        "  <p>Hello {{customer_name}},</p>\n" +
                        "  <p>A new tax invoice <strong>{{invoice_number}}</strong> for <strong>{{currency}} {{amount}}</strong> has been generated for your workspace.</p>\n" +
                        "  <p>You can view and download your invoice anytime from your HirrApp billing portal.</p>\n" +
                        "</div>",
                "{{customer_name}}, {{invoice_number}}, {{amount}}, {{currency}}, {{plan_name}}");

        createIfNotExists("RENEWAL_REMINDER", "Upcoming Renewal Reminder", "Sent 3 days prior to subscription auto-renewal", "Billing & Subscriptions",
                "Upcoming Subscription Renewal Reminder — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #0284c7;\">Subscription Renewal Notice</h2>\n" +
                        "  <p>Hello {{customer_name}},</p>\n" +
                        "  <p>Your subscription <strong>{{plan_name}}</strong> is scheduled to auto-renew on <strong>{{renewal_date}}</strong> for <strong>{{currency}} {{amount}}</strong>.</p>\n" +
                        "</div>",
                "{{customer_name}}, {{plan_name}}, {{renewal_date}}, {{amount}}, {{currency}}");

        createIfNotExists("REFUND_PROCESSED", "Refund Processed Notice", "Sent when a refund is issued and completed", "Billing & Subscriptions",
                "Refund Processed: {{refund_number}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #16a34a;\">Refund Processed</h2>\n" +
                        "  <p>Hello {{customer_name}},</p>\n" +
                        "  <p>Your refund of <strong>{{currency}} {{refund_amount}}</strong> for refund reference <strong>{{refund_number}}</strong> has been processed successfully.</p>\n" +
                        "</div>",
                "{{customer_name}}, {{refund_number}}, {{refund_amount}}, {{currency}}, {{support_email}}");

        createIfNotExists("COMPANY_VERIFICATION_SUBMITTED", "Verification Submitted Notice", "Sent when a company verification application is submitted", "Company Verification",
                "Company Verification Submitted: {{company_name}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #2563eb;\">Verification Application Submitted</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>Your company verification application for <strong>{{company_name}}</strong> (Case {{case_number}}) has been submitted and entered the compliance queue.</p>\n" +
                        "  <p>Our verification team reviews applications within standard SLA guidelines.</p>\n" +
                        "</div>",
                "{{user_name}}, {{company_name}}, {{case_number}}, {{verification_url}}");

        createIfNotExists("COMPANY_VERIFICATION_ACTION_REQUIRED", "Verification Action Required", "Sent when compliance reviewer requests corrections or documents", "Company Verification",
                "Action Required: Information Needed for {{company_name}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #fef08a; background-color: #fffbe6; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #b45309;\">Action Required: Updates Needed</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>The compliance team has requested additional information for <strong>{{company_name}}</strong> (Case {{case_number}}):</p>\n" +
                        "  <p><strong>Required Action:</strong> {{action_required}}</p>\n" +
                        "  <p>Please log in to your workspace to update the affected verification stage.</p>\n" +
                        "</div>",
                "{{user_name}}, {{company_name}}, {{case_number}}, {{action_required}}, {{verification_url}}");

        createIfNotExists("COMPANY_VERIFICATION_APPROVED", "Company Verification Approved", "Sent when company verification is successfully approved", "Company Verification",
                "Congratulations! Company Verification Approved for {{company_name}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #bbf7d0; background-color: #f0fdf4; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #15803d;\">Workspace Verification Approved!</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>We are delighted to confirm that <strong>{{company_name}}</strong> has been verified. All recruitment and hiring features are now fully unlocked.</p>\n" +
                        "</div>",
                "{{user_name}}, {{company_name}}, {{case_number}}, {{dashboard_url}}");

        createIfNotExists("COMPANY_VERIFICATION_REJECTED", "Company Verification Update", "Sent when company verification cannot be approved", "Company Verification",
                "Company Verification Decision for {{company_name}} — HirrApp",
                "<div style=\"font-family: Arial, sans-serif; padding: 20px; max-width: 600px; margin: 0 auto; border: 1px solid #fecaca; background-color: #fef2f2; border-radius: 8px;\">\n" +
                        "  <h2 style=\"color: #b91c1c;\">Verification Application Status Update</h2>\n" +
                        "  <p>Hello {{user_name}},</p>\n" +
                        "  <p>Your verification application for <strong>{{company_name}}</strong> could not be approved at this time.</p>\n" +
                        "  <p><strong>Reason:</strong> {{rejection_reason}}</p>\n" +
                        "</div>",
                "{{user_name}}, {{company_name}}, {{case_number}}, {{rejection_reason}}, {{support_email}}");
    }

    private void createIfNotExists(String key, String name, String description, String category, String subject, String html, String variables) {
        if (emailTemplateRepository.findByTemplateKey(key).isEmpty()) {
            EmailTemplate template = new EmailTemplate();
            template.setTemplateKey(key);
            template.setName(name);
            template.setDescription(description);
            template.setCategory(category);
            template.setSubject(subject);
            template.setHtmlContent(html);
            template.setAvailableVariables(variables);
            template.setActive(true);
            template.setCreatedAt(LocalDateTime.now());
            template.setUpdatedAt(LocalDateTime.now());
            emailTemplateRepository.save(template);
        }
    }
}
