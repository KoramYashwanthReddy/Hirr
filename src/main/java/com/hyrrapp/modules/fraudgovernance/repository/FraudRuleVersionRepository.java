package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudRuleVersionEntity;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudRuleVersionRepository extends JpaRepository<FraudRuleVersionEntity, Long> {

    Optional<FraudRuleVersionEntity> findByRuleDefinitionIdAndVersionNumber(Long ruleId, Integer versionNumber);

    List<FraudRuleVersionEntity> findByRuleDefinitionIdOrderByVersionNumberDesc(Long ruleId);

    @Query("SELECT MAX(v.versionNumber) FROM FraudRuleVersionEntity v WHERE v.ruleDefinition.id = :ruleId")
    Integer findMaxVersionNumberByRuleId(@Param("ruleId") Long ruleId);

    List<FraudRuleVersionEntity> findByRuleDefinitionIdAndStatus(Long ruleId, RuleStatus status);

    long countByStatus(RuleStatus status);
}

