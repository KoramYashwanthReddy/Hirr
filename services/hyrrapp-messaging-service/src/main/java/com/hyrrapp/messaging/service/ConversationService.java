package com.hyrrapp.messaging.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.messaging.dto.ConversationParticipantDto;
import com.hyrrapp.messaging.dto.ConversationResponse;
import com.hyrrapp.messaging.dto.CreateConversationRequest;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ConversationService {

    PageResponse<ConversationResponse> getUserConversations(Long userId, boolean unreadOnly, Pageable pageable);

    ConversationResponse getConversation(Long conversationId, Long userId);

    ConversationResponse createConversation(MessagingPrincipal principal, CreateConversationRequest request);

    ConversationResponse getOrCreateDirectConversation(Long user1Id, Long user2Id);

    void markConversationAsRead(Long conversationId, Long userId);

    List<ConversationParticipantDto> getParticipants(Long conversationId, Long userId);
}
