package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewAuditLogRepository extends JpaRepository<ReviewAuditLogEntity, Long> {

    List<ReviewAuditLogEntity> findByReviewIdOrderByCreatedAtDesc(Long reviewId);

    List<ReviewAuditLogEntity> findByReviewReferenceOrderByCreatedAtDesc(String reviewReference);

    List<ReviewAuditLogEntity> findByActionIdOrderByCreatedAtDesc(Long actionId);
}

