package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SloAlertRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SloAlertRuleRepository extends JpaRepository<SloAlertRuleEntity, Long> {
    Optional<SloAlertRuleEntity> findByRuleId(String ruleId);
    List<SloAlertRuleEntity> findBySloId(String sloId);
    List<SloAlertRuleEntity> findByIsEnabledTrue();
    List<SloAlertRuleEntity> findBySeverity(String severity);
}

