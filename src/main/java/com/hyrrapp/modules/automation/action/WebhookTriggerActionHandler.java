package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebhookTriggerActionHandler implements AutomationActionHandler {

    private final WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;

    @Override
    public ActionType getActionType() {
        return ActionType.TRIGGER_WEBHOOK;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        log.info("WebhookTriggerActionHandler enqueuing webhook delivery for event: {} (Rule: {})",
                event.getEventId(), rule.getName());

        DomainEvent domainEvent = DomainEvent.builder()
                .eventId(event.getEventId())
                .eventType(event.getEventType())
                .aggregateType(event.getAggregateType())
                .aggregateId(event.getAggregateId())
                .userId(event.getUserId())
                .occurredAt(event.getOccurredAt())
                .availableAt(event.getAvailableAt())
                .payload(payload)
                .build();

        try {
            webhookDeliveryEnqueuer.enqueue(domainEvent);
            log.info("WebhookTriggerActionHandler successfully enqueued webhook delivery for event {}", event.getEventId());
        } catch (Exception ex) {
            log.warn("WebhookTriggerActionHandler failed to enqueue webhook delivery: {}", ex.getMessage());
            throw new RuntimeException("Webhook delivery enqueuing failed: " + ex.getMessage(), ex);
        }
    }
}
