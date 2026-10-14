package com.hyrrapp.modules.integration.alerts.repository;

import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertConditionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationAlertRuleRepository extends JpaRepository<IntegrationAlertRule, Long> {

    List<IntegrationAlertRule> findByEnabledTrue();

    @Query("SELECT r FROM IntegrationAlertRule r WHERE r.userId = :userId OR r.userId IS NULL")
    List<IntegrationAlertRule> findAccessibleRules(@Param("userId") Long userId);

    Optional<IntegrationAlertRule> findByIdAndUserId(Long id, Long userId);

    List<IntegrationAlertRule> findByConditionTypeAndEnabledTrue(AlertConditionType conditionType);

    boolean existsByRuleNameAndUserId(String ruleName, Long userId);
}
