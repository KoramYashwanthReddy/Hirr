package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudRuleValidationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudRuleValidationRunRepository extends JpaRepository<FraudRuleValidationRunEntity, Long> {

    Optional<FraudRuleValidationRunEntity> findByRunReference(String runReference);

    List<FraudRuleValidationRunEntity> findByRuleVersionIdOrderByExecutedAtDesc(Long versionId);
}

