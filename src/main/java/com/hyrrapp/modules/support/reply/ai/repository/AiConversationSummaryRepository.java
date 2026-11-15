package com.hyrrapp.modules.support.reply.ai.repository;

import com.hyrrapp.modules.support.reply.ai.entity.AiConversationSummaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AiConversationSummaryRepository extends JpaRepository<AiConversationSummaryEntity, Long> {
    Optional<AiConversationSummaryEntity> findBySummaryId(String summaryId);
    Optional<AiConversationSummaryEntity> findTopByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
}

