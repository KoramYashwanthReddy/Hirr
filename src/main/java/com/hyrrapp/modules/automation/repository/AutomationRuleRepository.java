package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.EventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AutomationRuleRepository extends JpaRepository<AutomationRule, Long> {

    List<AutomationRule> findByEventTypeAndEnabledTrueOrderByPriorityAsc(EventType eventType);

    List<AutomationRule> findAllByOrderByPriorityAscIdAsc();
}
