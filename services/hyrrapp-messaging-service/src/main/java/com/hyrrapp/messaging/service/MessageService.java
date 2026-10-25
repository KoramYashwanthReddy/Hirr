package com.hyrrapp.messaging.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.messaging.dto.MessageResponse;
import com.hyrrapp.messaging.dto.SendMessageRequest;
import com.hyrrapp.messaging.dto.UnreadCountResponse;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import org.springframework.data.domain.Pageable;

public interface MessageService {

    PageResponse<MessageResponse> getConversationMessages(Long conversationId, Long userId, Pageable pageable);

    MessageResponse sendMessage(Long conversationId, MessagingPrincipal principal, SendMessageRequest request);

    MessageResponse editMessage(Long conversationId, Long messageId, MessagingPrincipal principal, String newContent);

    void deleteMessage(Long conversationId, Long messageId, MessagingPrincipal principal);

    PageResponse<MessageResponse> searchMessages(Long conversationId, Long userId, String query, Pageable pageable);

    UnreadCountResponse getUnreadCount(Long userId);

    void markMessageRead(Long conversationId, Long messageId, Long userId);
}
