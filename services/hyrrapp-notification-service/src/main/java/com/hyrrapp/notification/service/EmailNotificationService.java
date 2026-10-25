package com.hyrrapp.notification.service;

import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailNotificationService {

    private final NotificationEmailProperties emailProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;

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

        String subject = notification.getTitle() != null ? notification.getTitle() : "HirrApp Notification";
        String messageBody = notification.getMessage() != null ? notification.getMessage() : "";
        String htmlBody = buildHtmlBody(notification.getTitle(), messageBody);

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

        record.setAttemptCount(record.getAttemptCount() + 1);

        if (!emailProperties.isEnabled()) {
            String simulatedId = "simulated-smtp-" + UUID.randomUUID();
            log.info("Email delivery is simulated (disabled in config). Email type {} to {} [ID: {}]",
                    record.getEmailType(), recipientEmail, simulatedId);
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId(simulatedId);
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
            return deliveryRecordRepository.save(record);
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            String errorMsg = "JavaMailSender is not configured in application context";
            log.warn("SMTP provider unavailable; email delivery could not proceed for {}", recipientEmail);
            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.FAILED);
            record.setFailedAt(LocalDateTime.now());
            record.setFailureReason(errorMsg);
            return deliveryRecordRepository.save(record);
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            String fromAddress = emailProperties.getFrom();
            String fromName = emailProperties.getFromName();
            helper.setFrom(new InternetAddress(fromAddress, fromName, "UTF-8"));
            helper.setTo(recipientEmail);
            helper.setSubject(subject);
            helper.setText(messageBody, htmlBody);

            mailSender.send(mimeMessage);
            String providerId = "smtp-" + UUID.randomUUID();

            record.setStatus(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
            record.setProviderMessageId(providerId);
            record.setDeliveredAt(LocalDateTime.now());
            record.setFailureReason(null);
            log.info("Dispatched email successfully to {} with provider ID {}", recipientEmail, providerId);
        } catch (Exception ex) {
            log.warn("Transient failure sending email to {}: {}", recipientEmail, ex.getMessage());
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
        String subject = record.getSubject() != null ? record.getSubject() : "HirrApp Notification";
        String messageBody = notification != null && notification.getMessage() != null ? notification.getMessage() : "";
        String htmlBody = buildHtmlBody(subject, messageBody);

        if (!emailProperties.isEnabled()) {
            String simulatedId = "simulated-smtp-" + UUID.randomUUID();
            log.info("Email retry simulated: {} to {}", record.getEmailType(), recipientEmail);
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
            helper.setText(messageBody, htmlBody);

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

    private String buildHtmlBody(String title, String message) {
        String safeTitle = escapeHtml(title);
        String safeMessage = escapeHtml(message);
        return "<!DOCTYPE html><html><body style=\"font-family:sans-serif; color:#1e293b; padding:24px;\">" +
                "<div style=\"max-width:600px; margin:0 auto; border:1px solid #e2e8f0; border-radius:8px; padding:24px;\">" +
                "<h2 style=\"color:#0f172a; margin-top:0;\">" + safeTitle + "</h2>" +
                "<p style=\"font-size:15px; line-height:1.6; color:#334155;\">" + safeMessage + "</p>" +
                "<hr style=\"border:none; border-top:1px solid #f1f5f9; margin:24px 0;\">" +
                "<p style=\"font-size:12px; color:#94a3b8;\">HirrApp Enterprise Career Tracking Platform</p>" +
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
