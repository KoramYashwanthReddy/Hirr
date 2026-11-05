package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlanEntity, Long> {
    Optional<SubscriptionPlanEntity> findByCode(String code);
    Optional<SubscriptionPlanEntity> findByCodeIgnoreCase(String code);
    Optional<SubscriptionPlanEntity> findByNameIgnoreCase(String name);
    List<SubscriptionPlanEntity> findByAudience(PlanAudience audience);
    List<SubscriptionPlanEntity> findByStatus(PlanStatus status);
    List<SubscriptionPlanEntity> findByAudienceAndStatus(PlanAudience audience, PlanStatus status);
    long countByStatus(PlanStatus status);
}
