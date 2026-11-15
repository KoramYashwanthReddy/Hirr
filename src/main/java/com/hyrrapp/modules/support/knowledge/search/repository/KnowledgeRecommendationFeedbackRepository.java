package com.hyrrapp.modules.support.knowledge.search.repository;

import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeRecommendationFeedbackEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KnowledgeRecommendationFeedbackRepository extends JpaRepository<KnowledgeRecommendationFeedbackEntity, Long> {
    Optional<KnowledgeRecommendationFeedbackEntity> findByFeedbackId(String feedbackId);
    List<KnowledgeRecommendationFeedbackEntity> findByArticleId(String articleId);
    Page<KnowledgeRecommendationFeedbackEntity> findByContextTypeOrderByCreatedAtDesc(String contextType, Pageable pageable);
    long countByFeedbackType(String feedbackType);
}

