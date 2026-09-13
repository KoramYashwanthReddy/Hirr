package com.hyrrapp.modules.websocket.publisher;

import com.hyrrapp.modules.websocket.config.WebSocketProperties;
import com.hyrrapp.modules.websocket.dto.ApplicationCreatedData;
import com.hyrrapp.modules.websocket.dto.RealtimeEventType;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RealtimePublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private WebSocketProperties properties;
    private RealtimePublisher publisher;

    @BeforeEach
    void setUp() {
        properties = new WebSocketProperties();
        properties.setEnabled(true);
        publisher = new RealtimePublisher(messagingTemplate, properties);
    }

    @Test
    @DisplayName("Should deliver message to user destination")
    void testPublishToUser() {
        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .data(ApplicationCreatedData.builder().company("Acme").build())
                .build();

        publisher.publishToUser("user@example.com", message);

        verify(messagingTemplate).convertAndSendToUser(eq("user@example.com"), eq("/queue/realtime"), eq(message));
    }

    @Test
    @DisplayName("Should not deliver when WebSocket is disabled")
    void testPublishWhenDisabled() {
        properties.setEnabled(false);
        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .build();

        publisher.publishToUser("user@example.com", message);

        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @DisplayName("Should not throw when MessagingException occurs - business ops must not be affected")
    void testPublishHandlesMessagingException() {
        doThrow(new MessagingException("Connection lost"))
                .when(messagingTemplate).convertAndSendToUser(anyString(), anyString(), any());

        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .build();

        publisher.publishToUser("user@example.com", message);
    }

    @Test
    @DisplayName("Should not throw when null email provided")
    void testPublishWithNullEmail() {
        RealtimeMessage<ApplicationCreatedData> message = RealtimeMessage.<ApplicationCreatedData>builder()
                .eventType(RealtimeEventType.APPLICATION_CREATED)
                .build();

        publisher.publishToUser(null, message);
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    @DisplayName("Should not throw when null message provided")
    void testPublishWithNullMessage() {
        publisher.publishToUser("user@example.com", null);
        verifyNoInteractions(messagingTemplate);
    }
}
