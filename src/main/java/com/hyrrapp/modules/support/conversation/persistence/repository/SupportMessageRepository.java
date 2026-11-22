package com.hyrrapp.modules.support.conversation.persistence.repository;

import com.hyrrapp.modules.support.conversation.persistence.entity.SupportMessageEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportMessageRepository extends JpaRepository<SupportMessageEntity, Long> {
    List<SupportMessageEntity> findByConversation_ConversationIdAndVisibilityOrderByCreatedAtAscIdAsc(
            String conversationId, String visibility, Pageable pageable);
    List<SupportMessageEntity> findByConversation_ConversationIdOrderByCreatedAtAscIdAsc(String conversationId);
    long countByConversation_ConversationIdAndVisibility(String conversationId, String visibility);
    Optional<SupportMessageEntity> findByConversation_ConversationIdAndClientIdempotencyKey(String conversationId, String key);
    Optional<SupportMessageEntity> findByConversation_ConversationIdAndMessageIdIgnoreCase(String conversationId, String messageId);
}
