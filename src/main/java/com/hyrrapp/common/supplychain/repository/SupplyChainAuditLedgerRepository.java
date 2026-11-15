package com.hyrrapp.common.supplychain.repository;

import com.hyrrapp.common.supplychain.entity.SupplyChainAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupplyChainAuditLedgerRepository extends JpaRepository<SupplyChainAuditLedgerEntity, Long> {
    Optional<SupplyChainAuditLedgerEntity> findByEventId(String eventId);
    List<SupplyChainAuditLedgerEntity> findByComponentPurlOrderByCreatedAtDesc(String componentPurl);
    List<SupplyChainAuditLedgerEntity> findTop50ByOrderByCreatedAtDesc();
}

