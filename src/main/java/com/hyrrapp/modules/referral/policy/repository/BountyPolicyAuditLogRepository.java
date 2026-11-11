package com.hyrrapp.modules.referral.policy.repository;

import com.hyrrapp.modules.referral.policy.entity.BountyPolicyAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BountyPolicyAuditLogRepository extends JpaRepository<BountyPolicyAuditLogEntity, Long> {

    List<BountyPolicyAuditLogEntity> findByCompanyIdAndPolicyIdOrderByCreatedAtDesc(Long companyId, Long policyId);

    Page<BountyPolicyAuditLogEntity> findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(Long companyId, Long campaignId, Pageable pageable);
}

