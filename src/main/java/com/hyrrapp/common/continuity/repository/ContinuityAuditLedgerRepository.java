package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityAuditLedgerRepository extends JpaRepository<ContinuityAuditLedgerEntity, Long> {

    Optional<ContinuityAuditLedgerEntity> findByEventId(String eventId);

    List<ContinuityAuditLedgerEntity> findByEntityIdOrderByCreatedAtDesc(String entityId);

    List<ContinuityAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}
