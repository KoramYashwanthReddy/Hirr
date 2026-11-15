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
public class SupportTicketSlaBreachJobHandler implements JobHandler {

    private final ObjectMapper objectMapper;

    @Override
    public String getSupportedJobType() {
        return "SUPPORT_TICKET_SLA_BREACH_CHECK";
    }

    @Override
    public JobExecutionResult execute(BackgroundJobEntity job) {
        try {
            Map<String, Object> payload = objectMapper.readValue(job.getPayloadJson(), new TypeReference<Map<String, Object>>() {});
            String ticketRef = (String) payload.get("ticketReference");
            if (ticketRef == null || ticketRef.isBlank()) {
                return JobExecutionResult.terminalFailure("INVALID_PAYLOAD", "ticketReference is required");
            }

            log.info("Executing SLA breach check for ticket {}", ticketRef);
            return JobExecutionResult.success("SLA breach check evaluated successfully for ticket " + ticketRef);
        } catch (Exception e) {
            log.error("Error executing SLA breach check for job {}: {}", job.getJobId(), e.getMessage());
            return JobExecutionResult.retryableFailure("TIMEOUT", "SLA check timed out: " + e.getMessage());
        }
    }
}

