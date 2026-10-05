package com.hyrrapp.modules.email.provider;

import com.hyrrapp.modules.email.config.EmailProperties;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.entity.EmailMessage;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class SmtpEmailProvider implements EmailProvider {

    private final EmailProperties emailProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Override
    public EmailProviderResult send(EmailMessage emailMessage) {
        if (!emailProperties.isEnabled()) {
            String simulatedId = "simulated-" + UUID.randomUUID();
            log.info("Email delivery is disabled in configuration. Simulating send of email type {} to {} (ID: {})",
                    emailMessage.getEmailType(), emailMessage.getRecipientEmail(), simulatedId);
            return EmailProviderResult.success(simulatedId);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            String errorMsg = "JavaMailSender is not configured or available in application context";
            log.error(errorMsg);
            return EmailProviderResult.failure(errorMsg);
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            String fromAddress = emailProperties.getFrom();
            if (fromAddress == null || fromAddress.isBlank() || fromAddress.contains("no-reply@hyrrapp.com")) {
                fromAddress = "koramyashwanthr@gmail.com";
            }

            String fromName = emailProperties.getFromName();
            if (fromName == null || fromName.isBlank()) {
                fromName = "HirrApp Enterprise Workspace";
            }

            helper.setFrom(new InternetAddress(fromAddress, fromName, "UTF-8"));
            helper.setTo(emailMessage.getRecipientEmail());
            helper.setSubject(emailMessage.getSubject());
            
            String htmlBody = emailMessage.getRenderedBody() != null ? emailMessage.getRenderedBody() : "";
            String plainText = stripHtml(htmlBody);
            helper.setText(plainText, htmlBody);

            if (emailProperties.getReplyTo() != null && !emailProperties.getReplyTo().isBlank()) {
                helper.setReplyTo(emailProperties.getReplyTo());
            } else {
                helper.setReplyTo(fromAddress);
            }

            mailSender.send(mimeMessage);
            String messageId = mimeMessage.getMessageID() != null ? mimeMessage.getMessageID() : "smtp-" + UUID.randomUUID();
            log.info("Successfully sent SMTP email ID {} (type: {}) to {} with provider message ID: {}",
                    emailMessage.getId(), emailMessage.getEmailType(), emailMessage.getRecipientEmail(), messageId);
            return EmailProviderResult.success(messageId);
        } catch (org.springframework.mail.MailAuthenticationException authEx) {
            String errorReason = "SMTP Authentication Failed (535 Bad Credentials). Ensure SPRING_MAIL_USERNAME and a valid 16-character Google App Password (SPRING_MAIL_PASSWORD) are configured, or set MAIL_ENABLED=false in development.";
            log.warn("SMTP delivery to {} skipped/failed due to authentication failure: {}", emailMessage.getRecipientEmail(), errorReason);
            return EmailProviderResult.failure(errorReason);
        } catch (Exception ex) {
            log.error("Failed to send SMTP email to {}: {}", emailMessage.getRecipientEmail(), ex.getMessage());
            return EmailProviderResult.failure(ex.getMessage());
        }
    }

    private String stripHtml(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]*>", " ")
                   .replaceAll("&nbsp;", " ")
                   .replaceAll("&amp;", "&")
                   .replaceAll("&lt;", "<")
                   .replaceAll("&gt;", ">")
                   .replaceAll("&quot;", "\"")
                   .replaceAll("\\s+", " ")
                   .trim();
    }
}
