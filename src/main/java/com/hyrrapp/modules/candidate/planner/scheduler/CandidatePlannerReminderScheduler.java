package com.hyrrapp.modules.candidate.planner.scheduler;

import com.hyrrapp.modules.candidate.planner.entity.CandidatePlannerReminder;
import com.hyrrapp.modules.candidate.planner.entity.CandidatePlannerTask;
import com.hyrrapp.modules.candidate.planner.entity.ReminderStatus;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerReminderRepository;
import com.hyrrapp.modules.candidate.planner.repository.CandidatePlannerTaskRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class CandidatePlannerReminderScheduler {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' hh:mm a");

    private final CandidatePlannerReminderRepository reminderRepository;
    private final CandidatePlannerTaskRepository taskRepository;
    private final NotificationService notificationService;

    private volatile LocalDateTime lastRun = LocalDateTime.now();
    private volatile int consecutiveFailures = 0;

    public LocalDateTime getLastRun() {
        return lastRun;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    @Scheduled(fixedDelayString = "${hyrrapp.candidate.planner.reminder-poll-ms:15000}")
    public void sweepAndDispatchReminders() {
        try {
            recoverStaleProcessingReminders();
            processDueReminders();
            lastRun = LocalDateTime.now();
            consecutiveFailures = 0;
        } catch (Exception ex) {
            consecutiveFailures++;
            log.error("[CandidatePlannerReminderScheduler] Sweep encountered error: {}", ex.getMessage());
        }
    }

    @Transactional
    public void recoverStaleProcessingReminders() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(5);
        List<CandidatePlannerReminder> stale = reminderRepository.findByStatusAndRemindAtBefore(
                ReminderStatus.PROCESSING, threshold
        );
        for (CandidatePlannerReminder r : stale) {
            r.setStatus(ReminderStatus.PENDING);
        }
        if (!stale.isEmpty()) {
            reminderRepository.saveAll(stale);
            log.info("[CandidatePlannerReminderScheduler] Recovered {} stale reminders to PENDING", stale.size());
        }
    }

    @Transactional
    public void processDueReminders() {
        LocalDateTime now = LocalDateTime.now();
        List<CandidatePlannerReminder> due = reminderRepository.findByStatusAndRemindAtBefore(
                ReminderStatus.PENDING, now
        );

        for (CandidatePlannerReminder reminder : due) {
            try {
                reminder.setStatus(ReminderStatus.PROCESSING);
                reminderRepository.saveAndFlush(reminder);

                Optional<CandidatePlannerTask> taskOpt = taskRepository.findById(reminder.getTaskId());
                if (taskOpt.isEmpty()) {
                    reminder.setStatus(ReminderStatus.CANCELLED);
                    reminder.setErrorMessage("Associated task was deleted");
                    reminderRepository.save(reminder);
                    continue;
                }

                CandidatePlannerTask task = taskOpt.get();
                if (task.isCompleted()) {
                    reminder.setStatus(ReminderStatus.CANCELLED);
                    reminder.setErrorMessage("Task already completed");
                    reminderRepository.save(reminder);
                    continue;
                }

                String dueFormatted = task.getDueDate() != null ? task.getDueDate().format(FORMATTER) : "N/A";
                String message = String.format("Reminder: Personal task '%s' is due on %s. Category: %s",
                        task.getTitle(), dueFormatted, task.getCategory().name());

                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(reminder.getUserId())
                        .type(NotificationType.INTERVIEW_REMINDER)
                        .title("Planner Reminder: " + task.getTitle())
                        .message(message)
                        .relatedResourceType(task.getApplicationId() != null ? RelatedResourceType.APPLICATION : RelatedResourceType.GENERAL)
                        .relatedResourceId(task.getApplicationId())
                        .idempotencyKey(reminder.getIdempotencyKey())
                        .build();

                notificationService.createNotification(cmd);

                reminder.setStatus(ReminderStatus.SENT);
                reminder.setSentAt(LocalDateTime.now());
                reminderRepository.save(reminder);

                log.info("[CandidatePlannerReminderScheduler] Dispatched reminder {} for task {}",
                        reminder.getId(), task.getId());
            } catch (Exception ex) {
                log.error("[CandidatePlannerReminderScheduler] Failed to dispatch reminder {}: {}",
                        reminder.getId(), ex.getMessage());
                reminder.setStatus(ReminderStatus.FAILED);
                reminder.setErrorMessage(ex.getMessage() != null ? ex.getMessage().substring(0, Math.min(ex.getMessage().length(), 490)) : "Unknown dispatch error");
                reminderRepository.save(reminder);
            }
        }
    }
}

