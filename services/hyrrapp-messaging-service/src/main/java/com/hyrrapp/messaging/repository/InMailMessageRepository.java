package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.InMailMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InMailMessageRepository extends JpaRepository<InMailMessage, Long> {

    Optional<InMailMessage> findByConversationId(Long conversationId);

    Optional<InMailMessage> findByMessageId(Long messageId);

    Page<InMailMessage> findBySenderIdOrderByCreatedAtDesc(Long senderId, Pageable pageable);

    Page<InMailMessage> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);
}
