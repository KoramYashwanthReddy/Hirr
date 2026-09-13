package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.enums.ActionType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class AutomationActionRegistry {

    private final Map<ActionType, AutomationActionHandler> handlerMap = new EnumMap<>(ActionType.class);

    public AutomationActionRegistry(List<AutomationActionHandler> handlers) {
        if (handlers != null) {
            for (AutomationActionHandler handler : handlers) {
                handlerMap.put(handler.getActionType(), handler);
            }
        }
    }

    public AutomationActionHandler getHandler(ActionType actionType) {
        return handlerMap.get(actionType);
    }
}
