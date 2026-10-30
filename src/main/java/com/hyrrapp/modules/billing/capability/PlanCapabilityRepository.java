package com.hyrrapp.modules.billing.capability;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanCapabilityRepository extends JpaRepository<PlanCapabilityEntity, Long> {

    List<PlanCapabilityEntity> findByPlanVersionId(Long planVersionId);

    List<PlanCapabilityEntity> findByPlanVersionIdAndStatus(Long planVersionId, PlanCapabilityStatus status);

    Optional<PlanCapabilityEntity> findByPlanVersionIdAndFeatureCode(Long planVersionId, String featureCode);

    List<PlanCapabilityEntity> findByPlanIdAndPlanVersionIdIsNull(Long planId);

    Optional<PlanCapabilityEntity> findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(Long planId, String featureCode);

    List<PlanCapabilityEntity> findByPlanId(Long planId);

    void deleteByPlanIdAndPlanVersionIdIsNullAndFeatureCode(Long planId, String featureCode);

    List<PlanCapabilityEntity> findByFeatureCode(String featureCode);
}
