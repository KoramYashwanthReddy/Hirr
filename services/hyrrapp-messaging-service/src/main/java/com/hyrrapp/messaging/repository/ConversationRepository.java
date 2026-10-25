package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.domain.ConversationType;
import com.hyrrapp.messaging.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    @Query("SELECT c FROM Conversation c JOIN ConversationParticipant p ON c.id = p.conversationId " +
           "WHERE p.userId = :userId " +
           "ORDER BY c.lastMessageAt DESC NULLS LAST")
    Page<Conversation> findByParticipantUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT c FROM Conversation c JOIN ConversationParticipant p ON c.id = p.conversationId " +
           "WHERE p.userId = :userId AND p.unreadCount > 0 " +
           "ORDER BY c.lastMessageAt DESC NULLS LAST")
    Page<Conversation> findUnreadByParticipantUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT c FROM Conversation c " +
           "WHERE c.type = :type AND c.id IN (" +
           "  SELECT p1.conversationId FROM ConversationParticipant p1 " +
           "  JOIN ConversationParticipant p2 ON p1.conversationId = p2.conversationId " +
           "  WHERE p1.userId = :user1Id AND p2.userId = :user2Id" +
           ")")
    Optional<Conversation> findDirectConversationBetweenUsers(
            @Param("type") ConversationType type,
            @Param("user1Id") Long user1Id,
            @Param("user2Id") Long user2Id
    );
}
