package com.hyrrapp.modules.support.trustsafety.recruitment.repository;

import com.hyrrapp.modules.support.trustsafety.recruitment.entity.ProtectiveActionRecommendationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProtectiveActionRecommendationRepository extends JpaRepository<ProtectiveActionRecommendationEntity, Long> {

    List<ProtectiveActionRecommendationEntity> findByInvestigationId(Long investigationId);

    List<ProtectiveActionRecommendationEntity> findByInvestigationReference(String investigationReference);

    Page<ProtectiveActionRecommendationEntity> findByStatus(String status, Pageable pageable);

    long countByInvestigationId(Long investigationId);

    long countByStatus(String status);
}

