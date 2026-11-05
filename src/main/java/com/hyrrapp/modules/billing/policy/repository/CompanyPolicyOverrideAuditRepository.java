package com.hyrrapp.modules.billing.policy.repository;

import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyPolicyOverrideAuditRepository extends JpaRepository<CompanyPolicyOverrideAuditEntity, Long> {

    List<CompanyPolicyOverrideAuditEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<CompanyPolicyOverrideAuditEntity> findByCompanyIdAndFeatureKeyOrderByCreatedAtDesc(Long companyId, String featureKey);
}

