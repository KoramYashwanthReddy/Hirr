package com.hyrrapp.common.recovery.repository;

import com.hyrrapp.common.recovery.entity.SupportBackupPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBackupPolicyRepository extends JpaRepository<SupportBackupPolicyEntity, Long> {
    Optional<SupportBackupPolicyEntity> findByPolicyId(String policyId);
    List<SupportBackupPolicyEntity> findByEnabledTrue();
    List<SupportBackupPolicyEntity> findByDataCategory(String dataCategory);
    boolean existsByPolicyId(String policyId);
}

