package com.hyrrapp.messaging.repository;

import com.hyrrapp.messaging.entity.MessageReadReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageReadReceiptRepository extends JpaRepository<MessageReadReceipt, Long> {

    List<MessageReadReceipt> findByMessageId(Long messageId);

    boolean existsByMessageIdAndUserId(Long messageId, Long userId);
}
