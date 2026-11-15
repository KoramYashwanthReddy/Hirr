package com.hyrrapp.modules.support.knowledge.quality.repository;

import com.hyrrapp.modules.support.knowledge.quality.entity.SupportKnowledgeArticleFeedbackEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeArticleFeedbackRepository extends JpaRepository<SupportKnowledgeArticleFeedbackEntity, Long> {

    Optional<SupportKnowledgeArticleFeedbackEntity> findByFeedbackId(String feedbackId);

    Optional<SupportKnowledgeArticleFeedbackEntity> findByArticleIdAndUserId(String articleId, Long userId);

    List<SupportKnowledgeArticleFeedbackEntity> findByArticleId(String articleId);

    long countByArticleId(String articleId);

    long countByArticleIdAndIsHelpfulTrue(String articleId);

    long countByArticleIdAndIsHelpfulFalse(String articleId);

    long countByReviewStatus(String reviewStatus);

    @Query("SELECT f FROM SupportKnowledgeArticleFeedbackEntity f WHERE " +
            "(:articleId IS NULL OR f.articleId = :articleId) AND " +
            "(:reviewStatus IS NULL OR f.reviewStatus = :reviewStatus) AND " +
            "(:category IS NULL OR f.feedbackCategory = :category) AND " +
            "(:isHelpful IS NULL OR f.isHelpful = :isHelpful) AND " +
            "(:fromTime IS NULL OR f.createdAt >= :fromTime)")
    Page<SupportKnowledgeArticleFeedbackEntity> searchFeedback(
            @Param("articleId") String articleId,
            @Param("reviewStatus") String reviewStatus,
            @Param("category") String category,
            @Param("isHelpful") Boolean isHelpful,
            @Param("fromTime") LocalDateTime fromTime,
            Pageable pageable
    );

    @Query("SELECT f.feedbackCategory, COUNT(f) FROM SupportKnowledgeArticleFeedbackEntity f " +
            "WHERE f.articleId = :articleId GROUP BY f.feedbackCategory")
    List<Object[]> countFeedbackByCategoryForArticle(@Param("articleId") String articleId);
}

