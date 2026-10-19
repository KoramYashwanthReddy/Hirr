package com.hyrrapp.modules.billing.capability;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BillingFeatureAuditEventRepository extends JpaRepository<BillingFeatureAuditEventEntity, Long> {

    List<BillingFeatureAuditEventEntity> findByFeatureKeyOrderByCreatedAtDesc(String featureKey);

    Page<BillingFeatureAuditEventEntity> findByFeatureKeyOrderByCreatedAtDesc(String featureKey, Pageable pageable);

    List<BillingFeatureAuditEventEntity> findAllByOrderByCreatedAtDesc();

    Page<BillingFeatureAuditEventEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
