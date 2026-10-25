package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.RecommendationImpression;
import com.hyrrapp.recommendation.enums.RecommendationCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecommendationImpressionRepository extends JpaRepository<RecommendationImpression, Long> {

    Optional<RecommendationImpression> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Page<RecommendationImpression> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserIdAndCategoryAndTargetId(Long userId, RecommendationCategory category, Long targetId);
}
