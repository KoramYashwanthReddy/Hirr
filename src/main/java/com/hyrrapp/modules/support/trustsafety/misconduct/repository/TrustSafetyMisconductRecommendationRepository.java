package com.hyrrapp.modules.support.trustsafety.misconduct.repository;

import com.hyrrapp.modules.support.trustsafety.misconduct.entity.TrustSafetyMisconductRecommendationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyMisconductRecommendationRepository extends JpaRepository<TrustSafetyMisconductRecommendationEntity, Long> {

    List<TrustSafetyMisconductRecommendationEntity> findByReportIdOrderByCreatedAtDesc(Long reportId);

    List<TrustSafetyMisconductRecommendationEntity> findByReportReferenceOrderByCreatedAtDesc(String reportReference);

    List<TrustSafetyMisconductRecommendationEntity> findByStatus(String status);
}

