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
        Map<String, Object> variables = Map.of("name", "Alice");
        String html = emailTemplateService.render(EmailType.WELCOME, variables);

        assertThat(html).isNotNull();
        assertThat(html).contains("Hi <strong>Alice</strong>");
        assertThat(html).contains("Welcome to Hyrr");
    }

    @Test
    @DisplayName("EmailTemplateService: should render application-created email with company and status")
    void testRenderApplicationCreatedTemplate() {
        Map<String, Object> variables = Map.of(
                "name", "Alice",
                "company", "Google",
                "jobTitle", "Senior Software Engineer",
                "status", "APPLIED"
        );
        String html = emailTemplateService.render(EmailType.APPLICATION_CREATED, variables);

        assertThat(html).isNotNull();
        assertThat(html).contains("Google");
        assertThat(html).contains("Senior Software Engineer");
        assertThat(html).contains("APPLIED");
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
    @DisplayName("EmailTemplateService: should throw IllegalArgumentException when emailType is null")
    void testNullEmailType() {
        assertThatThrownBy(() -> emailTemplateService.render(null, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}