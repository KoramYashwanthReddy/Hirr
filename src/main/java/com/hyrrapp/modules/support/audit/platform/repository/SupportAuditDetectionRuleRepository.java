package com.hyrrapp.modules.support.audit.platform.repository;

import com.hyrrapp.modules.support.audit.platform.entity.SupportAuditDetectionRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditDetectionRuleRepository extends JpaRepository<SupportAuditDetectionRuleEntity, Long> {

    Optional<SupportAuditDetectionRuleEntity> findByRuleId(String ruleId);

    List<SupportAuditDetectionRuleEntity> findByIsEnabled(Boolean isEnabled);
}

