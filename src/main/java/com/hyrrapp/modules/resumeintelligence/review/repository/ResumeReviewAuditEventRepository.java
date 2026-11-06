package com.hyrrapp.modules.resumeintelligence.review.repository;

import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeReviewAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResumeReviewAuditEventRepository extends JpaRepository<ResumeReviewAuditEventEntity, Long> {

    List<ResumeReviewAuditEventEntity> findByStagingIdOrderByCreatedAtDesc(Long stagingId);

    List<ResumeReviewAuditEventEntity> findByResumeVersionIdOrderByCreatedAtDesc(Long resumeVersionId);
}

