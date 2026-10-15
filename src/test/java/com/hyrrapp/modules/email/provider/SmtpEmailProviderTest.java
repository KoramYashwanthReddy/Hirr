package com.hyrrapp.modules.email.provider;

import com.hyrrapp.modules.email.config.EmailProperties;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmtpEmailProviderTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    private EmailProperties emailProperties;
    private SmtpEmailProvider smtpEmailProvider;

    @BeforeEach
    void setUp() {
        emailProperties = new EmailProperties();
        smtpEmailProvider = new SmtpEmailProvider(emailProperties, mailSenderProvider);
    }

    @Test
    @DisplayName("SmtpEmailProvider: should return simulated success when email is disabled")
    void testSendWhenDisabled() {
        emailProperties.setEnabled(false);

        EmailMessage message = EmailMessage.builder()
                .recipientEmail("user@example.com")
                .subject("Test")
                .renderedBody("Body")
                .emailType(EmailType.WELCOME)
                .build();

        EmailProviderResult result = smtpEmailProvider.send(message);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getProviderMessageId()).startsWith("simulated-");
        verify(mailSenderProvider, never()).getIfAvailable();
    }

    @Test
    @DisplayName("SmtpEmailProvider: should successfully send email when enabled")
    void testSendWhenEnabledSuccess() {
        emailProperties.setEnabled(true);
        emailProperties.setFrom("test@hyrrapp.com");
        emailProperties.setFromName("HYRRAPP");

        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        EmailMessage message = EmailMessage.builder()
                .id(1L)
                .recipientEmail("alice@example.com")
                .recipientName("Alice")
                .subject("Hello")
                .renderedBody("<p>Hello</p>")
                .emailType(EmailType.WELCOME)
                .build();

        EmailProviderResult result = smtpEmailProvider.send(message);

        assertThat(result.isSuccess()).isTrue();
        verify(mailSender).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName("SmtpEmailProvider: should return failure result when MailException occurs")
    void testSendWhenMailExceptionOccurs() {
        emailProperties.setEnabled(true);
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));

        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP server connection timeout")).when(mailSender).send(any(MimeMessage.class));

        EmailMessage message = EmailMessage.builder()
                .id(2L)
                .recipientEmail("bob@example.com")
                .subject("Error Test")
                .renderedBody("<p>Error</p>")
                .emailType(EmailType.GENERAL)
                .build();

        EmailProviderResult result = smtpEmailProvider.send(message);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).doesNotContain("SMTP server connection timeout");
    }

    @Test
    @DisplayName("SmtpEmailProvider: should return failure when JavaMailSender is not configured")
    void testSendWhenJavaMailSenderMissing() {
        emailProperties.setEnabled(true);
        when(mailSenderProvider.getIfAvailable()).thenReturn(null);

        EmailMessage message = EmailMessage.builder()
                .recipientEmail("charlie@example.com")
                .subject("No Sender")
                .renderedBody("Body")
                .emailType(EmailType.WELCOME)
                .build();

        EmailProviderResult result = smtpEmailProvider.send(message);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorMessage()).contains("JavaMailSender is not configured");
    }
}
