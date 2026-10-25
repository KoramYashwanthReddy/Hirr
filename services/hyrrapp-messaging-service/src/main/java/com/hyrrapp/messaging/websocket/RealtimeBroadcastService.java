package com.hyrrapp.messaging.websocket;

import com.hyrrapp.messaging.dto.MessageResponse;
import com.hyrrapp.messaging.dto.RealtimeChatPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimeBroadcastService {

    private final SimpMessagingTemplate messagingTemplate;

    public void broadcastMessage(Long conversationId, MessageResponse message) {
        String destination = "/topic/conversations/" + conversationId;
        RealtimeChatPayload payload = RealtimeChatPayload.builder()
                .eventType("MESSAGE_CREATED")
                .conversationId(conversationId)
                .senderId(message.getSenderId())
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();

        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.info("Broadcasted MESSAGE_CREATED to {}: messageId={}", destination, message.getId());
        } catch (Exception ex) {
            log.warn("Failed to broadcast real-time message to {}: {}", destination, ex.getMessage());
        }
    }

    public void broadcastMessageEdited(Long conversationId, MessageResponse message) {
        String destination = "/topic/conversations/" + conversationId;
        RealtimeChatPayload payload = RealtimeChatPayload.builder()
                .eventType("MESSAGE_EDITED")
                .conversationId(conversationId)
                .senderId(message.getSenderId())
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();

        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.info("Broadcasted MESSAGE_EDITED to {}", destination);
        } catch (Exception ex) {
            log.warn("Failed to broadcast real-time edit to {}: {}", destination, ex.getMessage());
        }
    }

    public void broadcastMessageDeleted(Long conversationId, Long messageId, Long senderId) {
        String destination = "/topic/conversations/" + conversationId;
        RealtimeChatPayload payload = RealtimeChatPayload.builder()
                .eventType("MESSAGE_DELETED")
                .conversationId(conversationId)
                .senderId(senderId)
                .note("Message " + messageId + " was deleted")
                .timestamp(LocalDateTime.now())
                .build();

        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.info("Broadcasted MESSAGE_DELETED to {}", destination);
        } catch (Exception ex) {
            log.warn("Failed to broadcast real-time delete to {}: {}", destination, ex.getMessage());
        }
    }

    public void broadcastReadReceipt(Long conversationId, Long userId) {
        String destination = "/topic/conversations/" + conversationId;
        RealtimeChatPayload payload = RealtimeChatPayload.builder()
                .eventType("READ_RECEIPT")
                .conversationId(conversationId)
                .senderId(userId)
                .timestamp(LocalDateTime.now())
                .build();

        try {
            messagingTemplate.convertAndSend(destination, payload);
            log.info("Broadcasted READ_RECEIPT to {} for userId={}", destination, userId);
        } catch (Exception ex) {
            log.warn("Failed to broadcast real-time read receipt to {}: {}", destination, ex.getMessage());
        }
    }

    public void broadcastTyping(Long conversationId, Long userId, boolean isTyping) {
        String destination = "/topic/conversations/" + conversationId;
        RealtimeChatPayload payload = RealtimeChatPayload.builder()
                .eventType(isTyping ? "TYPING_START" : "TYPING_STOP")
                .conversationId(conversationId)
                .senderId(userId)
                .timestamp(LocalDateTime.now())
                .build();

        try {
            messagingTemplate.convertAndSend(destination, payload);
        } catch (Exception ex) {
            log.warn("Failed to broadcast typing indicator to {}: {}", destination, ex.getMessage());
        }
    }
}
