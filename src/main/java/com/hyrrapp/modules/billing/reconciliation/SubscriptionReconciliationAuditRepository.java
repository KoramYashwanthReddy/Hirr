package com.hyrrapp.modules.billing.reconciliation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionReconciliationAuditRepository extends JpaRepository<SubscriptionReconciliationAuditEntity, Long> {

    List<SubscriptionReconciliationAuditEntity> findByCompanyIdOrderByReconciledAtDesc(Long companyId);

    List<SubscriptionReconciliationAuditEntity> findBySubscriptionIdOrderByReconciledAtDesc(Long subscriptionId);

    Page<SubscriptionReconciliationAuditEntity> findAllByOrderByReconciledAtDesc(Pageable pageable);
}

