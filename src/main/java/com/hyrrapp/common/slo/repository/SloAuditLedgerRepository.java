package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SloAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SloAuditLedgerRepository extends JpaRepository<SloAuditLedgerEntity, Long> {
    Optional<SloAuditLedgerEntity> findByEventId(String eventId);
    List<SloAuditLedgerEntity> findByEntityId(String entityId);
    List<SloAuditLedgerEntity> findByAction(String action);
    List<SloAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}

