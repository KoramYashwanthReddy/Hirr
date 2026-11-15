package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportVerificationPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportVerificationPlanRepository extends JpaRepository<SupportVerificationPlanEntity, Long> {

    Optional<SupportVerificationPlanEntity> findByPlanReference(String planReference);

    List<SupportVerificationPlanEntity> findByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    Optional<SupportVerificationPlanEntity> findFirstByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    long countByResolutionId(Long resolutionId);
}

