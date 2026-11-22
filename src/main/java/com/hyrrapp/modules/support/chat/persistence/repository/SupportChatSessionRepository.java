package com.hyrrapp.modules.support.chat.persistence.repository;

import com.hyrrapp.modules.support.chat.dto.ChatSessionStatus;
import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatSessionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SupportChatSessionRepository extends JpaRepository<SupportChatSessionEntity, Long> {
    Optional<SupportChatSessionEntity> findBySessionId(String sessionId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SupportChatSessionEntity s where s.sessionId = :sessionId")
    Optional<SupportChatSessionEntity> findBySessionIdForUpdate(@Param("sessionId") String sessionId);
    Optional<SupportChatSessionEntity> findByCustomerIdAndClientIdempotencyKey(Long customerId, String key);
    long countByCustomerIdAndStatusIn(Long customerId, Collection<ChatSessionStatus> statuses);
    long countByStatusIn(Collection<ChatSessionStatus> statuses);
    long countByQueueIdIgnoreCaseAndStatusIn(String queueId, Collection<ChatSessionStatus> statuses);
    List<SupportChatSessionEntity> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId, Pageable pageable);
    List<SupportChatSessionEntity> findByAssignedAgentIdAndStatusInOrderByLastActivityAtDesc(Long agentId, Collection<ChatSessionStatus> statuses, Pageable pageable);
    List<SupportChatSessionEntity> findByStatusInOrderByCreatedAtAscIdAsc(Collection<ChatSessionStatus> statuses, Pageable pageable);
    List<SupportChatSessionEntity> findByQueueIdIgnoreCaseAndStatusInOrderByCreatedAtAscIdAsc(String queueId, Collection<ChatSessionStatus> statuses, Pageable pageable);
}
