package com.hyrrapp.modules.recommendation.governance.repository;

import com.hyrrapp.modules.recommendation.governance.entity.RecommendationGovernanceFindingEntity;
import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import com.hyrrapp.modules.recommendation.governance.enums.FindingSeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecommendationGovernanceFindingRepository extends JpaRepository<RecommendationGovernanceFindingEntity, Long> {

    Optional<RecommendationGovernanceFindingEntity> findByFindingId(String findingId);

    Page<RecommendationGovernanceFindingEntity> findByReviewStatus(FindingReviewStatus reviewStatus, Pageable pageable);

    Page<RecommendationGovernanceFindingEntity> findBySeverity(FindingSeverity severity, Pageable pageable);

    Page<RecommendationGovernanceFindingEntity> findByReviewStatusAndSeverity(
            FindingReviewStatus reviewStatus,
            FindingSeverity severity,
            Pageable pageable
    );

    Page<RecommendationGovernanceFindingEntity> findByCompanyId(Long companyId, Pageable pageable);
}

