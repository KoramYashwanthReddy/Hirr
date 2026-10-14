package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.EventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationRuleRepository extends JpaRepository<AutomationRule, Long> {

    List<AutomationRule> findByEventTypeAndEnabledTrueOrderByPriorityAsc(EventType eventType);

    List<AutomationRule> findAllByOrderByPriorityAscIdAsc();

    List<AutomationRule> findByOwnerUserIdOrderByPriorityAscIdAsc(Long ownerUserId);

    Optional<AutomationRule> findByIdAndOwnerUserId(Long id, Long ownerUserId);
}
