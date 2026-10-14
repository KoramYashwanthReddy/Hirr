package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.modules.automation.event.DomainEvent;

public interface WebhookDeliveryEnqueuer {
    void enqueue(DomainEvent event);
}
