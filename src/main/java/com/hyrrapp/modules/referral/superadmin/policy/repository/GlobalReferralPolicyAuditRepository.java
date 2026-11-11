package com.hyrrapp.modules.referral.superadmin.policy.repository;

import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GlobalReferralPolicyAuditRepository extends JpaRepository<GlobalReferralPolicyAuditEntity, Long> {

    List<GlobalReferralPolicyAuditEntity> findByPolicyKeyOrderByCreatedAtDesc(String policyKey);

    Page<GlobalReferralPolicyAuditEntity> findByPolicyKeyOrderByCreatedAtDesc(String policyKey, Pageable pageable);

    List<GlobalReferralPolicyAuditEntity> findByPolicyKeyAndVersionNumberOrderByCreatedAtDesc(
            String policyKey, Integer versionNumber);
}

