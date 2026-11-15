package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.ProactiveRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProactiveRuleRepository extends JpaRepository<ProactiveRuleEntity, Long> {

    Optional<ProactiveRuleEntity> findByRuleId(String ruleId);

    Optional<ProactiveRuleEntity> findByRuleKey(String ruleKey);

    List<ProactiveRuleEntity> findByEnabledTrue();

    List<ProactiveRuleEntity> findByApplicableSegmentAndEnabledTrue(String applicableSegment);
}

