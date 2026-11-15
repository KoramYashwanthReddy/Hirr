package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationActionDto {

    /**
     * Action type: ASSIGN_TO_QUEUE, ASSIGN_TO_AGENT, CHANGE_PRIORITY,
     * CHANGE_CATEGORY, ADD_TAG, ADD_INTERNAL_NOTE, TRIGGER_ESCALATION, REQUEST_NOTIFICATION.
     */
    private String actionType;

    /**
     * Action-specific validated parameters.
     */
    private Map<String, Object> parameters;
}

