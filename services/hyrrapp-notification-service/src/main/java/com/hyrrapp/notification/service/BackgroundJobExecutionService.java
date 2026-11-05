package com.hyrrapp.notification.service;

import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.exception.JobExecutionException;
import com.hyrrapp.notification.exception.JobExecutionException.QuietHoursDeferralException;
import com.hyrrapp.notification.exception.JobExecutionException.TerminalJobException;
import com.hyrrapp.notification.exception.JobExecutionException.TransientJobException;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.repository.ScheduledJobExecutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.*;
import java.util.List;

/**
 * Module 24: Core execution engine for scheduled background jobs and reminders.
 * Re-evaluates recipient suppression, consent, quiet hours, and business event validity
 * before performing idempotent side-effects.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobExecutionService {

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final EmailSuppressionAndRecoveryService suppressionService;
    private final QuietHoursEvaluationService quietHoursService;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private final NotificationDigestService digestService;
    private final NotificationReminderScheduler reminderScheduler;
    private final ScheduledJobExecutionRepository executionRepository;

    /**
     * Executes the business payload of a claimed ScheduledJob.
     * Throws JobExecutionException subclasses on failure to allow caller to classify the outcome.
     */
    public void executeJob(ScheduledJob job, String workerId) {
        if (job == null) {
            throw new TerminalJobException("Cannot execute null job", FailureClassification.PERMANENT_VALIDATION);
        }

        LocalDateTime startedAt = LocalDateTime.now();
        log.info("Executing job [id={}, key={}, type={}, recipient={}, attempt={}] by worker '{}'",
                job.getId(), job.getJobKey(), job.getJobType(), job.getRecipientId(), job.getAttemptCount(), workerId);

        try {
            switch (job.getJobType()) {
                case INTERVIEW_REMINDER -> executeInterviewReminder(job);
                case CANDIDATE_ACTION_REMINDER -> executeCandidateActionReminder(job);
                case DIGEST_DISPATCH -> executeDigestDispatch(job);
                case QUIET_HOURS_RELEASE -> executeQuietHoursRelease(job);
                case DELIVERY_RETRY -> executeDeliveryRetry(job);
                case ESCALATION_REMINDER -> executeEscalationReminder(job);
                default -> throw new TerminalJobException(
                        "Unsupported job type: " + job.getJobType(), FailureClassification.PERMANENT_VALIDATION);
            }

            recordExecutionAudit(job.getId(), job.getAttemptCount(), workerId, job.getFencingToken(),
                    "SUCCESS", startedAt, LocalDateTime.now(), null);
        } catch (JobExecutionException jex) {
            recordExecutionAudit(job.getId(), job.getAttemptCount(), workerId, job.getFencingToken(),
                    jex.getClassification().name(), startedAt, LocalDateTime.now(), jex.getMessage());
            throw jex;
        } catch (Exception ex) {
            recordExecutionAudit(job.getId(), job.getAttemptCount(), workerId, job.getFencingToken(),
                    "FAILED", startedAt, LocalDateTime.now(), ex.getMessage());
            throw new TransientJobException("Unhandled execution error: " + ex.getMessage(), ex, FailureClassification.TRANSIENT_NETWORK);
        }
    }

    private void executeInterviewReminder(ScheduledJob job) {
        // 1. Check business event status if encoded in payload
        if (job.getPayload() != null && job.getPayload().contains("\"status\":\"CANCELLED\"")) {
            throw new TerminalJobException("Underlying interview has been cancelled", FailureClassification.CANCELLED_BUSINESS_EVENT);
        }

        // 2. Re-evaluate recipient suppression (Module 22)
        if (job.getRecipientEmail() != null && !job.getRecipientEmail().isBlank()) {
            EmailSuppressionAndRecoveryService.SuppressionEvaluationResult suppression =
                    suppressionService.evaluateSuppression(job.getRecipientEmail(), job.getTenantId(), "SCHEDULE_AND_REMINDER");
            if (suppression.isSuppressed()) {
                log.info("Reminder cancelled: Recipient email is suppressed ({})", suppression.getDiagnosticMessage());
                throw new TerminalJobException("Recipient is suppressed: " + suppression.getDiagnosticMessage(),
                        FailureClassification.SUPPRESSED_OR_UNCONSENTED);
            }
        }

        // 3. Re-evaluate recipient consent (Module 15/17)
        NotificationConsentPolicyEvaluator.ConsentDecision consent =
                consentPolicyEvaluator.evaluate(job.getRecipientId(), NotificationType.INTERVIEW_REMINDER);
        if (!consent.isAllowed()) {
            log.info("Reminder cancelled: Recipient ID {} has revoked consent", job.getRecipientId());
            throw new TerminalJobException("Recipient revoked consent", FailureClassification.SUPPRESSED_OR_UNCONSENTED);
        }

        // 4. Re-evaluate quiet hours (Module 23)
        NotificationPreference pref = preferenceRepository.findByUserId(job.getRecipientId()).orElse(null);
        if (pref != null && quietHoursService.isInQuietHours(pref, Instant.now())
                && !quietHoursService.isExemptFromQuietHours(NotificationType.INTERVIEW_REMINDER)) {
            LocalDateTime resumeAt = calculateQuietHoursResumption(pref, LocalDateTime.now());
            log.info("Reminder deferred: Quiet hours currently active for user ID {}. Rescheduling to {}",
                    job.getRecipientId(), resumeAt);
            throw new QuietHoursDeferralException("Deferred due to active recipient quiet hours", resumeAt);
        }

        // 5. Dispatch logical notification idempotently (Module 11/14/23)
        Long relatedId = null;
        if (job.getBusinessEntityId() != null) {
            try {
                relatedId = Long.parseLong(job.getBusinessEntityId().replaceAll("[^0-9]", ""));
            } catch (Exception ignored) {}
        }

        String title = "Interview Reminder: Upcoming Interview";
        String message = (job.getPayload() != null && !job.getPayload().isBlank())
                ? job.getPayload()
                : "You have an interview scheduled soon. Please review your agenda and join on time.";

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(job.getRecipientId())
                .userEmail(job.getRecipientEmail())
                .tenantId(job.getTenantId())
                .type(NotificationType.INTERVIEW_REMINDER)
                .channel(NotificationChannel.IN_APP)
                .title(title)
                .message(message)
                .relatedResourceType(RelatedResourceType.INTERVIEW)
                .relatedResourceId(relatedId)
                .idempotencyKey(job.getIdempotencyKey() != null ? job.getIdempotencyKey() : "job-reminder-" + job.getJobKey())
                .correlationId(job.getCorrelationId())
                .build();

        notificationService.createNotification(command);
        log.info("Interview reminder dispatched for user ID {}", job.getRecipientId());
    }

    private void executeCandidateActionReminder(ScheduledJob job) {
        if (job.getRecipientEmail() != null && !job.getRecipientEmail().isBlank()) {
            EmailSuppressionAndRecoveryService.SuppressionEvaluationResult suppression =
                    suppressionService.evaluateSuppression(job.getRecipientEmail(), job.getTenantId(), "SCHEDULE_AND_REMINDER");
            if (suppression.isSuppressed()) {
                throw new TerminalJobException("Recipient suppressed: " + suppression.getDiagnosticMessage(),
                        FailureClassification.SUPPRESSED_OR_UNCONSENTED);
            }
        }

        NotificationConsentPolicyEvaluator.ConsentDecision consent =
                consentPolicyEvaluator.evaluate(job.getRecipientId(), NotificationType.APPLICATION_STATUS_CHANGED);
        if (!consent.isAllowed()) {
            throw new TerminalJobException("Recipient revoked consent", FailureClassification.SUPPRESSED_OR_UNCONSENTED);
        }

        NotificationPreference pref = preferenceRepository.findByUserId(job.getRecipientId()).orElse(null);
        if (pref != null && quietHoursService.isInQuietHours(pref, Instant.now())
                && !quietHoursService.isExemptFromQuietHours(NotificationType.APPLICATION_STATUS_CHANGED)) {
            LocalDateTime resumeAt = calculateQuietHoursResumption(pref, LocalDateTime.now());
            throw new QuietHoursDeferralException("Deferred due to active recipient quiet hours", resumeAt);
        }

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(job.getRecipientId())
                .userEmail(job.getRecipientEmail())
                .tenantId(job.getTenantId())
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .channel(NotificationChannel.IN_APP)
                .title("Action Required on Your Application")
                .message(job.getPayload() != null && !job.getPayload().isBlank() ? job.getPayload() : "Please complete pending steps for your application.")
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .idempotencyKey(job.getIdempotencyKey() != null ? job.getIdempotencyKey() : "action-reminder-" + job.getJobKey())
                .correlationId(job.getCorrelationId())
                .build();

        notificationService.createNotification(command);
    }

    private void executeDigestDispatch(ScheduledJob job) {
        String freq = "DAILY";
        if (job.getPayload() != null && job.getPayload().toUpperCase().contains("WEEKLY")) {
            freq = "WEEKLY";
        }

        if (job.getRecipientId() != null && job.getRecipientId() > 0) {
            digestService.generateDigestForUser(job.getRecipientId(), freq, null, null, job.getCorrelationId());
        } else {
            digestService.processAllEligibleDigests(freq);
        }
    }

    private void executeQuietHoursRelease(ScheduledJob job) {
        if (job.getRecipientId() == null) {
            return;
        }
        List<Notification> pendingNotifications = notificationRepository.findAll().stream()
                .filter(n -> job.getRecipientId().equals(n.getUserId()) && n.getLifecycleStatus() == NotificationLifecycleStatus.PENDING)
                .toList();

        for (Notification notif : pendingNotifications) {
            notif.setLifecycleStatus(NotificationLifecycleStatus.ACCEPTED);
            notificationRepository.save(notif);
        }
        log.info("Released {} quiet-hour held notifications for recipient {}", pendingNotifications.size(), job.getRecipientId());
    }

    private void executeDeliveryRetry(ScheduledJob job) {
        reminderScheduler.retryFailedDeliveries();
    }

    private void executeEscalationReminder(ScheduledJob job) {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(job.getRecipientId())
                .userEmail(job.getRecipientEmail())
                .tenantId(job.getTenantId())
                .type(NotificationType.VERIFICATION_ESCALATED)
                .channel(NotificationChannel.IN_APP)
                .title("Operational Escalation: Action Overdue")
                .message("An automated task or interview action requires operational review: " + (job.getPayload() != null ? job.getPayload() : ""))
                .idempotencyKey("escalation-" + job.getJobKey())
                .correlationId(job.getCorrelationId())
                .build();
        notificationService.createNotification(command);
    }

    public LocalDateTime calculateQuietHoursResumption(NotificationPreference pref, LocalDateTime now) {
        if (pref == null) return now.plusHours(1);
        ZoneId zone = quietHoursService.resolveZoneId(pref.getTimezone());
        ZonedDateTime userNow = now.atZone(ZoneOffset.UTC).withZoneSameInstant(zone);
        LocalTime end = quietHoursService.parseTime(pref.getQuietHoursEnd(), LocalTime.of(8, 0));
        LocalTime start = quietHoursService.parseTime(pref.getQuietHoursStart(), LocalTime.of(22, 0));

        ZonedDateTime resumeZoned;
        if (start.isAfter(end)) {
            if (userNow.toLocalTime().isBefore(end)) {
                resumeZoned = userNow.with(end);
            } else {
                resumeZoned = userNow.plusDays(1).with(end);
            }
        } else {
            resumeZoned = userNow.with(end);
        }
        return resumeZoned.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    private void recordExecutionAudit(Long jobId, int attemptNumber, String workerId, Long fencingToken,
                                      String status, LocalDateTime startedAt, LocalDateTime finishedAt, String errorMessage) {
        try {
            ScheduledJobExecution execution = ScheduledJobExecution.builder()
                    .jobId(jobId)
                    .attemptNumber(attemptNumber)
                    .workerId(workerId)
                    .fencingToken(fencingToken)
                    .status(status)
                    .startedAt(startedAt)
                    .finishedAt(finishedAt)
                    .errorMessage(errorMessage != null && errorMessage.length() > 990 ? errorMessage.substring(0, 990) : errorMessage)
                    .build();
            executionRepository.save(execution);
        } catch (Exception ex) {
            log.warn("Failed to record scheduled job execution audit: {}", ex.getMessage());
        }
    }
}
