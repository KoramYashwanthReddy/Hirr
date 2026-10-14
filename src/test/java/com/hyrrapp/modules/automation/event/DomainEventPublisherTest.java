package com.hyrrapp.modules.automation.event;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.impl.DomainEventPublisherImpl;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DomainEventPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private DomainEventPublisher domainEventPublisher;

    @BeforeEach
    void setUp() {
        domainEventPublisher = new DomainEventPublisherImpl(outboxEventRepository, applicationEventPublisher, new ObjectMapper());
    }

    @Test
    @DisplayName("Should persist OutboxEvent and publish Spring event")
    void testPublishEvent() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(100L)
                .userId(1L)
                .payload(Map.of("company", "Google", "jobTitle", "SWE"))
                .build();

        domainEventPublisher.publish(event);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());

        OutboxEvent saved = outboxCaptor.getValue();
        assertThat(saved.getEventId()).isEqualTo(event.getEventId());
        assertThat(saved.getEventType()).isEqualTo(EventType.APPLICATION_CREATED);
        assertThat(saved.getAggregateType()).isEqualTo("JOB_APPLICATION");
        assertThat(saved.getAggregateId()).isEqualTo(100L);
        assertThat(saved.getUserId()).isEqualTo(1L);
        assertThat(saved.getPayload()).contains("Google");

        verify(applicationEventPublisher).publishEvent(event);
    }

    @Test
    @DisplayName("Delivery registration failure propagates from event publication")
    void deliveryRegistrationFailureIsNotReportedAsSuccess() {
        WebhookDeliveryEnqueuer enqueuer = org.mockito.Mockito.mock(WebhookDeliveryEnqueuer.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("delivery database unavailable")).when(enqueuer).enqueue(org.mockito.Mockito.any());
        DomainEventPublisher failingPublisher = new DomainEventPublisherImpl(outboxEventRepository, applicationEventPublisher, new ObjectMapper(), enqueuer);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class, () -> failingPublisher.publish(DomainEvent.builder().eventType(EventType.APPLICATION_CREATED).userId(1L).build()));
        org.mockito.Mockito.verify(applicationEventPublisher, org.mockito.Mockito.never()).publishEvent(org.mockito.Mockito.any());
    }
}
