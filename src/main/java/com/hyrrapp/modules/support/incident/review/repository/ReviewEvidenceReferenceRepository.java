package com.hyrrapp.modules.support.incident.review.repository;

import com.hyrrapp.modules.support.incident.review.entity.ReviewEvidenceReferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewEvidenceReferenceRepository extends JpaRepository<ReviewEvidenceReferenceEntity, Long> {

    Optional<ReviewEvidenceReferenceEntity> findByEvidenceReference(String evidenceReference);

    List<ReviewEvidenceReferenceEntity> findByReviewId(Long reviewId);

    List<ReviewEvidenceReferenceEntity> findByReviewIdOrderByCreatedAtAsc(Long reviewId);

    List<ReviewEvidenceReferenceEntity> findByFindingId(Long findingId);
}
