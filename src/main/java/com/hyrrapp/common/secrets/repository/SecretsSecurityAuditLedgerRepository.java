package com.hyrrapp.common.secrets.repository;

import com.hyrrapp.common.secrets.entity.SecretsSecurityAuditLedgerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecretsSecurityAuditLedgerRepository extends JpaRepository<SecretsSecurityAuditLedgerEntity, Long> {
    Optional<SecretsSecurityAuditLedgerEntity> findByEventId(String eventId);
    List<SecretsSecurityAuditLedgerEntity> findBySecretKeyOrderByCreatedAtDesc(String secretKey);
    List<SecretsSecurityAuditLedgerEntity> findTop50ByOrderByCreatedAtDesc();
}

