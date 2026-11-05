package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.SubscriptionLifecycleHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionLifecycleHistoryRepository extends JpaRepository<SubscriptionLifecycleHistory, Long> {

    List<SubscriptionLifecycleHistory> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<SubscriptionLifecycleHistory> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);
}

