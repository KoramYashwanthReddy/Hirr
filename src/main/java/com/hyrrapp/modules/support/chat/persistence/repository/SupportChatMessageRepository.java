package com.hyrrapp.modules.support.chat.persistence.repository;

import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatMessageEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupportChatMessageRepository extends JpaRepository<SupportChatMessageEntity, Long> {
    List<SupportChatMessageEntity> findBySession_SessionIdOrderBySentAtAscIdAsc(String sessionId, Pageable pageable);
    List<SupportChatMessageEntity> findBySession_SessionIdOrderBySentAtAscIdAsc(String sessionId);
    Optional<SupportChatMessageEntity> findBySession_SessionIdAndClientIdempotencyKey(String sessionId, String key);
}
