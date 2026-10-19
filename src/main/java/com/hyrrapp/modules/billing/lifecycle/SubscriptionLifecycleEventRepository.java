package com.hyrrapp.modules.billing.lifecycle;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionLifecycleEventRepository extends JpaRepository<SubscriptionLifecycleEventEntity, Long> {

    List<SubscriptionLifecycleEventEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    Page<SubscriptionLifecycleEventEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId, Pageable pageable);

    List<SubscriptionLifecycleEventEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    long countByEventType(LifecycleEventType eventType);
}
