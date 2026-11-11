package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralBountyRuleVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralBountyRuleVersionRepository extends JpaRepository<ReferralBountyRuleVersionEntity, Long> {

    List<ReferralBountyRuleVersionEntity> findByRuleIdOrderByRuleVersionDesc(Long ruleId);

    Optional<ReferralBountyRuleVersionEntity> findByRuleIdAndRuleVersion(Long ruleId, Integer ruleVersion);
}

