package com.hyrrapp.modules.email.template;

import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.template.impl.EmailTemplateServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTemplateServiceTest {

    private EmailTemplateService emailTemplateService;

    @BeforeEach
    void setUp() {
        emailTemplateService = new EmailTemplateServiceImpl();
    }

    @Test
    @DisplayName("EmailTemplateService: should render welcome email with variable substitution")
    void testRenderWelcomeTemplate() {
        Map<String, Object> variables = Map.of(
                "name", "Alice",
                "email", "alice@hirrapp.com",
                "actionUrl", "https://app.hirrapp.com/dashboard"
        );
        String html = emailTemplateService.render(EmailType.WELCOME, variables);

        assertThat(html).isNotNull();
        assertThat(html).contains("Welcome to HirrApp");
        assertThat(html).contains("Alice");
        assertThat(html).contains("role=\"presentation\"");
        assertThat(html).contains("max-width: 600px");
        assertThat(html).doesNotContain("<script>");
        assertThat(html).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should render application-created email with company and status")
    void testRenderApplicationCreatedTemplate() {
        Map<String, Object> variables = Map.of(
                "name", "Alice",
                "company", "Google",
                "jobTitle", "Senior Software Engineer",
                "status", "APPLIED",
                "email", "alice@hirrapp.com",
                "actionUrl", "https://app.hirrapp.com/candidate/applications/101"
        );
        String html = emailTemplateService.render(EmailType.APPLICATION_CREATED, variables);

        assertThat(html).isNotNull();
        assertThat(html).contains("Google");
        assertThat(html).contains("Senior Software Engineer");
        assertThat(html).contains("role=\"presentation\"");
        assertThat(html).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should render application status changed email with new status")
    void testRenderApplicationStatusChangedTemplate() {
        Map<String, Object> variables = Map.of(
                "name", "Bob",
                "company", "Netflix",
                "jobTitle", "Staff Distributed Systems Engineer",
                "status", "INTERVIEWING",
                "email", "bob@hirrapp.com",
                "actionUrl", "https://app.hirrapp.com/candidate/applications/102"
        );
        String html = emailTemplateService.render(EmailType.APPLICATION_STATUS_CHANGED, variables);

        assertThat(html).isNotNull();
        assertThat(html).contains("Netflix");
        assertThat(html).contains("Staff Distributed Systems Engineer");
        assertThat(html).contains("INTERVIEWING");
        assertThat(html).contains("Application Status Updated");
        assertThat(html).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should escape malicious HTML/script characters to prevent XSS injection")
    void testEscapeHtmlSecurity() {
        Map<String, Object> variables = Map.of(
                "name", "Alice",
                "company", "<script>alert('attack')</script>",
                "jobTitle", "Engineer & Developer \"Specialist\"",
                "status", "APPLIED"
        );
        String html = emailTemplateService.render(EmailType.APPLICATION_CREATED, variables);

        assertThat(html).doesNotContain("<script>");
        assertThat(html).contains("&lt;script&gt;alert(&#x27;attack&#x27;)&lt;/script&gt;");
        assertThat(html).contains("Engineer &amp; Developer &quot;Specialist&quot;");
    }

    @Test
    @DisplayName("EmailTemplateService: should generate appropriate default subjects")
    void testGetDefaultSubjects() {
        Map<String, Object> variables = Map.of("company", "Amazon");

        assertThat(emailTemplateService.getDefaultSubject(EmailType.WELCOME, variables))
                .isEqualTo("Welcome to Hyrr");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.PASSWORD_RESET, variables))
                .isEqualTo("Hyrr - Password Reset Request");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.APPLICATION_CREATED, variables))
                .isEqualTo("Hyrr - New Application Tracked: Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.APPLICATION_STATUS_CHANGED, variables))
                .isEqualTo("Hyrr - Application Status Updated: Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.INTERVIEW_CREATED, variables))
                .isEqualTo("Hyrr - Interview Scheduled with Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.INTERVIEW_RESCHEDULED, variables))
                .isEqualTo("Hyrr - Interview Rescheduled with Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.INTERVIEW_CANCELLED, variables))
                .isEqualTo("Hyrr - Interview Cancelled with Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.INTERVIEW_COMPLETED, variables))
                .isEqualTo("Hyrr - Interview Completed: Amazon");
        assertThat(emailTemplateService.getDefaultSubject(EmailType.INTERVIEW_REMINDER, variables))
                .isEqualTo("Hyrr - Upcoming Interview Reminder: Amazon");
    }

    @Test
    @DisplayName("EmailTemplateService: should render company invitation lifecycle templates with variable substitution")
    void testRenderCompanyInvitationTemplates() {
        Map<String, Object> vars = Map.of(
                "recipientName", "Sarah Connor",
                "inviterName", "John Doe",
                "companyName", "Cyberdyne Systems",
                "role", "Senior Hiring Manager",
                "targetRole", "Senior Hiring Manager",
                "department", "Engineering",
                "expirationDate", "Sep 29, 2026",
                "expiresAt", "Sep 29, 2026 23:59",
                "acceptUrl", "http://localhost:8080/auth/register?token=xyz",
                "currentYear", 2026
        );

        String companyInvHtml = emailTemplateService.render(EmailType.COMPANY_INVITATION, vars);
        assertThat(companyInvHtml).contains("Sarah Connor").contains("Cyberdyne Systems").contains("John Doe");
        assertThat(companyInvHtml).contains("max-width: 600px");
        assertThat(companyInvHtml).doesNotContain("{{");

        String reminderHtml = emailTemplateService.render(EmailType.INVITATION_REMINDER, vars);
        assertThat(reminderHtml).contains("Sarah Connor").contains("Cyberdyne Systems");
        assertThat(reminderHtml).doesNotContain("{{");

        String expiringHtml = emailTemplateService.render(EmailType.INVITATION_EXPIRING_SOON, vars);
        assertThat(expiringHtml).contains("Cyberdyne Systems");
        assertThat(expiringHtml).doesNotContain("{{");

        String acceptedHtml = emailTemplateService.render(EmailType.INVITATION_ACCEPTED, Map.of(
                "userName", "Sarah Connor", "email", "sarah@cyberdyne.com", "companyName", "Cyberdyne Systems", "role", "Senior Hiring Manager"
        ));
        assertThat(acceptedHtml).contains("Sarah Connor").contains("Cyberdyne Systems");
        assertThat(acceptedHtml).doesNotContain("{{");

        String revokedHtml = emailTemplateService.render(EmailType.INVITATION_REVOKED, vars);
        assertThat(revokedHtml).contains("Sarah Connor").contains("Cyberdyne Systems");
        assertThat(revokedHtml).doesNotContain("{{");

        String expiredHtml = emailTemplateService.render(EmailType.INVITATION_EXPIRED, vars);
        assertThat(expiredHtml).contains("Cyberdyne Systems");
        assertThat(expiredHtml).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should render security templates with clean minimal design")
    void testRenderSecurityTemplates() {
        // OTP template
        String otpHtml = emailTemplateService.render(EmailType.OTP, Map.of(
                "email", "dev@hirrapp.com",
                "code", "849201"
        ));
        assertThat(otpHtml).contains("849201");
        assertThat(otpHtml).contains("dev@hirrapp.com");
        assertThat(otpHtml).contains("HirrApp");
        assertThat(otpHtml).contains("role=\"presentation\"");
        assertThat(otpHtml).doesNotContain("{{");

        // Password reset template
        String resetHtml = emailTemplateService.render(EmailType.PASSWORD_RESET, Map.of(
                "name", "Dr. Maya",
                "resetLink", "https://app.hirrapp.com/auth/reset-password?token=abc-123"
        ));
        assertThat(resetHtml).contains("Dr. Maya");
        assertThat(resetHtml).contains("https://app.hirrapp.com/auth/reset-password?token=abc-123");
        assertThat(resetHtml).contains("Reset Password");
        assertThat(resetHtml).doesNotContain("{{");

        // Admin welcome template
        String adminHtml = emailTemplateService.render(EmailType.ADMIN_WELCOME, Map.of(
                "companyName", "Acme Corporation",
                "email", "admin@acme.com",
                "loginUrl", "https://app.hirrapp.com/login",
                "orgId", "ORG-9876",
                "roleName", "Workspace Administrator"
        ));
        assertThat(adminHtml).contains("Acme Corporation");
        assertThat(adminHtml).contains("ORG-9876");
        assertThat(adminHtml).contains("Workspace Administrator");
        assertThat(adminHtml).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should render interview and calendar templates with clean minimal design")
    void testRenderInterviewAndCalendarTemplates() {
        // Interview created
        String interviewHtml = emailTemplateService.render(EmailType.INTERVIEW_CREATED, Map.of(
                "name", "Elena Rostova",
                "company", "DeepMind",
                "jobTitle", "Staff Research Engineer",
                "round", "System Design & Architecture",
                "interviewType", "Video Conference",
                "scheduledAt", "November 15, 2026 at 14:00 UTC",
                "duration", 60,
                "location", "https://meet.hirrapp.com/room/dm-992"
        ));
        assertThat(interviewHtml).contains("Elena Rostova");
        assertThat(interviewHtml).contains("DeepMind");
        assertThat(interviewHtml).contains("Staff Research Engineer");
        assertThat(interviewHtml).contains("System Design &amp; Architecture");
        assertThat(interviewHtml).doesNotContain("{{");

        // Calendar event created
        String calHtml = emailTemplateService.render(EmailType.CALENDAR_EVENT_CREATED, Map.of(
                "name", "Elena",
                "eventTitle", "Architecture Sync",
                "startTime", "2026-11-15 14:00",
                "endTime", "2026-11-15 15:00",
                "timeZone", "UTC",
                "organizerName", "Hiring Lead",
                "location", "Room 404"
        ));
        assertThat(calHtml).contains("Architecture Sync");
        assertThat(calHtml).contains("Hiring Lead");
        assertThat(calHtml).contains("Room 404");
        assertThat(calHtml).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should render invoice and general templates with clean minimal design")
    void testRenderInvoiceAndGeneralTemplates() {
        // Invoice issued
        String invoiceHtml = emailTemplateService.render(EmailType.INVOICE_ISSUED, Map.of(
                "customer_name", "Acme Corp",
                "currency", "USD",
                "amount", "499.00",
                "invoice_number", "INV-2026-0042",
                "plan_name", "Enterprise Tier",
                "invoice_date", "Nov 1, 2026",
                "due_date", "Nov 15, 2026",
                "payment_status", "PAID",
                "download_url", "https://app.hirrapp.com/billing/invoices/42.pdf",
                "support_email", "billing@hirrapp.com"
        ));
        assertThat(invoiceHtml).contains("INV-2026-0042");
        assertThat(invoiceHtml).contains("Enterprise Tier");
        assertThat(invoiceHtml).contains("USD 499.00");
        assertThat(invoiceHtml).contains("PAID");
        assertThat(invoiceHtml).doesNotContain("{{");

        // General broadcast
        String generalHtml = emailTemplateService.render(EmailType.GENERAL, Map.of(
                "name", "Alex",
                "title", "Platform Maintenance Scheduled",
                "message", "We will perform scheduled maintenance on Sunday.",
                "noticePriority", "HIGH",
                "noticeRef", "REF-9901"
        ));
        assertThat(generalHtml).contains("Platform Maintenance Scheduled");
        assertThat(generalHtml).contains("Alex");
        assertThat(generalHtml).contains("We will perform scheduled maintenance on Sunday.");
        assertThat(generalHtml).doesNotContain("{{");
    }

    @Test
    @DisplayName("EmailTemplateService: should throw IllegalArgumentException when emailType is null")
    void testNullEmailType() {
        assertThatThrownBy(() -> emailTemplateService.render(null, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
