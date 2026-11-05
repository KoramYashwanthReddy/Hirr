package com.hyrrapp.notification.service;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class EmailNotificationService {

    private final NotificationEmailProperties emailProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final EmailTemplateRenderingEngine renderingEngine;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService> tenantConfigServiceProvider;

    @Autowired
    public EmailNotificationService(
            NotificationEmailProperties emailProperties,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationDeliveryRecordRepository deliveryRecordRepository,
            EmailTemplateRenderingEngine renderingEngine) {
        this.emailProperties = emailProperties;
        this.mailSenderProvider = mailSenderProvider;
        this.deliveryRecordRepository = deliveryRecordRepository;
        this.renderingEngine = renderingEngine;
    }

    public EmailNotificationService(
            NotificationEmailProperties emailProperties,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationDeliveryRecordRepository deliveryRecordRepository) {
        this(emailProperties, mailSenderProvider, deliveryRecordRepository, null);
    }

    @Transactional
    public NotificationDeliveryRecord dispatchEmail(Long userId, String recipientEmail, Notification notification) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            log.debug("No recipient email provided for user ID {}; skipping email channel", userId);
            return null;
        }

        String idempotencyKey = notification.getIdempotencyKey() != null
                ? "email-" + notification.getIdempotencyKey()
                : "email-" + notification.getId() + "-" + UUID.randomUUID();

        // Idempotency check: don't double send if already successfully delivered
        Optional<NotificationDeliveryRecord> existing = deliveryRecordRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent() && existing.get().getStatus() == NotificationDeliveryRecord.DeliveryStatus.DELIVERED) {
            log.info("Email delivery skipped: idempotency key {} was already delivered", idempotencyKey);
            return existing.get();
        }

        String requestedLocale = "en";
        String fromName = emailProperties.getFromName();
        String replyTo = null;
        if (tenantConfigServiceProvider != null && notification.getTenantId() != null) {
            com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService tenantConfigService =
                    tenantConfigServiceProvider.getIfAvailable();
            if (tenantConfigService != null) {
                try {
                    com.hyrrapp.notification.tenantconfig.dto.EffectiveTenantConfigurationDto cfg =
                            tenantConfigService.resolveEffectiveConfiguration(notification.getTenantId());
                    if (cfg != null) {
                        if (cfg.getDefaultLocale() != null) requestedLocale = cfg.getDefaultLocale();
                        if (cfg.getSenderDisplayName() != null) fromName = cfg.getSenderDisplayName();
                        replyTo = cfg.getReplyToEmail();
                    }
                } catch (Exception ex) {
                    log.debug("Tenant configuration resolution skipped for email: {}", ex.getMessage());
                }
            }
        }

        EmailRenderResult rendered = renderNotificationEmail(notification, requestedLocale);
        String subject = rendered.getSubject();
        String plainTextBody = rendered.getPlainTextBody();
        String htmlBody = rendered.getHtmlBody();

        NotificationDeliveryRecord record = existing.orElseGet(() -> NotificationDeliveryRecord.builder()
                .notificationId(notification.getId())
                .userId(userId)
                .recipientEmail(recipientEmail)
                .channel(NotificationChannel.EMAIL)
                .subject(subject)
                .emailType(notification.getType() != null ? notification.getType().name() : "GENERAL")
                .idempotencyKey(idempotencyKey)
                .attemptCount(0)
                .status(NotificationDeliveryRecord.DeliveryStatus.QUEUED)
                .build());

        record.setSubject(subject);
        record.setAttemptCount(record.getAttemptCount() + 1);

        if (!emailProperties.isEnabled()) {
            String simulatedId = "simulated-smtp-" + UUID.randomUUID();
            log.info("Email delivery is simulated (disabled in config). Template {} [{}] for type {} [ID: {}]",
                    rendered.getTemplateId(), rendered.getResolvedLocale(), record.getEmailType(), simulatedId);
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId(simulatedId);
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
            return deliveryRecordRepository.save(record);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            String errorMsg = "JavaMailSender is not configured in application context";
            log.warn("SMTP provider unavailable; email delivery could not proceed for notification ID {}", notification.getId());
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason(errorMsg);
            return deliveryRecordRepository.save(record);
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            String fromAddress = emailProperties.getFrom();
            helper.setFrom(new InternetAddress(fromAddress, fromName, "UTF-8"));
            if (replyTo != null && !replyTo.isBlank()) {
                helper.setReplyTo(replyTo);
            }
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(plainTextBody, htmlBody);

            mailSender.send(mimeMessage);
            String providerId = "smtp-" + UUID.randomUUID();

            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId(providerId);
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
            log.info("Dispatched email successfully with provider ID {} using template {}", providerId, rendered.getTemplateId());
        } catch (Exception ex) {
            log.warn("Transient failure sending email for notification ID {}: {}", notification.getId(), ex.getMessage());
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason(ex.getMessage());
        }

        return deliveryRecordRepository.save(record);
    }

    @Transactional
    public NotificationDeliveryRecord retryDeliveryRecord(NotificationDeliveryRecord record, Notification notification) {
        if (record == null) return null;
        record.setAttemptCount(record.getAttemptCount() + 1);

        String recipientEmail = record.getRecipientEmail();
        EmailRenderResult rendered = notification != null
                ? renderNotificationEmail(notification, "en")
                : EmailRenderResult.builder()
                    .subject(record.getSubject() != null ? record.getSubject() : "HirrApp Notification")
                    .plainTextBody(record.getSubject() != null ? record.getSubject() : "HirrApp Notification")
                    .htmlBody(buildHtmlBody(record.getSubject(), ""))
                    .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                    .resolvedLocale("en")
                    .build();

        String subject = rendered.getSubject();
        String plainTextBody = rendered.getPlainTextBody();
        String htmlBody = rendered.getHtmlBody();

        if (!emailProperties.isEnabled()) {
            String simulatedId = "simulated-smtp-" + UUID.randomUUID();
            log.info("Email retry simulated: {} using template {}", record.getEmailType(), rendered.getTemplateId());
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId(simulatedId);
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
            return deliveryRecordRepository.save(record);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason("JavaMailSender is not configured in application context");
            return deliveryRecordRepository.save(record);
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(new InternetAddress(emailProperties.getFrom(), emailProperties.getFromName(), "UTF-8"));
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(plainTextBody, htmlBody);

            mailSender.send(mimeMessage);
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId("smtp-" + UUID.randomUUID());
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
        } catch (Exception ex) {
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason(ex.getMessage());
        }

        return deliveryRecordRepository.save(record);
    }

    public EmailRenderResult renderNotificationEmail(Notification notification, String locale) {
        if (renderingEngine != null) {
            return renderingEngine.renderForNotification(notification, locale);
        }
        String subject = notification != null && notification.getTitle() != null
                ? notification.getTitle()
                : "HirrApp Notification";
        String messageBody = notification != null && notification.getMessage() != null
                ? notification.getMessage()
                : "";
        return EmailRenderResult.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .templateVersion(EmailTemplateRenderingEngine.DEFAULT_VERSION)
                .resolvedLocale(locale != null ? locale : "en")
                .textDirection("ltr")
                .subject(subject)
                .plainTextBody(messageBody)
                .htmlBody(buildHtmlBody(subject, messageBody))
                .build();
    }

    private String buildHtmlBody(String title, String message) {
        String safeTitle = escapeHtml(title);
        String safeMessage = escapeHtml(message);
        return "<!DOCTYPE html><html lang=\"en\" dir=\"ltr\"><body style=\"font-family:sans-serif; color:#1e293b; padding:24px;\">" +
                "<div style=\"max-width:600px; margin:0 auto; border:1px solid #e2e8f0; border-radius:8px; padding:24px;\">" +
                "<h1 style=\"color:#0f172a; margin-top:0;\">" + safeTitle + "</h1>" +
                "<p style=\"font-size:15px; line-height:1.6; color:#334155;\">" + safeMessage + "</p>" +
                "<hr style=\"border:none; border-top:1px solid #f1f5f9; margin:24px 0;\">" +
                "<p style=\"font-size:12px; color:#475569;\">HirrApp Enterprise Career Tracking Platform</p>" +
                "</div></body></html>";
    }

    public String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
