package com.hyrrapp.modules.eventbus;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.automation.event.impl.DomainEventPublisherImpl;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryEnqueuer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Module 22 - Internal Event Bus routing, dispatch contracts, and delivery guarantees.
 */
@ExtendWith(MockitoExtension.class)
class EventBusRoutingIntegrationTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private WebhookDeliveryEnqueuer webhookDeliveryEnqueuer;

    private DomainEventPublisher publisher;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        publisher = new DomainEventPublisherImpl(
                outboxEventRepository,
                applicationEventPublisher,
                objectMapper,
                webhookDeliveryEnqueuer
        );
    }

    @Test
    @DisplayName("Verified domain event publishes to outbox, Spring listeners, and webhook enqueuer")
    void verifiedDomainEventRoutesToAllTargets() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(404L)
                .userId(12L)
                .payload(Map.of("previousStatus", "APPLIED", "newStatus", "INTERVIEWING"))
                .build();

        publisher.publish(event);

        // Verify transactional outbox persistence (at-least-once foundation)
        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent saved = outboxCaptor.getValue();

        assertThat(saved.getEventId()).isEqualTo(event.getEventId());
        assertThat(saved.getEventType()).isEqualTo(EventType.APPLICATION_STATUS_CHANGED);
        assertThat(saved.getUserId()).isEqualTo(12L);
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getAttemptCount()).isZero();

        // Verify in-process Spring listener dispatch
        verify(applicationEventPublisher).publishEvent(event);

        // Verify webhook engine enqueueing
        verify(webhookDeliveryEnqueuer).enqueue(event);
    }

    @Test
    @DisplayName("Outbox failure prevents downstream dispatch to maintain consistency")
    void outboxFailureHaltsDownstreamDispatch() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.STAGE_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(500L)
                .userId(12L)
                .build();

        doThrow(new RuntimeException("Database error saving outbox"))
                .when(outboxEventRepository).save(any(OutboxEvent.class));

        assertThatThrownBy(() -> publisher.publish(event))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Database error");

        verifyNoInteractions(applicationEventPublisher);
        verifyNoInteractions(webhookDeliveryEnqueuer);
    }

    @Test
    @DisplayName("Webhook enqueuer failure prevents silent event loss")
    void webhookEnqueuerFailureFailsPublisher() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.INTERVIEW_CREATED)
                .aggregateType("INTERVIEW")
                .aggregateId(700L)
                .userId(12L)
                .build();

        doThrow(new IllegalStateException("Webhook queue unavailable"))
                .when(webhookDeliveryEnqueuer).enqueue(any(DomainEvent.class));

        assertThatThrownBy(() -> publisher.publish(event))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Webhook queue unavailable");

        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("At-least-once guarantee contract: internal types are never webhook-eligible")
    void internalOnlyTypesContract() {
        assertThat(EventBusService.INTERNAL_ONLY).contains(
                EventType.INACTIVITY,
                EventType.SCHEDULED,
                EventType.EXECUTION_FAILED
        );

        for (EventType internal : EventBusService.INTERNAL_ONLY) {
            assertThat(EventBusService.WEBHOOK_SUPPORTED).doesNotContain(internal);
            assertThat(EventBusService.WORKFLOW_SUPPORTED).doesNotContain(internal);
        }
    }
}
