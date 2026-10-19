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

    List<AutomationRule> findByCompanyIdOrderByPriorityAscIdAsc(Long companyId);

    Optional<AutomationRule> findByIdAndCompanyId(Long id, Long companyId);

    List<AutomationRule> findByModuleOrderByPriorityAscIdAsc(String module);

    List<AutomationRule> findByModuleAndCompanyIdOrderByPriorityAscIdAsc(String module, Long companyId);

    List<AutomationRule> findByModuleAndOwnerUserIdOrderByPriorityAscIdAsc(String module, Long ownerUserId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndEnabled(Long companyId, Boolean enabled);

    long countByOwnerUserId(Long ownerUserId);

    long countByOwnerUserIdAndEnabled(Long ownerUserId, Boolean enabled);

    long countByModule(String module);

    long countByModuleAndEnabled(String module, Boolean enabled);
}
