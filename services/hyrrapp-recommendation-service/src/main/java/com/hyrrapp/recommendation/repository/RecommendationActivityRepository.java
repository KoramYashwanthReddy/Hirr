package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.RecommendationActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecommendationActivityRepository extends JpaRepository<RecommendationActivity, Long> {

    Optional<RecommendationActivity> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    Page<RecommendationActivity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
