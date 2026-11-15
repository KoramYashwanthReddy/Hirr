package com.hyrrapp.modules.support.audit.platform.repository;

import com.hyrrapp.modules.support.audit.platform.entity.SupportAuditIntegrityRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditIntegrityRunRepository extends JpaRepository<SupportAuditIntegrityRunEntity, Long> {

    Optional<SupportAuditIntegrityRunEntity> findByRunId(String runId);

    List<SupportAuditIntegrityRunEntity> findByPartitionKeyOrderByStartedAtDesc(String partitionKey);

    List<SupportAuditIntegrityRunEntity> findTop20ByOrderByStartedAtDesc();
}

