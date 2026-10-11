package com.hyrrapp.modules.email.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailProviderResult;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.mapper.EmailMapper;
import com.hyrrapp.modules.email.provider.EmailProvider;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailCommunicationServiceImpl implements EmailCommunicationService {

    private final EmailMessageRepository emailMessageRepository;
    private final EmailProvider emailProvider;
    private final EmailTemplateService emailTemplateService;
    private final UserRepository userRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = Exception.class)
    public EmailResponse sendEmail(SendEmailRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SendEmailRequest must not be null");
        }

        try {
            // Idempotency check
            if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
                Optional<EmailMessage> existing = emailMessageRepository.findByIdempotencyKey(request.getIdempotencyKey());
                if (existing.isPresent()) {
                    log.info("Duplicate email request detected with idempotency key: {}. Returning existing record ID: {}",
                            request.getIdempotencyKey(), existing.get().getId());
                    return EmailMapper.toResponse(existing.get());
                }
            }

            User user = null;
            if (request.getUserId() != null) {
                user = userRepository.findById(request.getUserId()).orElse(null);
                if (user != null) {
                    // Check preferences
                    Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(user.getId());
                    if (prefOpt.isPresent()) {
                        NotificationPreference pref = prefOpt.get();
                        if (!pref.isEnabled() || !isCategoryEnabled(pref, request.getEmailType())) {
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

            try {
                emailMessage = emailMessageRepository.save(emailMessage);
            } catch (Exception ex) {
                log.warn("Failed to persist email message record to DB: {}", ex.getMessage());
            }

            // Execute provider delivery
            emailMessage.setLastAttemptAt(LocalDateTime.now());
            emailMessage.setAttemptCount(emailMessage.getAttemptCount() + 1);

            EmailProviderResult result = emailProvider.send(emailMessage);
            if (result.isSuccess()) {
                emailMessage.setStatus(EmailStatus.SENT);
                emailMessage.setSentAt(LocalDateTime.now());
                emailMessage.setProviderMessageId(result.getProviderMessageId());
                emailMessage.setFailureReason(null);
            } else {
                emailMessage.setStatus(EmailStatus.FAILED);
                emailMessage.setFailedAt(LocalDateTime.now());
                emailMessage.setFailureReason(result.getErrorMessage());
            }

            try {
                EmailMessage saved = emailMessageRepository.save(emailMessage);
                return EmailMapper.toResponse(saved);
            } catch (Exception ex) {
                log.warn("Failed to update email message record status in DB: {}", ex.getMessage());
                return EmailMapper.toResponse(emailMessage);
            }
        } catch (Exception e) {
            log.error("Unhandled error sending email (recipient: {}): {}", request.getRecipientEmail(), e.getMessage());
            return null;
        }
    }

    private boolean isCategoryEnabled(NotificationPreference pref, EmailType type) {
        if (type == null) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED -> pref.isApplicationNotificationsEnabled();
            case APPLICATION_STATUS_CHANGED -> pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER -> pref.isInterviewReminderNotificationsEnabled();
            case WELCOME, PASSWORD_RESET, GENERAL -> pref.isGeneralNotificationsEnabled();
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
        EmailMessage emailMessage = null;

        if (userEmail != null && !userEmail.isBlank()) {
            Optional<User> userOpt = userRepository.findByEmail(userEmail);
            if (userOpt.isPresent()) {
                emailMessage = emailMessageRepository.findByIdAndUserId(id, userOpt.get().getId()).orElse(null);
            }
        }

        if (emailMessage == null) {
            emailMessage = emailMessageRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("EmailMessage", "id", id));
        }

        if (emailMessage.getStatus() == EmailStatus.SENT) {
            log.info("Email ID {} is already in SENT status. Skipping retry.", id);
            return EmailMapper.toResponse(emailMessage);
        }

        emailMessage.setStatus(EmailStatus.SENDING);
        emailMessage.setLastAttemptAt(LocalDateTime.now());
        emailMessage.setAttemptCount(emailMessage.getAttemptCount() + 1);

        EmailProviderResult result = emailProvider.send(emailMessage);
        if (result.isSuccess()) {
            emailMessage.setStatus(EmailStatus.SENT);
            emailMessage.setSentAt(LocalDateTime.now());
            emailMessage.setProviderMessageId(result.getProviderMessageId());
            emailMessage.setFailureReason(null);
            log.info("Email ID {} retry succeeded with provider message ID: {}", id, result.getProviderMessageId());
        } else {
            emailMessage.setStatus(EmailStatus.FAILED);
            emailMessage.setFailedAt(LocalDateTime.now());
            emailMessage.setFailureReason(result.getErrorMessage());
            log.warn("Email ID {} retry failed: {}", id, result.getErrorMessage());
        }

        EmailMessage saved = emailMessageRepository.save(emailMessage);
        return EmailMapper.toResponse(saved);
    }
}
