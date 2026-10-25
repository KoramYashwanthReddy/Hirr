package com.hyrrapp.modules.automation.action;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class UpdateApplicationStatusActionHandler implements AutomationActionHandler {

    private final ApplicationPipelineService applicationPipelineService;
    private final ObjectMapper objectMapper;

    @Override
    public ActionType getActionType() {
        return ActionType.UPDATE_APPLICATION_STATUS;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        Long applicationId = null;
        if ("APPLICATION".equalsIgnoreCase(event.getAggregateType()) && event.getAggregateId() != null) {
            applicationId = event.getAggregateId();
        } else if (payload.get("applicationId") != null) {
            try {
                applicationId = Long.valueOf(payload.get("applicationId").toString());
            } catch (Exception ignored) {}
        }

        if (applicationId == null) {
            log.warn("UpdateApplicationStatusActionHandler skipped: missing applicationId (EventId: {})", event.getEventId());
            return;
        }

        ApplicationStatus targetStatus = ApplicationStatus.SCREENING;
        if (rule.getActionConfig() != null && !rule.getActionConfig().isBlank()) {
            try {
                JsonNode config = objectMapper.readTree(rule.getActionConfig());
                String statusStr = null;
                if (config.has("status")) statusStr = config.get("status").asText();
                else if (config.has("newStatus")) statusStr = config.get("newStatus").asText();
                else if (config.has("targetStatus")) statusStr = config.get("targetStatus").asText();

                if (statusStr != null) {
                    targetStatus = ApplicationStatus.valueOf(statusStr.trim().toUpperCase());
                }
            } catch (Exception ex) {
                log.debug("Could not parse target application status from actionConfig, using default: {}", ex.getMessage());
            }
        }

        String actorEmail = rule.getCreatedBy();
        if (actorEmail == null || actorEmail.isBlank()) {
            actorEmail = (String) payload.get("userEmail");
        }
        if (actorEmail == null || actorEmail.isBlank()) {
            actorEmail = "system@hyrrapp.internal";
        }

        try {
            applicationPipelineService.updateStatus(applicationId, targetStatus, actorEmail);
            log.info("UpdateApplicationStatusActionHandler transitioned application #{} to {} for rule '{}'",
                    applicationId, targetStatus, rule.getName());
        } catch (Exception ex) {
            log.error("Failed to update application #{} status to {}: {}", applicationId, targetStatus, ex.getMessage());
            throw new RuntimeException("Application status update failed: " + ex.getMessage(), ex);
        }
    }
}
