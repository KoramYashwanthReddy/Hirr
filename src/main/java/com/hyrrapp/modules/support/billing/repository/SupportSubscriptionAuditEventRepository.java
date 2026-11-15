package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportSubscriptionAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportSubscriptionAuditEventRepository extends JpaRepository<SupportSubscriptionAuditEventEntity, Long> {
    List<SupportSubscriptionAuditEventEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);
    List<SupportSubscriptionAuditEventEntity> findByPlanChangeRequestIdOrderByCreatedAtDesc(Long planChangeRequestId);
    List<SupportSubscriptionAuditEventEntity> findByReconciliationIdOrderByCreatedAtDesc(Long reconciliationId);
}
