package com.hyrrapp.modules.websocket.listener;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.websocket.dto.ApplicationCreatedData;
import com.hyrrapp.modules.websocket.dto.RealtimeEventType;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import com.hyrrapp.modules.websocket.mapper.RealtimeEventMapper;
import com.hyrrapp.modules.websocket.publisher.RealtimePublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DomainEventRealtimeListenerTest {

    @Mock
    private RealtimeEventMapper realtimeEventMapper;

    @Mock
    private RealtimePublisher realtimePublisher;

    @Mock
    private UserRepository userRepository;

    private DomainEventRealtimeListener listener;

    @BeforeEach
    void setUp() {
        listener = new DomainEventRealtimeListener(realtimeEventMapper, realtimePublisher, userRepository);
    }

    @Test
    @DisplayName("Should dispatch realtime message when domain event maps successfully")
    void testDispatchesOnMappedEvent() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(10L)
                .userId(1L)
                .payload(Map.of("applicationId", 10L, "company", "Acme", "jobTitle", "Dev", "status", "APPLIED"))
                .build();

        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .build();

        User user = mock(User.class);
        when(user.getEmail()).thenReturn("user@example.com");
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(realtimeEventMapper.toRealtimeMessage(event)).thenReturn(Optional.of(message));

        listener.onDomainEvent(event);

        verify(realtimePublisher).publishToUser("user@example.com", message);
    }

    @Test
    @DisplayName("Should skip delivery when event is not mappable")
    void testSkipsWhenNotMappable() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.USER_REGISTERED)
                .userId(1L)
                .build();

        when(realtimeEventMapper.toRealtimeMessage(event)).thenReturn(Optional.empty());

        listener.onDomainEvent(event);

        verifyNoInteractions(realtimePublisher);
    }

    @Test
    @DisplayName("Should skip delivery when userId is null")
    void testSkipsWhenUserIdIsNull() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .build();

        listener.onDomainEvent(event);

        verifyNoInteractions(realtimeEventMapper);
        verifyNoInteractions(realtimePublisher);
    }

    @Test
    @DisplayName("Should skip delivery when user not found")
    void testSkipsWhenUserNotFound() {
        DomainEvent event = DomainEvent.builder()
                .eventType(EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(10L)
                .userId(999L)
                .build();

        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .build();

        when(realtimeEventMapper.toRealtimeMessage(event)).thenReturn(Optional.of(message));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        listener.onDomainEvent(event);

        verifyNoInteractions(realtimePublisher);
    }
}
