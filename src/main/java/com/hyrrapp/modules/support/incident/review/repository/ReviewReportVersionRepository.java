package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewReportVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewReportVersionRepository extends JpaRepository<ReviewReportVersionEntity, Long> {

    List<ReviewReportVersionEntity> findByReviewIdOrderByVersionNumberDesc(Long reviewId);

    Optional<ReviewReportVersionEntity> findByReviewIdAndVersionNumber(Long reviewId, Integer versionNumber);

    Optional<ReviewReportVersionEntity> findFirstByReviewIdOrderByVersionNumberDesc(Long reviewId);

    Optional<ReviewReportVersionEntity> findTopByReviewIdOrderByVersionNumberDesc(Long reviewId);
}
