package com.hyrrapp.modules.billing.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditIntegrityRunRepository extends JpaRepository<AuditIntegrityRunEntity, Long> {

    Optional<AuditIntegrityRunEntity> findByRunId(String runId);

    List<AuditIntegrityRunEntity> findTop20ByOrderByStartedAtDesc();

    Optional<AuditIntegrityRunEntity> findFirstByOrderByStartedAtDesc();

    long countByStatus(AuditIntegrityStatus status);
}
