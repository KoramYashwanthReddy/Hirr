package com.hyrrapp.modules.recruitment.jobs.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import com.hyrrapp.modules.recruitment.notification.entity.RecruitmentNotificationDelivery;
import com.hyrrapp.modules.recruitment.notification.repository.RecruitmentNotificationDeliveryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentNotificationDispatchJobHandler implements JobHandler {

    private final EmailCommunicationService emailService;
    private final RecruitmentNotificationDeliveryRepository deliveryRepository;
    private final ObjectMapper objectMapper;

    @Override
    public JobType getJobType() {
        return JobType.RECRUITMENT_NOTIFICATION_DISPATCH;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        String payloadJson = context.getPayload();
        if (payloadJson == null || payloadJson.isBlank()) {
            return JobExecutionResult.permanentFailure("Missing job payload for notification dispatch");
        }

        Map<String, Object> payload;
        try {
            payload = objectMapper.readValue(payloadJson, Map.class);
        } catch (Exception ex) {
            return JobExecutionResult.failure("Malformed JSON payload: " + ex.getMessage(), ErrorCategory.PERMANENT_INVALID_INPUT);
        }

        String deliveryRef = (String) payload.get("deliveryRef");
        String recipientEmail = (String) payload.get("recipientEmail");
        String title = (String) payload.get("title");

        if (recipientEmail == null || recipientEmail.isBlank()) {
            return JobExecutionResult.failure("Missing recipientEmail", ErrorCategory.PERMANENT_INVALID_INPUT);
        }

        log.info("Executing RECRUITMENT_NOTIFICATION_DISPATCH for deliveryRef [{}] to [{}]", deliveryRef, recipientEmail);

        try {
            emailService.sendEmail(SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(recipientEmail)
                    .subject(title != null ? title : "Recruitment Notification")
                    .emailType(EmailType.GENERAL)
                    .idempotencyKey("bg-notif-" + context.getJobId())
                    .build());

            if (deliveryRef != null) {
                Optional<RecruitmentNotificationDelivery> dOpt = deliveryRepository.findByDeliveryRef(deliveryRef);
                if (dOpt.isPresent()) {
                    RecruitmentNotificationDelivery delivery = dOpt.get();
                    delivery.setStatus("DELIVERED");
                    delivery.setDeliveredAt(LocalDateTime.now());
                    delivery.setProviderMessageId("job-" + context.getJobId());
                    deliveryRepository.save(delivery);
                }
            }

            return JobExecutionResult.success("Dispatched notification email successfully to " + recipientEmail);
        } catch (Exception ex) {
            log.warn("RecruitmentNotificationDispatch failed on attempt {}: {}", context.getAttemptNumber(), ex.getMessage());
            return JobExecutionResult.transientFailure("Transient email dispatch error: " + ex.getMessage());
        }
    }
}

