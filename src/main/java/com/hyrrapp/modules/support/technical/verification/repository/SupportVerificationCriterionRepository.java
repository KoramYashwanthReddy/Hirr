package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportVerificationCriterionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportVerificationCriterionRepository extends JpaRepository<SupportVerificationCriterionEntity, Long> {

    Optional<SupportVerificationCriterionEntity> findByCriterionReference(String criterionReference);

    List<SupportVerificationCriterionEntity> findByPlanIdOrderByCriterionOrderAsc(Long planId);

    long countByPlanId(Long planId);

    long countByPlanIdAndIsMandatoryTrue(Long planId);

    long countByPlanIdAndIsMandatoryTrueAndStatus(Long planId, String status);

    long countByPlanIdAndStatus(Long planId, String status);
}

