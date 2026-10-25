package com.hyrrapp.messaging.security;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.messaging.repository.ConversationParticipantRepository;
import com.hyrrapp.messaging.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ConversationAuthorizationGuard {

    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;

    public void validateConversationAccess(Long conversationId, Long userId) {
        if (conversationId == null || conversationId <= 0) {
            throw new IllegalArgumentException("Invalid conversation ID: " + conversationId);
        }
        if (userId == null || userId <= 0) {
            throw new AccessDeniedException("User authentication required to access conversation");
        }

        if (!conversationRepository.existsById(conversationId)) {
            throw new ResourceNotFoundException("Conversation not found with ID: " + conversationId);
        }

        boolean isParticipant = participantRepository.existsByConversationIdAndUserId(conversationId, userId);
        if (!isParticipant) {
            log.warn("Access denied: user {} is not a participant of conversation {}", userId, conversationId);
            throw new AccessDeniedException("User is not an authorized participant of conversation: " + conversationId);
        }
    }

    public boolean isParticipant(Long conversationId, Long userId) {
        if (conversationId == null || userId == null) return false;
        return participantRepository.existsByConversationIdAndUserId(conversationId, userId);
    }
}
