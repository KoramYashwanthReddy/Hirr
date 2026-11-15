package com.hyrrapp.modules.support.triage.repository;

import com.hyrrapp.modules.support.triage.entity.TicketRoutingRecommendationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRoutingRecommendationRepository extends JpaRepository<TicketRoutingRecommendationEntity, Long> {
    List<TicketRoutingRecommendationEntity> findByTicketReferenceOrderByRoutingScoreDesc(String ticketReference);
    List<TicketRoutingRecommendationEntity> findByTicketIdOrderByRoutingScoreDesc(Long ticketId);
    Optional<TicketRoutingRecommendationEntity> findTopByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    Page<TicketRoutingRecommendationEntity> findByStatus(String status, Pageable pageable);
    long countByStatus(String status);
}

