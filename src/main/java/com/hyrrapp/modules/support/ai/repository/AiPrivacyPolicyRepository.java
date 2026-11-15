package com.hyrrapp.modules.support.ai.repository;

import com.hyrrapp.modules.support.ai.entity.AiPrivacyPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiPrivacyPolicyRepository extends JpaRepository<AiPrivacyPolicyEntity, Long> {
    Optional<AiPrivacyPolicyEntity> findByPolicyCode(String policyCode);
    Optional<AiPrivacyPolicyEntity> findByOperationTypeAndDataClassificationAndIsActiveTrue(String operationType, String dataClassification);
    List<AiPrivacyPolicyEntity> findByIsActiveTrue();
    List<AiPrivacyPolicyEntity> findByOperationType(String operationType);
}

