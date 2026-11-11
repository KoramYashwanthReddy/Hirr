package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudRuleDefinitionEntity;
import com.hyrrapp.modules.fraudgovernance.model.RuleCategory;
import com.hyrrapp.modules.fraudgovernance.model.RuleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudRuleDefinitionRepository extends JpaRepository<FraudRuleDefinitionEntity, Long> {

    Optional<FraudRuleDefinitionEntity> findByRuleCode(String ruleCode);

    @Query("SELECT r FROM FraudRuleDefinitionEntity r WHERE " +
           "(:category IS NULL OR r.category = :category) AND " +
           "(:status IS NULL OR r.status = :status) " +
           "ORDER BY r.ruleCode ASC")
    Page<FraudRuleDefinitionEntity> findFiltered(
            @Param("category") RuleCategory category,
            @Param("status") RuleStatus status,
            Pageable pageable);

    List<FraudRuleDefinitionEntity> findByCategory(RuleCategory category);

    long countByStatus(RuleStatus status);
}

