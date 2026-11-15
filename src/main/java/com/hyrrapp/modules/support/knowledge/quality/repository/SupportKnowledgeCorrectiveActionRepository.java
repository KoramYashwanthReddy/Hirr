package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeCorrectiveActionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeCorrectiveActionRepository extends JpaRepository<SupportKnowledgeCorrectiveActionEntity, Long> {

    Optional<SupportKnowledgeCorrectiveActionEntity> findByActionId(String actionId);

    List<SupportKnowledgeCorrectiveActionEntity> findByArticleId(String articleId);

    List<SupportKnowledgeCorrectiveActionEntity> findBySourceTypeAndSourceId(String sourceType, String sourceId);

    long countByStatus(String status);

    @Query("SELECT a FROM SupportKnowledgeCorrectiveActionEntity a WHERE " +
            "(:articleId IS NULL OR a.articleId = :articleId) AND " +
            "(:status IS NULL OR a.status = :status) AND " +
            "(:priority IS NULL OR a.priority = :priority) AND " +
            "(:assignedOwner IS NULL OR a.assignedOwner = :assignedOwner) AND " +
            "(:query IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(a.description) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportKnowledgeCorrectiveActionEntity> searchActions(
            @Param("articleId") String articleId,
            @Param("status") String status,
            @Param("priority") String priority,
            @Param("assignedOwner") String assignedOwner,
            @Param("query") String query,
            Pageable pageable
    );
}

