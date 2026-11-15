package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeQualityFindingEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeQualityFindingRepository extends JpaRepository<SupportKnowledgeQualityFindingEntity, Long> {

    Optional<SupportKnowledgeQualityFindingEntity> findByFindingId(String findingId);

    List<SupportKnowledgeQualityFindingEntity> findByAuditId(String auditId);

    List<SupportKnowledgeQualityFindingEntity> findByArticleIdAndStatus(String articleId, String status);

    long countByStatus(String status);

    long countBySeverityAndStatus(String severity, String status);

    long countByArticleIdAndStatus(String articleId, String status);

    @Query("SELECT f FROM SupportKnowledgeQualityFindingEntity f WHERE " +
            "(:articleId IS NULL OR f.articleId = :articleId) AND " +
            "(:auditId IS NULL OR f.auditId = :auditId) AND " +
            "(:severity IS NULL OR f.severity = :severity) AND " +
            "(:status IS NULL OR f.status = :status)")
    Page<SupportKnowledgeQualityFindingEntity> searchFindings(
            @Param("articleId") String articleId,
            @Param("auditId") String auditId,
            @Param("severity") String severity,
            @Param("status") String status,
            Pageable pageable
    );
}

