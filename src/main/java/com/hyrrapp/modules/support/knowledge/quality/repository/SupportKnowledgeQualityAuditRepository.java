package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeQualityAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeQualityAuditRepository extends JpaRepository<SupportKnowledgeQualityAuditEntity, Long> {

    Optional<SupportKnowledgeQualityAuditEntity> findByAuditId(String auditId);

    List<SupportKnowledgeQualityAuditEntity> findByArticleIdOrderByCompletedAtDesc(String articleId);

    Optional<SupportKnowledgeQualityAuditEntity> findTopByArticleIdAndAuditStatusOrderByCompletedAtDesc(String articleId, String auditStatus);

    long countByAuditStatus(String auditStatus);

    @Query("SELECT a FROM SupportKnowledgeQualityAuditEntity a WHERE " +
            "(:articleId IS NULL OR a.articleId = :articleId) AND " +
            "(:auditStatus IS NULL OR a.auditStatus = :auditStatus) AND " +
            "(:auditorId IS NULL OR a.auditorId = :auditorId)")
    Page<SupportKnowledgeQualityAuditEntity> searchAudits(
            @Param("articleId") String articleId,
            @Param("auditStatus") String auditStatus,
            @Param("auditorId") String auditorId,
            Pageable pageable
    );
}

