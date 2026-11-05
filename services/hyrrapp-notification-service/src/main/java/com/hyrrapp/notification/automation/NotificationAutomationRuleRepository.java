package com.hyrrapp.notification.automation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationAutomationRuleRepository extends JpaRepository<NotificationAutomationRule, Long> {

    Optional<NotificationAutomationRule> findByRuleKey(String ruleKey);

    List<NotificationAutomationRule> findByTenantId(Long tenantId);

    @Query("SELECT r FROM NotificationAutomationRule r WHERE " +
           "r.status = com.hyrrapp.notification.automation.RuleStatus.ACTIVE AND " +
           "(r.triggerEventType = :eventType OR r.triggerEventType IS NULL) AND " +
           "(:tenantId IS NULL OR r.tenantId IS NULL OR r.tenantId = :tenantId)")
    List<NotificationAutomationRule> findActiveRulesForEvent(
            @Param("eventType") String eventType,
            @Param("tenantId") Long tenantId);

    @Query("SELECT r FROM NotificationAutomationRule r WHERE " +
           "(:tenantId IS NULL OR r.tenantId IS NULL OR r.tenantId = :tenantId) AND " +
           "(:status IS NULL OR r.status = :status)")
    Page<NotificationAutomationRule> findTenantSafe(
            @Param("tenantId") Long tenantId,
            @Param("status") RuleStatus status,
            Pageable pageable);

    @Query("SELECT r FROM NotificationAutomationRule r WHERE " +
           "r.id = :id AND (:tenantId IS NULL OR r.tenantId IS NULL OR r.tenantId = :tenantId)")
    Optional<NotificationAutomationRule> findByIdAndTenantSafe(
            @Param("id") Long id,
            @Param("tenantId") Long tenantId);

    boolean existsByRuleKey(String ruleKey);
}

