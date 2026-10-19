package com.hyrrapp.modules.company.service.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationRetryJobHandler implements VerificationJobHandler {

    private final EmailCommunicationService emailCommunicationService;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.NOTIFICATION_DISPATCH_RETRY;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Executing background notification retry for job {}", job.getJobId());

        if (job.getPayloadJson() == null || job.getPayloadJson().isBlank()) {
            log.warn("Notification retry job {} has empty payload. Skipping.", job.getJobId());
            return;
        }

        try {
            Map<?, ?> map = objectMapper.readValue(job.getPayloadJson(), Map.class);
            String recipient = (String) (map.get("recipientEmail") != null ? map.get("recipientEmail") : map.get("to"));
            String subject = (String) map.get("subject");
            String body = (String) map.get("body");
            String emailTypeStr = (String) map.get("emailType");
            EmailType emailType = EmailType.GENERAL;
            if (emailTypeStr != null) {
                try {
                    emailType = EmailType.valueOf(emailTypeStr);
                } catch (IllegalArgumentException ignored) {
                }
            }

            Map<String, Object> templateVars = new HashMap<>();
            if (body != null) {
                templateVars.put("body", body);
                templateVars.put("message", body);
            }

            if (recipient != null && !recipient.isBlank() && subject != null) {
                SendEmailRequest request = SendEmailRequest.builder()
                        .recipientEmail(recipient)
                        .emailType(emailType)
                        .subject(subject)
                        .templateVariables(templateVars)
                        .idempotencyKey("job-" + job.getJobId() + "-attempt-" + job.getAttempts())
                        .build();
                emailCommunicationService.sendEmail(request);
                log.info("Successfully retried notification email to {} via job {}", recipient, job.getJobId());
            }
        } catch (Exception ex) {
            log.error("Failed to execute notification retry for job {}: {}", job.getJobId(), ex.getMessage());
            throw ex;
        }
    }
}
