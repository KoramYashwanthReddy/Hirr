package com.hyrrapp.modules.fraudring.repository;

import com.hyrrapp.modules.fraudring.entity.FraudRingDetectionRuleEntity;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudRingDetectionRuleRepository extends JpaRepository<FraudRingDetectionRuleEntity, Long> {

    Optional<FraudRingDetectionRuleEntity> findByRuleCode(String ruleCode);

    List<FraudRingDetectionRuleEntity> findByEnabledTrueOrderByWeightDesc();

    List<FraudRingDetectionRuleEntity> findByPatternCategory(FraudRingPatternCategory category);
}

