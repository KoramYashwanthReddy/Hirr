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
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, "UTF-8");

            String fromAddress = emailProperties.getFrom();
            if (fromAddress == null || fromAddress.isBlank() || fromAddress.contains("no-reply@hyrrapp.com")) {
                fromAddress = "koramyashwanthr@gmail.com";
            }

            if (emailProperties.getFromName() != null && !emailProperties.getFromName().isBlank()) {
                helper.setFrom(new InternetAddress(fromAddress, emailProperties.getFromName(), "UTF-8"));
            } else {
                helper.setFrom(fromAddress);
            }

            helper.setTo(emailMessage.getRecipientEmail());
            helper.setSubject(emailMessage.getSubject());
            helper.setText(emailMessage.getRenderedBody(), true);

            if (emailProperties.getReplyTo() != null && !emailProperties.getReplyTo().isBlank()) {
                helper.setReplyTo(emailProperties.getReplyTo());
            }

            mailSender.send(mimeMessage);
            String messageId = mimeMessage.getMessageID() != null ? mimeMessage.getMessageID() : "smtp-" + UUID.randomUUID();
            log.info("Successfully sent email ID {} (type: {}) to {} with provider message ID: {}",
                    emailMessage.getId(), emailMessage.getEmailType(), emailMessage.getRecipientEmail(), messageId);
            return EmailProviderResult.success(messageId);
        } catch (Exception ex) {
            log.error("Failed to send email to {}: {}", emailMessage.getRecipientEmail(), ex.getMessage(), ex);
            return EmailProviderResult.failure(ex.getMessage());
        }
    }
}
