package com.hyrrapp.modules.websocket.listener;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import com.hyrrapp.modules.websocket.mapper.RealtimeEventMapper;
import com.hyrrapp.modules.websocket.publisher.RealtimePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DomainEventRealtimeListener {

    private final RealtimeEventMapper realtimeEventMapper;
    private final RealtimePublisher realtimePublisher;
    private final UserRepository userRepository;

    /**
     * Listen to DomainEvents published by Module 14 and deliver them via WebSocket.
     * Runs asynchronously so WebSocket delivery does NOT block or extend business transactions.
     */
    @EventListener
    @Async
    public void onDomainEvent(DomainEvent event) {
        if (event == null || event.getUserId() == null) {
            return;
        }

        Optional<RealtimeMessage<?>> realtimeMessage = realtimeEventMapper.toRealtimeMessage(event);
        if (realtimeMessage.isEmpty()) {
            return;
        }

        String userEmail = resolveUserEmail(event.getUserId());
        if (userEmail == null) {
            log.warn("Cannot deliver realtime event: userId {} not found", event.getUserId());
            return;
        }

        realtimePublisher.publishToUser(userEmail, realtimeMessage.get());

        log.debug("Realtime event [{}] dispatched for eventId: {}",
                event.getEventType(), event.getEventId());
    }

    private String resolveUserEmail(Long userId) {
        try {
            return userRepository.findById(userId)
                    .map(user -> user.getEmail())
                    .orElse(null);
        } catch (Exception ex) {
            log.warn("Failed to resolve email for userId {}: {}", userId, ex.getMessage());
            return null;
        }
    }
}
