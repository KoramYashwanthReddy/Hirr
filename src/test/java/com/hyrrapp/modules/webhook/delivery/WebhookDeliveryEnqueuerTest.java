package com.hyrrapp.modules.webhook.delivery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebhookDeliveryEnqueuerTest {
    @Test void matchesOnlyActiveOwnerSubscribedEndpoint() {
        WebhookConfig endpoint = WebhookConfig.builder().id(4L).ownerUserId(9L).status("ACTIVE").active(true).events("APPLICATION_CREATED").configVersion(2).build();
        WebhookConfigRepository endpoints = mock(WebhookConfigRepository.class); WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
        when(endpoints.findByStatusAndActiveTrue("ACTIVE")).thenReturn(List.of(endpoint));
        new WebhookDeliveryEnqueuerImpl(endpoints, deliveries, new WebhookPayloadMapper(new ObjectMapper())).enqueue(DomainEvent.builder().eventId("e-1").eventType(EventType.APPLICATION_CREATED).userId(9L).build());
        ArgumentCaptor<WebhookDelivery> captor = ArgumentCaptor.forClass(WebhookDelivery.class);
        verify(deliveries).save(captor.capture());
        assertEquals("e-1", captor.getValue().getEventId());
        assertEquals("PENDING", captor.getValue().getStatus().name());
    }
    @Test void rejectsUnsubscribedWrongOwnerAndDuplicate() {
        WebhookConfig endpoint = WebhookConfig.builder().id(4L).ownerUserId(9L).status("ACTIVE").active(true).events("INTERVIEW_CREATED").configVersion(2).build();
        WebhookConfigRepository endpoints = mock(WebhookConfigRepository.class); WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
        when(endpoints.findByStatusAndActiveTrue("ACTIVE")).thenReturn(List.of(endpoint));
        WebhookDeliveryEnqueuerImpl enqueuer = new WebhookDeliveryEnqueuerImpl(endpoints, deliveries, new WebhookPayloadMapper(new ObjectMapper()));
        enqueuer.enqueue(DomainEvent.builder().eventType(EventType.APPLICATION_CREATED).userId(9L).build());
        enqueuer.enqueue(DomainEvent.builder().eventType(EventType.INTERVIEW_CREATED).userId(8L).build());
        when(deliveries.existsByEventIdAndEndpointId("e-2", 4L)).thenReturn(true);
        enqueuer.enqueue(DomainEvent.builder().eventId("e-2").eventType(EventType.INTERVIEW_CREATED).userId(9L).build());
        verify(deliveries, never()).save(any());
    }

    @Test void unsupportedEventCannotCreateDelivery() {
        WebhookConfigRepository endpoints = mock(WebhookConfigRepository.class); WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
        when(endpoints.findByStatusAndActiveTrue("ACTIVE")).thenReturn(List.of(WebhookConfig.builder().id(4L).ownerUserId(9L).status("ACTIVE").active(true).events("INACTIVITY").build()));
        new WebhookDeliveryEnqueuerImpl(endpoints, deliveries, new WebhookPayloadMapper(new ObjectMapper())).enqueue(DomainEvent.builder().eventType(EventType.INACTIVITY).userId(9L).build());
        verifyNoInteractions(deliveries);
    }

    @Test void deliveryPersistenceFailureIsPropagated() {
        WebhookConfigRepository endpoints = mock(WebhookConfigRepository.class); WebhookDeliveryRepository deliveries = mock(WebhookDeliveryRepository.class);
        when(endpoints.findByStatusAndActiveTrue("ACTIVE")).thenReturn(List.of(WebhookConfig.builder().id(4L).ownerUserId(9L).status("ACTIVE").active(true).events("APPLICATION_CREATED").build()));
        when(deliveries.save(any())).thenThrow(new IllegalStateException("database unavailable"));
        assertThrows(IllegalStateException.class, () -> new WebhookDeliveryEnqueuerImpl(endpoints, deliveries, new WebhookPayloadMapper(new ObjectMapper())).enqueue(DomainEvent.builder().eventType(EventType.APPLICATION_CREATED).userId(9L).build()));
    }
}
