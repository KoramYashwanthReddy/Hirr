package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudRuleActivationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudRuleActivationRepository extends JpaRepository<FraudRuleActivationEntity, Long> {

    List<FraudRuleActivationEntity> findByRuleDefinitionIdOrderByActivatedAtDesc(Long ruleId);
}

