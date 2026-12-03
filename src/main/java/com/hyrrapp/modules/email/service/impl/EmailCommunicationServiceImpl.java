package com.hyrrapp.modules.email.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.config.EmailProperties;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.mapper.EmailMapper;
import com.hyrrapp.modules.email.provider.EmailProvider;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailCommunicationServiceImpl implements EmailCommunicationService {

    private final EmailMessageRepository emailMessageRepository;
    private final EmailProvider emailProvider;
    private final EmailTemplateService emailTemplateService;
    private final UserRepository userRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final EmailProperties emailProperties;
    private final PlatformTransactionManager transactionManager;
    private final PostgresIdempotentInsert idempotentInsert;
    private final VaultEncryptionService vaultEncryptionService;

    private static final String PASSWORD_RESET_BODY_AAD_PREFIX = "email:password-reset:rendered-body:v1:";
    private static final String ENCRYPTED_BODY_PREFIX = "vault:v1:";

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public EmailResponse sendEmail(SendEmailRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SendEmailRequest must not be null");
        }

        // Idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<EmailMessage> existing = emailMessageRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                log.info("Duplicate email request detected; emailId={}", existing.get().getId());
                return EmailMapper.toResponse(existing.get());
            }
        }

        User user = null;
        if (request.getUserId() != null) {
            user = userRepository.findById(request.getUserId()).orElse(null);
            if (user != null) {
                Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(user.getId());
                if (prefOpt.isPresent()) {
                    NotificationPreference pref = prefOpt.get();
                    if (!pref.isEnabled() || !pref.isEmailNotificationsEnabled() || !isCategoryEnabled(pref, request.getEmailType())) {
                        log.debug("Email communication suppressed by preferences for user ID: {}, type: {}",
                                user.getId(), request.getEmailType());
                        return null;
                    }
                }
            }
        }

        String subject = request.getSubject();
        if (subject == null || subject.isBlank()) {
            subject = emailTemplateService.getDefaultSubject(request.getEmailType(), request.getTemplateVariables());
        }

        String renderedBody = emailTemplateService.render(request.getEmailType(), request.getTemplateVariables());
        if (request.getEmailType() == EmailType.PASSWORD_RESET) {
            renderedBody = encryptPasswordResetBody(renderedBody, request.getRecipientEmail());
        }

        EmailMessage emailMessage = EmailMessage.builder()
                .user(user)
                .emailType(request.getEmailType())
                .recipientEmail(request.getRecipientEmail())
                .recipientName(request.getRecipientName())
                .subject(subject)
                .templateCode(request.getEmailType().name().toLowerCase())
                .renderedBody(renderedBody)
                .status(EmailStatus.QUEUED)
                .relatedResourceType(request.getRelatedResourceType())
                .relatedResourceId(request.getRelatedResourceId())
                .idempotencyKey(request.getIdempotencyKey())
                .attemptCount(0)
                .build();

        PostgresIdempotentInsert.InsertResult insertResult = idempotentInsert == null
                ? null : idempotentInsert.email(emailMessage);
        if (insertResult != null && insertResult.handled()) {
            if (insertResult.insertedId().isEmpty()) {
                EmailMessage existing = emailMessageRepository.findByIdempotencyKey(request.getIdempotencyKey())
                        .orElseThrow(() -> new IllegalStateException(
                                "Idempotency conflict occurred but the winning email is not visible"));
                return EmailMapper.toResponse(existing);
            }
            emailMessage = emailMessageRepository.findById(insertResult.insertedId().getAsLong())
                    .orElseThrow(() -> new IllegalStateException("Inserted email could not be reloaded"));
        } else {
            emailMessage = emailMessageRepository.saveAndFlush(emailMessage);
        }
        EmailMessage queued = emailMessage;
        return EmailMapper.toResponse(queued);
    }

    @Override
    public int processQueuedEmails() {
        if (!emailProperties.isEnabled()) {
            return 0;
        }
        final int maxAttempts = 5;
        final int batchSize = 25;
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        LocalDateTime claimedAt = LocalDateTime.now();
        List<EmailMessage> claimed = transactions.execute(status -> {
            emailMessageRepository.failAbandonedMessagesAtAttemptLimit(
                    claimedAt, claimedAt.minusMinutes(10), maxAttempts);
            List<EmailMessage> ready = emailMessageRepository.findReadyForDelivery(
                    List.of(EmailStatus.QUEUED, EmailStatus.RETRY_SCHEDULED), maxAttempts,
                    claimedAt, claimedAt.minusMinutes(10), Pageable.ofSize(batchSize));
            for (EmailMessage message : ready) {
                if (message.getEmailType() == EmailType.PASSWORD_RESET
                        && !isEncryptedBody(message.getRenderedBody())) {
                    // Protect reset messages already queued before this safeguard was deployed.
                    message.setRenderedBody(encryptPasswordResetBody(
                            message.getRenderedBody(), message.getRecipientEmail()));
                }
                message.setStatus(EmailStatus.SENDING);
                message.setAttemptCount(message.getAttemptCount() + 1);
                message.setLastAttemptAt(claimedAt);
                message.setNextAttemptAt(null);
            }
            return emailMessageRepository.saveAllAndFlush(ready);
        });
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }

        // The claim transaction commits before any provider call. A worker crash leaves SENDING
        // records reclaimable after ten minutes instead of holding database locks over SMTP.
        for (EmailMessage message : claimed) {
            deliverClaimed(message, maxAttempts, claimedAt, transactions);
        }
        return claimed.size();
    }

    private void deliverClaimed(EmailMessage message, int maxAttempts, LocalDateTime attemptedAt,
                                TransactionTemplate transactions) {
        String originalStoredBody = message.getRenderedBody();
        try {
            if (message.getEmailType() == EmailType.PASSWORD_RESET && isEncryptedBody(originalStoredBody)) {
                message.setRenderedBody(decryptPasswordResetBody(originalStoredBody, message.getRecipientEmail()));
            }
            EmailProviderResult result = emailProvider.send(message);
            if (result != null && result.isSuccess()) {
                transactions.executeWithoutResult(status -> emailMessageRepository.findById(message.getId())
                        .filter(current -> current.getStatus() == EmailStatus.SENDING)
                        .ifPresent(current -> {
                            current.setStatus(EmailStatus.SENT);
                            current.setSentAt(LocalDateTime.now());
                            current.setProviderMessageId(result.getProviderMessageId());
                            current.setFailureReason(null);
                            emailMessageRepository.save(current);
                        }));
                return;
            }
            transactions.executeWithoutResult(status -> emailMessageRepository.findById(message.getId())
                    .filter(current -> current.getStatus() == EmailStatus.SENDING)
                    .ifPresent(current -> scheduleFailure(current, maxAttempts, attemptedAt)));
        } catch (Exception ex) {
            // Provider exception details may contain message content or credentials.
            log.warn("Email delivery attempt failed; emailId={}, category={}",
                    message.getId(), ex.getClass().getSimpleName());
            transactions.executeWithoutResult(status -> emailMessageRepository.findById(message.getId())
                    .filter(current -> current.getStatus() == EmailStatus.SENDING)
                    .ifPresent(current -> scheduleFailure(current, maxAttempts, attemptedAt)));
        } finally {
            message.setRenderedBody(originalStoredBody);
        }
    }

    private String encryptPasswordResetBody(String body, String recipientEmail) {
        EncryptedPayload payload = vaultEncryptionService.encrypt(body, passwordResetBodyAad(recipientEmail));
        return ENCRYPTED_BODY_PREFIX
                + encode(payload.cipherText()) + ":"
                + encode(payload.nonce()) + ":"
                + encode(payload.keyVersion()) + ":"
                + encode(payload.algorithm());
    }

    private String decryptPasswordResetBody(String body, String recipientEmail) {
        String[] parts = body.split(":", -1);
        if (parts.length != 6 || !"vault".equals(parts[0]) || !"v1".equals(parts[1])) {
            throw new IllegalStateException("Encrypted password reset email body has an invalid format");
        }
        EncryptedPayload payload = new EncryptedPayload(
                decode(parts[2]), decode(parts[3]), decode(parts[4]), decode(parts[5]));
        return vaultEncryptionService.decrypt(payload, passwordResetBodyAad(recipientEmail));
    }

    private String passwordResetBodyAad(String recipientEmail) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalStateException("Password reset email recipient is required for decryption");
        }
        return PASSWORD_RESET_BODY_AAD_PREFIX + recipientEmail.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private boolean isEncryptedBody(String body) {
        return body != null && body.startsWith(ENCRYPTED_BODY_PREFIX);
    }

    private String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private String decode(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private void scheduleFailure(EmailMessage message, int maxAttempts, LocalDateTime attemptedAt) {
        message.setFailureReason("PROVIDER_DELIVERY_FAILURE");
        if (message.getAttemptCount() >= maxAttempts) {
            message.setStatus(EmailStatus.FAILED);
            message.setFailedAt(LocalDateTime.now());
            message.setNextAttemptAt(null);
        } else {
            message.setStatus(EmailStatus.RETRY_SCHEDULED);
            long baseSeconds = Math.min(30L * (1L << Math.min(message.getAttemptCount() - 1, 10)), 18_000L);
            long jitterSeconds = java.util.concurrent.ThreadLocalRandom.current().nextLong(Math.max(1L, baseSeconds / 6L));
            message.setNextAttemptAt(attemptedAt.plusSeconds(baseSeconds + jitterSeconds));
        }
        emailMessageRepository.save(message);
    }

    private boolean isCategoryEnabled(NotificationPreference pref, EmailType type) {
        if (type == null) {
            return true;
        }
        if (type == EmailType.PASSWORD_RESET || type == EmailType.OTP) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED -> pref.isApplicationNotificationsEnabled();
            case APPLICATION_STATUS_CHANGED -> pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER -> pref.isInterviewReminderNotificationsEnabled();
            case COMPANY_REGISTRATION_RECEIVED, COMPANY_VERIFICATION_APPROVED, COMPANY_VERIFICATION_ACTION_REQUIRED,
                    CHANGES_REQUESTED, DOCUMENTS_REQUIRED, DOCUMENT_APPROVED, DOCUMENT_REJECTED,
                    COMPANY_APPROVED, COMPANY_REJECTED, COMPANY_ACTIVATED, VERIFICATION_SUBMITTED,
                    VERIFICATION_REVIEW_STARTED, VERIFICATION_RESUBMITTED, VERIFICATION_ASSIGNED,
                    VERIFICATION_REASSIGNED, VERIFICATION_REVERIFICATION_REQUIRED ->
                    pref.isVerificationNotificationsEnabled();
            case VERIFICATION_DEADLINE_APPROACHING, VERIFICATION_OVERDUE, VERIFICATION_ESCALATED ->
                    pref.isDeadlineReminderNotificationsEnabled();
            case REFERRAL_SUBMITTED, REFERRAL_QUALIFIED, REFERRAL_COMPLETED ->
                    pref.isReferralNotificationsEnabled();
            case REFERRAL_CREDIT_AWARD_ISSUED, REFERRAL_CREDIT_AWARD_MATURED, REFERRAL_CREDIT_AWARD_EXPIRED,
                 REFERRAL_CREDIT_CONSUMED, REFERRAL_CREDIT_REFUNDED, REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
                 REFERRAL_CREDIT_REDEMPTION_FAILED, REFERRAL_DISPUTE_ADJUSTED ->
                    pref.isCreditRewardNotificationsEnabled();
            case WELCOME, GENERAL -> pref.isGeneralNotificationsEnabled();
            default -> true;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailResponse> getEmails(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        Page<EmailMessage> page = emailMessageRepository.findByUserId(user.getId(), pageable);
        return EmailMapper.toPageResponse(page);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailResponse> getEmailsByStatus(String userEmail, EmailStatus status, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        Page<EmailMessage> page = emailMessageRepository.findByUserIdAndStatus(user.getId(), status, pageable);
        return EmailMapper.toPageResponse(page);
    }

    @Override
    @Transactional(readOnly = true)
    public EmailResponse getEmailById(Long id, String userEmail) {
        User user = getUserByEmail(userEmail);
        EmailMessage emailMessage = emailMessageRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));
        return EmailMapper.toResponse(emailMessage);
    }

    @Override
    @Transactional
    public EmailResponse retryFailedEmail(Long id, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new ResourceNotFoundException("EmailMessage", "id", id);
        }
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));
        EmailMessage emailMessage = emailMessageRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));

        if (emailMessage.getStatus() == EmailStatus.SENT) {
            log.info("Email ID {} is already in SENT status. Skipping retry.", id);
            return EmailMapper.toResponse(emailMessage);
        }
        if (emailMessage.getStatus() != EmailStatus.FAILED) {
            throw new ResourceNotFoundException("Failed email", "id", id);
        }
        if (emailMessage.getAttemptCount() >= 5) {
            throw new IllegalStateException("Email delivery retry limit has been reached");
        }
        emailMessage.setStatus(EmailStatus.QUEUED);
        emailMessage.setNextAttemptAt(null);
        emailMessage.setFailureReason(null);

        EmailMessage saved = emailMessageRepository.save(emailMessage);
        return EmailMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmailResponse> getEmailsForResource(String resourceType, Long resourceId) {
        if (resourceType == null || resourceType.isBlank() || resourceId == null) {
            return List.of();
        }
        return emailMessageRepository.findByRelatedResourceTypeAndRelatedResourceIdOrderByCreatedAtDescIdDesc(
                        resourceType, resourceId, org.springframework.data.domain.PageRequest.of(0, 100))
                .stream().map(EmailMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public EmailResponse retryFailedEmailForResource(Long id, String resourceType, Long resourceId) {
        EmailMessage emailMessage = emailMessageRepository
                .findByIdAndRelatedResourceTypeAndRelatedResourceId(id, resourceType, resourceId)
                .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));
        if (emailMessage.getStatus() == EmailStatus.SENT) {
            return EmailMapper.toResponse(emailMessage);
        }
        if (emailMessage.getStatus() != EmailStatus.FAILED) {
            throw new ResourceNotFoundException("Failed email", "id", id);
        }
        if (emailMessage.getAttemptCount() >= 5) {
            throw new IllegalStateException("Email delivery retry limit has been reached");
        }
        emailMessage.setStatus(EmailStatus.QUEUED);
        emailMessage.setNextAttemptAt(null);
        emailMessage.setFailedAt(null);
        emailMessage.setFailureReason(null);
        return EmailMapper.toResponse(emailMessageRepository.save(emailMessage));
    }
}
