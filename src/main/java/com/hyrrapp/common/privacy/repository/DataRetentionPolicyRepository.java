package com.hyrrapp.common.privacy.repository;

import com.hyrrapp.common.privacy.entity.DataRetentionPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DataRetentionPolicyRepository extends JpaRepository<DataRetentionPolicyEntity, Long> {
    Optional<DataRetentionPolicyEntity> findByPolicyId(String policyId);
    List<DataRetentionPolicyEntity> findByCategoryCode(String categoryCode);
    List<DataRetentionPolicyEntity> findByCompanyScope(String companyScope);
    List<DataRetentionPolicyEntity> findByIsActive(Boolean isActive);
    boolean existsByPolicyId(String policyId);
}

