package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotRecommendationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotRecommendationRepository extends JpaRepository<CopilotRecommendationEntity, Long> {
    Optional<CopilotRecommendationEntity> findByRecommendationId(String recommendationId);
    List<CopilotRecommendationEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotRecommendationEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

