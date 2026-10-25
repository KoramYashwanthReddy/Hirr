package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findByConversationIdAndIsDeletedFalseOrderByCreatedAtDesc(Long conversationId, Pageable pageable);

    Page<Message> findByConversationIdAndIsDeletedFalseOrderByCreatedAtAsc(Long conversationId, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.conversationId = :conversationId AND m.isDeleted = false " +
           "AND LOWER(m.content) LIKE LOWER(CONCAT('%', :query, '%')) " +
           "ORDER BY m.createdAt DESC")
    Page<Message> searchInConversation(
            @Param("conversationId") Long conversationId,
            @Param("query") String query,
            Pageable pageable
    );

    long countByConversationIdAndIsDeletedFalse(Long conversationId);

    List<Message> findTop20ByConversationIdAndIsDeletedFalseOrderByCreatedAtDesc(Long conversationId);
}
