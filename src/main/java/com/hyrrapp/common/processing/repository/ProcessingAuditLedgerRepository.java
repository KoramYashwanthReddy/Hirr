package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingAuditLedgerRepository extends JpaRepository<ProcessingAuditLedgerEntity, Long> {

    Optional<ProcessingAuditLedgerEntity> findByEventId(String eventId);

    List<ProcessingAuditLedgerEntity> findByEntityIdOrderByCreatedAtDesc(String entityId);

    List<ProcessingAuditLedgerEntity> findAllByOrderByCreatedAtDesc();
}

