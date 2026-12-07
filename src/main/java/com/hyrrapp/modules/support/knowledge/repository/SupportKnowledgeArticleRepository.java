package com.hyrrapp.modules.support.knowledge.repository;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeArticleRepository extends JpaRepository<SupportKnowledgeArticleEntity, Long> {

    Optional<SupportKnowledgeArticleEntity> findByArticleId(String articleId);

    Optional<SupportKnowledgeArticleEntity> findBySlug(String slug);

    boolean existsByArticleId(String articleId);

    boolean existsBySlug(String slug);

    List<SupportKnowledgeArticleEntity> findByLifecycleState(String lifecycleState);

    List<SupportKnowledgeArticleEntity> findByVisibilityScope(String visibilityScope);

    long countByLifecycleState(String lifecycleState);

    @Query("SELECT a FROM SupportKnowledgeArticleEntity a WHERE " +
           "(cast(:lifecycleState as string) IS NULL OR a.lifecycleState = cast(:lifecycleState as string)) AND " +
           "(cast(:visibilityScope as string) IS NULL OR a.visibilityScope = cast(:visibilityScope as string)) AND " +
           "(cast(:articleType as string) IS NULL OR a.articleType = cast(:articleType as string)) AND " +
           "(cast(:query as string) IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', cast(:query as string), '%')) OR LOWER(a.summary) LIKE LOWER(CONCAT('%', cast(:query as string), '%')))")
    Page<SupportKnowledgeArticleEntity> searchArticles(
            @Param("query") String query,
            @Param("lifecycleState") String lifecycleState,
            @Param("visibilityScope") String visibilityScope,
            @Param("articleType") String articleType,
            Pageable pageable);

    @Query("SELECT a FROM SupportKnowledgeArticleEntity a WHERE " +
           "a.lifecycleState = 'PUBLISHED' AND " +
           "a.visibilityScope IN :allowedVisibilities AND " +
           "(cast(:query as string) IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', cast(:query as string), '%')) OR LOWER(a.summary) LIKE LOWER(CONCAT('%', cast(:query as string), '%')))")
    Page<SupportKnowledgeArticleEntity> searchPublishedForReader(
            @Param("query") String query,
            @Param("allowedVisibilities") Collection<String> allowedVisibilities,
            Pageable pageable);

    @Query("SELECT a FROM SupportKnowledgeArticleEntity a WHERE " +
           "a.lifecycleState = 'PUBLISHED' AND " +
           "a.visibilityScope IN :allowedVisibilities AND " +
           "(cast(:categoryId as string) IS NULL OR a.primaryCategory = cast(:categoryId as string)) AND " +
           "(cast(:query as string) IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', cast(:query as string), '%')) OR LOWER(a.summary) LIKE LOWER(CONCAT('%', cast(:query as string), '%')))")
    Page<SupportKnowledgeArticleEntity> searchPublishedForReaderWithCategory(
            @Param("query") String query,
            @Param("categoryId") String categoryId,
            @Param("allowedVisibilities") Collection<String> allowedVisibilities,
            Pageable pageable);
}

