package com.hyrrapp.modules.automation.event;

public interface DomainEventPublisher {

    void publish(DomainEvent event);
}
