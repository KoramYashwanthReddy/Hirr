package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditRetentionRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditRetentionRunRepository extends JpaRepository<AuditRetentionRunEntity, Long> {

    Optional<AuditRetentionRunEntity> findByRunId(String runId);

    List<AuditRetentionRunEntity> findByPolicyIdOrderByExecutedAtDesc(String policyId);

    List<AuditRetentionRunEntity> findAllByOrderByExecutedAtDesc();
}

