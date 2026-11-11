package com.hyrrapp.modules.referral.policy.repository;

import com.hyrrapp.modules.referral.policy.entity.BountyPolicyEntity;
import com.hyrrapp.modules.referral.policy.enums.BountyPolicyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BountyPolicyRepository extends JpaRepository<BountyPolicyEntity, Long> {

    Optional<BountyPolicyEntity> findByPolicyCode(String policyCode);

    Optional<BountyPolicyEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<BountyPolicyEntity> findByIdAndCompanyIdAndCampaignId(Long id, Long companyId, Long campaignId);

    List<BountyPolicyEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Page<BountyPolicyEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    List<BountyPolicyEntity> findByCompanyIdAndCampaignIdAndStatus(Long companyId, Long campaignId, BountyPolicyStatus status);

    Optional<BountyPolicyEntity> findFirstByCompanyIdAndCampaignIdAndStatusOrderByUpdatedAtDesc(Long companyId, Long campaignId, BountyPolicyStatus status);

    boolean existsByCompanyIdAndCampaignIdAndName(Long companyId, Long campaignId, String name);
}

