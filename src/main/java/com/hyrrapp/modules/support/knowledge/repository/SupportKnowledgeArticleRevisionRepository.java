package com.hyrrapp.modules.support.knowledge.repository;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeArticleRevisionRepository extends JpaRepository<SupportKnowledgeArticleRevisionEntity, Long> {

    List<SupportKnowledgeArticleRevisionEntity> findByArticleIdOrderByRevisionNumberDesc(String articleId);

    Page<SupportKnowledgeArticleRevisionEntity> findByArticleIdOrderByRevisionNumberDesc(String articleId, Pageable pageable);

    Optional<SupportKnowledgeArticleRevisionEntity> findByRevisionId(String revisionId);

    Optional<SupportKnowledgeArticleRevisionEntity> findByArticleIdAndRevisionNumber(String articleId, int revisionNumber);

    Optional<SupportKnowledgeArticleRevisionEntity> findTopByArticleIdOrderByRevisionNumberDesc(String articleId);

    long countByArticleId(String articleId);
}
