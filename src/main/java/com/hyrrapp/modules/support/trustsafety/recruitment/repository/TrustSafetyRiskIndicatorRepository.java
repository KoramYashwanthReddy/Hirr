package com.hyrrapp.modules.support.trustsafety.recruitment.repository;

import com.hyrrapp.modules.support.trustsafety.recruitment.entity.TrustSafetyRiskIndicatorEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyRiskIndicatorRepository extends JpaRepository<TrustSafetyRiskIndicatorEntity, Long> {

    List<TrustSafetyRiskIndicatorEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyRiskIndicatorEntity> findByInvestigationReference(String investigationReference);

    Page<TrustSafetyRiskIndicatorEntity> findByReviewStatus(String reviewStatus, Pageable pageable);

    long countByInvestigationId(Long investigationId);

    long countByInvestigationIdAndReviewStatus(Long investigationId, String reviewStatus);

    long countByReviewStatus(String reviewStatus);
}

