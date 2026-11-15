package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewTimelineAnnotationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewTimelineAnnotationRepository extends JpaRepository<ReviewTimelineAnnotationEntity, Long> {

    List<ReviewTimelineAnnotationEntity> findByReviewIdOrderByEventTimestampAsc(Long reviewId);

    List<ReviewTimelineAnnotationEntity> findByReviewReferenceOrderByEventTimestampAsc(String reviewReference);
}

