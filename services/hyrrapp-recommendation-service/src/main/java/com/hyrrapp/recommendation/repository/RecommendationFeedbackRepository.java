package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.recommendation.enums.FeedbackType;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, Long> {

    Optional<RecommendationFeedback> findByUserIdAndCategoryAndTargetId(Long userId, RecommendationCategory category, Long targetId);

    Page<RecommendationFeedback> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<RecommendationFeedback> findByUserIdAndCategoryOrderByCreatedAtDesc(Long userId, RecommendationCategory category, Pageable pageable);

    @Query("SELECT f.targetId FROM RecommendationFeedback f WHERE f.userId = :userId AND f.category = :category AND f.active = true AND f.feedbackType = :type")
    Set<Long> findTargetIdsByUserIdAndCategoryAndType(@Param("userId") Long userId, @Param("category") RecommendationCategory category, @Param("type") FeedbackType type);

    @Query("SELECT f.targetId FROM RecommendationFeedback f WHERE f.userId = :userId AND f.category = :category AND f.active = true AND (f.feedbackType = 'DISMISSED' OR f.feedbackType = 'NOT_INTERESTED')")
    Set<Long> findSuppressedTargetIds(@Param("userId") Long userId, @Param("category") RecommendationCategory category);

    void deleteByUserIdAndCategoryAndTargetId(Long userId, RecommendationCategory category, Long targetId);
}
