package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.EnforcementVerificationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnforcementVerificationRunRepository extends JpaRepository<EnforcementVerificationRunEntity, String> {
    List<EnforcementVerificationRunEntity> findTop20ByOrderByExecutedAtDescIdDesc();
    List<EnforcementVerificationRunEntity> findByScopeOrderByExecutedAtDescIdDesc(String scope);
}
