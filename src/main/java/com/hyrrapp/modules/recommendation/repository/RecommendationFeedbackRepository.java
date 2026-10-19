package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.RecommendationFeedback;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, Long> {

    Optional<RecommendationFeedback> findByUserIdAndCategoryAndTargetId(
            Long userId,
            RecommendationCategory category,
            Long targetId
    );

    Page<RecommendationFeedback> findByUserId(Long userId, Pageable pageable);

    Page<RecommendationFeedback> findByUserIdAndCategory(
            Long userId,
            RecommendationCategory category,
            Pageable pageable
    );

    Page<RecommendationFeedback> findByUserIdAndFeedbackType(
            Long userId,
            FeedbackType feedbackType,
            Pageable pageable
    );

    List<RecommendationFeedback> findByUserIdAndCategoryAndFeedbackType(
            Long userId,
            RecommendationCategory category,
            FeedbackType feedbackType
    );

    boolean existsByUserIdAndCategoryAndTargetIdAndFeedbackType(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            FeedbackType feedbackType
    );

    long countByUserId(Long userId);

    long countByTargetIdAndCategoryAndFeedbackType(
            Long targetId,
            RecommendationCategory category,
            FeedbackType feedbackType
    );

    @Modifying
    @Query("DELETE FROM RecommendationFeedback f WHERE f.userId = :userId AND f.category = :category AND f.targetId = :targetId")
    void deleteByUserIdAndCategoryAndTargetId(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("targetId") Long targetId
    );

    @Query("SELECT f.targetId FROM RecommendationFeedback f WHERE f.userId = :userId AND f.category = :category AND f.feedbackType = :feedbackType")
    List<Long> findTargetIdsByUserIdAndCategoryAndFeedbackType(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("feedbackType") FeedbackType feedbackType
    );

    Optional<RecommendationFeedback> findByUserIdAndCategoryAndTargetIdAndActiveTrue(
            Long userId,
            RecommendationCategory category,
            Long targetId
    );

    Page<RecommendationFeedback> findByUserIdAndActive(
            Long userId,
            boolean active,
            Pageable pageable
    );

    Page<RecommendationFeedback> findByUserIdAndCategoryAndActive(
            Long userId,
            RecommendationCategory category,
            boolean active,
            Pageable pageable
    );

    long countByUserIdAndActiveTrue(Long userId);

    @Query("SELECT f.targetId FROM RecommendationFeedback f " +
           "WHERE f.userId = :userId AND f.category = :category AND f.active = true " +
           "AND f.feedbackType IN :suppressTypes " +
           "AND (f.expiresAt IS NULL OR f.expiresAt > :now)")
    List<Long> findActiveSuppressedTargetIds(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("suppressTypes") java.util.Collection<FeedbackType> suppressTypes,
            @Param("now") java.time.LocalDateTime now
    );

    @Query("SELECT COUNT(f) > 0 FROM RecommendationFeedback f " +
           "WHERE f.userId = :userId AND f.category = :category AND f.targetId = :targetId " +
           "AND f.active = true AND f.feedbackType IN :suppressTypes " +
           "AND (f.expiresAt IS NULL OR f.expiresAt > :now)")
    boolean isTargetSuppressed(
            @Param("userId") Long userId,
            @Param("category") RecommendationCategory category,
            @Param("targetId") Long targetId,
            @Param("suppressTypes") java.util.Collection<FeedbackType> suppressTypes,
            @Param("now") java.time.LocalDateTime now
    );

    long countByFeedbackTypeInAndCreatedAtBetween(java.util.Collection<FeedbackType> types, java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByCategoryAndFeedbackTypeInAndCreatedAtBetween(RecommendationCategory category, java.util.Collection<FeedbackType> types, java.time.LocalDateTime start, java.time.LocalDateTime end);
}
