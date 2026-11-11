package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralRiskRuleEntity;
import com.hyrrapp.modules.referral.model.RiskRuleCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralRiskRuleRepository extends JpaRepository<ReferralRiskRuleEntity, Long> {

    Optional<ReferralRiskRuleEntity> findByRuleCode(String ruleCode);

    List<ReferralRiskRuleEntity> findByEnabledTrueOrderByWeightDesc();

    List<ReferralRiskRuleEntity> findAllByOrderByCategoryAscWeightDesc();

    List<ReferralRiskRuleEntity> findByCategoryAndEnabledTrue(RiskRuleCategory category);
}

