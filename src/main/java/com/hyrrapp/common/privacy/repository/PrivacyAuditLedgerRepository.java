package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.PrivacyAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PrivacyAuditLedgerRepository extends JpaRepository<PrivacyAuditLedgerEntity, Long> {
    Optional<PrivacyAuditLedgerEntity> findByEventId(String eventId);
    List<PrivacyAuditLedgerEntity> findByEntityIdentifier(String entityIdentifier);
    List<PrivacyAuditLedgerEntity> findByActorEmail(String actorEmail);
    List<PrivacyAuditLedgerEntity> findByOrderByCreatedAtDesc();
}

