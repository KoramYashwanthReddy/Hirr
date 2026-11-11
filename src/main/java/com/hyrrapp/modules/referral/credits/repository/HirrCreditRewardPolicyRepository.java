package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRewardPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditRewardPolicyRepository extends JpaRepository<HirrCreditRewardPolicyEntity, Long> {

    Optional<HirrCreditRewardPolicyEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<HirrCreditRewardPolicyEntity> findByPolicyReference(String policyReference);

    Optional<HirrCreditRewardPolicyEntity> findFirstByCompanyIdAndPolicyCodeOrderByPolicyVersionDesc(
            Long companyId, String policyCode
    );

    List<HirrCreditRewardPolicyEntity> findByCompanyIdAndStatusOrderByPolicyVersionDesc(
            Long companyId, CreditPolicyStatus status
    );

    List<HirrCreditRewardPolicyEntity> findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(
            Long companyId, Long campaignId, CreditPolicyStatus status
    );
}

