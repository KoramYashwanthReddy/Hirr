package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationAuditEventRepository extends JpaRepository<AutomationAuditEventEntity, Long> {

    Optional<AutomationAuditEventEntity> findByEventId(String eventId);

    List<AutomationAuditEventEntity> findByRuleIdOrderByCreatedAtDesc(String ruleId);

    Page<AutomationAuditEventEntity> findByRuleIdOrderByCreatedAtDesc(String ruleId, Pageable pageable);
}

