package com.hyrrapp.modules.recruitment.jobs.handler;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationRequestDto;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class InterviewReminderJobHandler implements JobHandler {

    private final InterviewRepository interviewRepository;
    private final RecruitmentNotificationService notificationService;

    @Override
    public JobType getJobType() {
        return JobType.INTERVIEW_REMINDER_DISPATCH;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowEnd = now.plusHours(24);

        log.info("Executing INTERVIEW_REMINDER_DISPATCH for interviews between [{}] and [{}]", now, windowEnd);

        List<Interview> activeInterviews = interviewRepository.findAll().stream()
                .filter(i -> i.getScheduledAt() != null
                        && i.getScheduledAt().isAfter(now)
                        && i.getScheduledAt().isBefore(windowEnd)
                        && (i.getStatus() == InterviewStatus.SCHEDULED || i.getStatus() == InterviewStatus.RESCHEDULED))
                .toList();

        int remindersSent = 0;
        for (Interview interview : activeInterviews) {
            // Re-validate current canonical business state
            if (interview.getStatus() == InterviewStatus.CANCELLED || interview.getStatus() == InterviewStatus.COMPLETED) {
                log.debug("Skipping reminder for cancelled or completed interview ID: {}", interview.getId());
                continue;
            }

            Long candidateId = interview.getApplication() != null && interview.getApplication().getUser() != null
                    ? interview.getApplication().getUser().getId() : null;
            String candidateEmail = interview.getApplication() != null ? interview.getApplication().getCandidateEmailSnapshot() : null;
            Long companyId = interview.getApplication() != null ? interview.getApplication().getCompanyId() : 0L;

            if (candidateId != null || candidateEmail != null) {
                RecruitmentNotificationRequestDto notifReq = RecruitmentNotificationRequestDto.builder()
                        .recipientUserId(candidateId)
                        .recipientEmail(candidateEmail)
                        .tenantId(companyId != null ? companyId : 0L)
                        .notificationType("INTERVIEW_REMINDER")
                        .title("Reminder: Upcoming Interview Scheduled")
                        .message("Your interview is scheduled for " + interview.getScheduledAt() + ". Please check your dashboard for details.")
                        .channel("BOTH")
                        .relatedResourceType("INTERVIEW")
                        .relatedResourceId(interview.getId())
                        .isMandatory(false)
                        .idempotencyKey("remind-interview-" + interview.getId() + "-" + now.toLocalDate())
                        .correlationId(context.getCorrelationId())
                        .metadata(Map.of("interviewId", interview.getId(), "scheduledAt", interview.getScheduledAt().toString()))
                        .build();

                try {
                    notificationService.dispatchNotification(notifReq);
                    remindersSent++;
                } catch (Exception ex) {
                    log.warn("Failed to dispatch reminder for interview {}: {}", interview.getId(), ex.getMessage());
                }
            }
        }

        return JobExecutionResult.success("Scanned and sent " + remindersSent + " interview reminders");
    }
}

