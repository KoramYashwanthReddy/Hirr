package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudRuleApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudRuleApprovalRepository extends JpaRepository<FraudRuleApprovalEntity, Long> {

    List<FraudRuleApprovalEntity> findByRuleVersionIdOrderByDecidedAtDesc(Long versionId);
}

