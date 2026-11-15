package com.hyrrapp.modules.support.job.registry;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.notification.dto.DispatchNotificationRequest;
import com.hyrrapp.modules.support.notification.dto.NotificationDeliveryDto;
import com.hyrrapp.modules.support.notification.dto.NotificationRecordDto;
import com.hyrrapp.modules.support.notification.service.NotificationDispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDeliveryJobHandler implements JobHandler {

    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private NotificationDispatchService notificationDispatchService;

    @Override
    public String getSupportedJobType() {
        return "NOTIFICATION_DELIVERY_DISPATCH";
    }

    @Override
    public JobExecutionResult execute(BackgroundJobEntity job) {
        if (notificationDispatchService == null) {
            log.warn("NotificationDispatchService is not configured in this profile.");
            return JobExecutionResult.retryableFailure("PROVIDER_UNAVAILABLE", "NotificationDispatchService dependency not initialized");
        }

        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
            Long recipientId = payload.get("recipientId") != null ? Long.valueOf(payload.get("recipientId").toString()) : null;
            String category = (String) payload.get("category");
            String recipientEmail = (String) payload.get("recipientEmail");
            String templateKey = (String) payload.get("templateKey");
            String title = (String) payload.get("title");
            String content = (String) payload.get("content");
            @SuppressWarnings("unchecked")
            Map<String, Object> templateVariables = (Map<String, Object>) payload.get("templateVariables");

            if (recipientId == null || category == null || category.isBlank()) {
                return JobExecutionResult.terminalFailure("INVALID_PAYLOAD", "recipientId and category are required");
            }

            DispatchNotificationRequest dispatchReq = DispatchNotificationRequest.builder()
                    .recipientId(recipientId)
                    .recipientEmail(recipientEmail)
                    .category(category)
                    .templateKey(templateKey)
                    .title(title)
                    .content(content)
                    .templateVariables(templateVariables)
                    .correlationId(job.getCorrelationId())
                    .build();

            NotificationRecordDto recordDto = notificationDispatchService.dispatchNotification(dispatchReq);

            // Verify channel outcomes
            boolean anyRetryable = false;
            boolean anyTerminal = false;
            String failureSummary = null;
            String failureCat = null;

            if (recordDto.getDeliveries() != null) {
                for (NotificationDeliveryDto d : recordDto.getDeliveries()) {
                    if ("FAILED".equals(d.getStatus())) {
                        String cat = d.getFailureCategory();
                        if ("TIMEOUT".equals(cat) || "PROVIDER_UNAVAILABLE".equals(cat) || "RATE_LIMITED".equals(cat)) {
                            anyRetryable = true;
                            failureCat = cat;
                            failureSummary = d.getFailureSummary();
                        } else {
                            anyTerminal = true;
                            failureCat = cat;
                            failureSummary = d.getFailureSummary();
                        }
                    }
                }
            }

            if (anyRetryable) {
                return JobExecutionResult.retryableFailure(failureCat != null ? failureCat : "TIMEOUT",
                        failureSummary != null ? failureSummary : "Transient delivery failure occurred");
            }
            if (anyTerminal) {
                return JobExecutionResult.terminalFailure(failureCat != null ? failureCat : "INVALID_RECIPIENT",
                        failureSummary != null ? failureSummary : "Permanent delivery error");
            }

            return JobExecutionResult.success("Notification delivered/suppressed cleanly via Module 92 governance");

        } catch (Exception e) {
            log.error("Failed to process notification delivery job {}: {}", job.getJobId(), e.getMessage(), e);
            return JobExecutionResult.retryableFailure("TIMEOUT", "Unexpected exception during delivery execution: " + e.getMessage());
        }
    }
}

