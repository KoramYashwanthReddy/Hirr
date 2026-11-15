package com.hyrrapp.common.recovery.repository;

import com.hyrrapp.common.recovery.entity.SupportBackupExecutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBackupExecutionRepository extends JpaRepository<SupportBackupExecutionEntity, Long> {
    Optional<SupportBackupExecutionEntity> findByJobId(String jobId);
    List<SupportBackupExecutionEntity> findTop50ByOrderByStartedAtDesc();
    List<SupportBackupExecutionEntity> findByPolicyIdOrderByStartedAtDesc(String policyId);
    List<SupportBackupExecutionEntity> findByDataCategoryAndVerificationStatusOrderByStartedAtDesc(String dataCategory, String verificationStatus);
    boolean existsByPolicyIdAndStatus(String policyId, String status);
}

