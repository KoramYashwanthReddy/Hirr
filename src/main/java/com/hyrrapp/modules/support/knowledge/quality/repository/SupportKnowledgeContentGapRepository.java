package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeContentGapEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SupportKnowledgeContentGapRepository extends JpaRepository<SupportKnowledgeContentGapEntity, Long> {

    Optional<SupportKnowledgeContentGapEntity> findByGapId(String gapId);

    Optional<SupportKnowledgeContentGapEntity> findByGroupingKey(String groupingKey);

    long countByStatus(String status);

    @Query("SELECT g FROM SupportKnowledgeContentGapEntity g WHERE " +
            "(:category IS NULL OR g.gapCategory = :category) AND " +
            "(:status IS NULL OR g.status = :status) AND " +
            "(:priority IS NULL OR g.priority = :priority) AND " +
            "(:query IS NULL OR LOWER(g.topicTitle) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(g.evidenceSummary) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportKnowledgeContentGapEntity> searchGaps(
            @Param("category") String category,
            @Param("status") String status,
            @Param("priority") String priority,
            @Param("query") String query,
            Pageable pageable
    );
}

