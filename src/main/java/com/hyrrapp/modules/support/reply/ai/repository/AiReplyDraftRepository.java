package com.hyrrapp.modules.support.reply.ai.repository;

import com.hyrrapp.modules.support.reply.ai.entity.AiReplyDraftEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiReplyDraftRepository extends JpaRepository<AiReplyDraftEntity, Long> {
    Optional<AiReplyDraftEntity> findByDraftId(String draftId);
    List<AiReplyDraftEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    long countByStatus(String status);
}

