package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.SupportAlertRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAlertRuleRepository extends JpaRepository<SupportAlertRuleEntity, Long> {

    Optional<SupportAlertRuleEntity> findByRuleId(String ruleId);

    List<SupportAlertRuleEntity> findByEnabledTrue();

    List<SupportAlertRuleEntity> findByServiceId(String serviceId);
}

