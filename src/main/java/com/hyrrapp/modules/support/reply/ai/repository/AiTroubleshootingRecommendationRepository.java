package com.hyrrapp.modules.support.reply.ai.repository;

import com.hyrrapp.modules.support.reply.ai.entity.AiTroubleshootingRecommendationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiTroubleshootingRecommendationRepository extends JpaRepository<AiTroubleshootingRecommendationEntity, Long> {
    Optional<AiTroubleshootingRecommendationEntity> findByRecommendationId(String recommendationId);
    List<AiTroubleshootingRecommendationEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    long countByDecisionStatus(String decisionStatus);
}

