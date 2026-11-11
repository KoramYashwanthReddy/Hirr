package com.hyrrapp.modules.referral.distribution.repository;

import com.hyrrapp.modules.referral.distribution.entity.CommissionPolicyEntity;
import com.hyrrapp.modules.referral.distribution.enums.CommissionPolicyStatus;
import com.hyrrapp.modules.referral.distribution.enums.PolicyScope;
import com.hyrrapp.modules.referral.distribution.enums.PolicyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommissionPolicyRepository extends JpaRepository<CommissionPolicyEntity, Long> {

    Optional<CommissionPolicyEntity> findByPolicyCode(String policyCode);

    Page<CommissionPolicyEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<CommissionPolicyEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    Page<CommissionPolicyEntity> findByScope(PolicyScope scope, Pageable pageable);

    List<CommissionPolicyEntity> findByScopeAndPolicyTypeAndStatus(PolicyScope scope, PolicyType policyType, CommissionPolicyStatus status);

    List<CommissionPolicyEntity> findByCompanyIdAndPolicyTypeAndStatus(Long companyId, PolicyType policyType, CommissionPolicyStatus status);

    List<CommissionPolicyEntity> findByCompanyIdAndCampaignIdAndPolicyTypeAndStatus(Long companyId, Long campaignId, PolicyType policyType, CommissionPolicyStatus status);

    Optional<CommissionPolicyEntity> findFirstByScopeAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
            PolicyScope scope, PolicyType policyType, CommissionPolicyStatus status);

    Optional<CommissionPolicyEntity> findFirstByCompanyIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
            Long companyId, PolicyType policyType, CommissionPolicyStatus status);

    Optional<CommissionPolicyEntity> findFirstByCompanyIdAndCampaignIdAndPolicyTypeAndStatusOrderByUpdatedAtDesc(
            Long companyId, Long campaignId, PolicyType policyType, CommissionPolicyStatus status);

    boolean existsByCompanyIdAndPolicyName(Long companyId, String policyName);

    boolean existsByScopeAndPolicyName(PolicyScope scope, String policyName);
}

