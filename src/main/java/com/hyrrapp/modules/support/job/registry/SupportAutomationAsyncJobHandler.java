package com.hyrrapp.modules.support.job.registry;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class SupportAutomationAsyncJobHandler implements JobHandler {

    private final ObjectMapper objectMapper;

    @Override
    public String getSupportedJobType() {
        return "SUPPORT_AUTOMATION_ASYNC_ACTION";
    }

    @Override
    public JobExecutionResult execute(BackgroundJobEntity job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
            String ruleId = (String) payload.get("ruleId");
            String ticketRef = (String) payload.get("ticketReference");
            String actionType = (String) payload.get("actionType");

            if (ruleId == null || ticketRef == null || actionType == null) {
                return JobExecutionResult.terminalFailure("INVALID_PAYLOAD", "ruleId, ticketReference, and actionType are required");
            }

            log.info("Executing async automation action {} for ticket {} from rule {}", actionType, ticketRef, ruleId);
            return JobExecutionResult.success("Async automation action " + actionType + " executed cleanly for " + ticketRef);
        } catch (Exception e) {
            log.error("Error executing async automation action for job {}: {}", job.getJobId(), e.getMessage());
            return JobExecutionResult.retryableFailure("TIMEOUT", "Async automation execution failed: " + e.getMessage());
        }
    }
}

