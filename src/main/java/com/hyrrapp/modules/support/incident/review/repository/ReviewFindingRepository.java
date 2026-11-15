package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewFindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewFindingRepository extends JpaRepository<ReviewFindingEntity, Long> {

    Optional<ReviewFindingEntity> findByFindingReference(String findingReference);

    List<ReviewFindingEntity> findByReviewId(Long reviewId);

    List<ReviewFindingEntity> findByReviewIdOrderBySequenceOrderAsc(Long reviewId);

    List<ReviewFindingEntity> findByReviewIdAndFindingType(Long reviewId, String findingType);

    List<ReviewFindingEntity> findByReviewIdAndCategory(Long reviewId, String category);

    long countByReviewId(Long reviewId);

    long countByFindingType(String findingType);

    @Query("SELECT f.category, COUNT(f) FROM ReviewFindingEntity f GROUP BY f.category")
    List<Object[]> countFindingsByCategoryGrouped();
}
