package com.hyrrapp.common.workflow.repository;

import com.hyrrapp.common.workflow.entity.SupportWorkflowVerificationAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportWorkflowVerificationAuditRepository extends JpaRepository<SupportWorkflowVerificationAuditEntity, Long> {

    Optional<SupportWorkflowVerificationAuditEntity> findByAuditId(String auditId);

    List<SupportWorkflowVerificationAuditEntity> findByRunIdOrderByTimestampDesc(String runId);

    List<SupportWorkflowVerificationAuditEntity> findAllByOrderByTimestampDesc();
}

