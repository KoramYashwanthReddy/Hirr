package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationRuleVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationRuleVersionRepository extends JpaRepository<AutomationRuleVersionEntity, Long> {

    Optional<AutomationRuleVersionEntity> findByVersionId(String versionId);

    Optional<AutomationRuleVersionEntity> findByRule_RuleIdAndVersionNumber(String ruleId, int versionNumber);

    List<AutomationRuleVersionEntity> findByRule_RuleIdOrderByVersionNumberDesc(String ruleId);
}

