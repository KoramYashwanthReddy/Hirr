package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewParticipantEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewParticipantRepository extends JpaRepository<ReviewParticipantEntity, Long> {

    List<ReviewParticipantEntity> findByReviewId(Long reviewId);

    List<ReviewParticipantEntity> findByReviewIdOrderByCreatedAtAsc(Long reviewId);

    List<ReviewParticipantEntity> findByReviewReference(String reviewReference);

    Optional<ReviewParticipantEntity> findByReviewIdAndUserId(Long reviewId, String userId);

    void deleteByReviewIdAndUserId(Long reviewId, String userId);
}
