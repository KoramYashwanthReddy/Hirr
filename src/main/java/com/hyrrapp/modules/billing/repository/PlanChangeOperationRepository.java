package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.PlanChangeOperationEntity;
import com.hyrrapp.modules.billing.entity.PlanChangeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanChangeOperationRepository extends JpaRepository<PlanChangeOperationEntity, Long> {

    Optional<PlanChangeOperationEntity> findByOperationKey(String operationKey);

    Optional<PlanChangeOperationEntity> findByIdempotencyKey(String idempotencyKey);

    List<PlanChangeOperationEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    Optional<PlanChangeOperationEntity> findFirstBySubscriptionIdAndStatus(Long subscriptionId, PlanChangeStatus status);

    List<PlanChangeOperationEntity> findBySubscriptionIdAndStatusIn(Long subscriptionId, List<PlanChangeStatus> statuses);

    List<PlanChangeOperationEntity> findByStatus(PlanChangeStatus status);
}
