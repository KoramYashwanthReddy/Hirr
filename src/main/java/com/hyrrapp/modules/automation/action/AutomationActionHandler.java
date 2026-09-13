package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;

import java.util.Map;

public interface AutomationActionHandler {

    ActionType getActionType();

    void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload);
}
