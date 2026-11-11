package com.hyrrapp.modules.referral.policy.repository;

import com.hyrrapp.modules.referral.policy.entity.BountyTierDefinitionEntity;
import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BountyTierDefinitionRepository extends JpaRepository<BountyTierDefinitionEntity, Long> {

    List<BountyTierDefinitionEntity> findByPolicyIdOrderByTierOrderAsc(Long policyId);

    List<BountyTierDefinitionEntity> findByPolicyVersionIdOrderByTierOrderAsc(Long policyVersionId);

    Optional<BountyTierDefinitionEntity> findByPolicyIdAndRewardMilestone(Long policyId, RewardMilestone milestone);

    Optional<BountyTierDefinitionEntity> findByPolicyVersionIdAndRewardMilestone(Long policyVersionId, RewardMilestone milestone);
}

