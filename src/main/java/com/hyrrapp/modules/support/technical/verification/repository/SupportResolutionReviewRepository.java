package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportResolutionReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportResolutionReviewRepository extends JpaRepository<SupportResolutionReviewEntity, Long> {

    Optional<SupportResolutionReviewEntity> findByReviewReference(String reviewReference);

    List<SupportResolutionReviewEntity> findByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    long countByResolutionId(Long resolutionId);
}

