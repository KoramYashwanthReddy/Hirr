package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditRetentionPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditRetentionPolicyRepository extends JpaRepository<AuditRetentionPolicyEntity, Long> {

    Optional<AuditRetentionPolicyEntity> findByPolicyId(String policyId);

    List<AuditRetentionPolicyEntity> findByRecordCategory(String recordCategory);

    List<AuditRetentionPolicyEntity> findByActiveTrue();

    List<AuditRetentionPolicyEntity> findByApprovalStatus(String approvalStatus);

    List<AuditRetentionPolicyEntity> findAllByOrderByCreatedAtDesc();
}

