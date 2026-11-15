package com.hyrrapp.common.accessibility.repository;

import com.hyrrapp.common.accessibility.entity.AccessibilityAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccessibilityAuditLedgerRepository extends JpaRepository<AccessibilityAuditLedgerEntity, Long> {
    Optional<AccessibilityAuditLedgerEntity> findByEventId(String eventId);
    List<AccessibilityAuditLedgerEntity> findByEntityId(String entityId);
    List<AccessibilityAuditLedgerEntity> findByAction(String action);
    List<AccessibilityAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}

