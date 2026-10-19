package com.hyrrapp.modules.billing.entitlement;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EntitlementEvaluationAuditRepository extends JpaRepository<EntitlementEvaluationAuditEntity, Long> {

    List<EntitlementEvaluationAuditEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId);

    Page<EntitlementEvaluationAuditEntity> findByBillingAccountIdOrderByCreatedAtDesc(Long billingAccountId, Pageable pageable);

    List<EntitlementEvaluationAuditEntity> findByFeatureCodeOrderByCreatedAtDesc(String featureCode);
}
