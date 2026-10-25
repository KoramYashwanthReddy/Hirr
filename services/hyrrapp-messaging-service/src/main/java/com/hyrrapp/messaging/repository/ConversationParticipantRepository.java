package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.ConversationParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationParticipantRepository extends JpaRepository<ConversationParticipant, Long> {

    List<ConversationParticipant> findByConversationId(Long conversationId);

    Optional<ConversationParticipant> findByConversationIdAndUserId(Long conversationId, Long userId);

    boolean existsByConversationIdAndUserId(Long conversationId, Long userId);

    List<ConversationParticipant> findByUserId(Long userId);

    @Query("SELECT COALESCE(SUM(p.unreadCount), 0) FROM ConversationParticipant p WHERE p.userId = :userId AND p.isMuted = false")
    Long sumUnreadCountByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("UPDATE ConversationParticipant p SET p.unreadCount = p.unreadCount + 1 " +
           "WHERE p.conversationId = :conversationId AND p.userId <> :excludeUserId")
    void incrementUnreadCountForOtherParticipants(
            @Param("conversationId") Long conversationId,
            @Param("excludeUserId") Long excludeUserId
    );

    @Modifying
    @Query("UPDATE ConversationParticipant p SET p.unreadCount = 0, p.lastReadAt = :readAt " +
           "WHERE p.conversationId = :conversationId AND p.userId = :userId")
    void markConversationAsRead(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId,
            @Param("readAt") LocalDateTime readAt
    );
}
