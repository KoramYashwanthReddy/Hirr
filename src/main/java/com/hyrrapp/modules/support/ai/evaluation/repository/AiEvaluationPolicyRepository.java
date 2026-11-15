package com.hyrrapp.modules.support.ai.evaluation.repository;

import com.hyrrapp.modules.support.ai.evaluation.entity.AiEvaluationPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiEvaluationPolicyRepository extends JpaRepository<AiEvaluationPolicyEntity, Long> {

    Optional<AiEvaluationPolicyEntity> findByPolicyId(String policyId);

    List<AiEvaluationPolicyEntity> findByOperationTypeOrderByCreatedAtDesc(String operationType);

    List<AiEvaluationPolicyEntity> findByStatusOrderByCreatedAtDesc(String status);

    @Query("SELECT p FROM AiEvaluationPolicyEntity p WHERE p.operationType = :operationType " +
           "AND p.status = 'ACTIVE' AND (p.companyId = :companyId OR p.companyId IS NULL) " +
           "ORDER BY p.companyId DESC NULLS LAST, p.policyVersion DESC")
    List<AiEvaluationPolicyEntity> findActivePoliciesForOperation(
            @Param("operationType") String operationType,
            @Param("companyId") String companyId);

    Optional<AiEvaluationPolicyEntity> findFirstByOperationTypeAndStatusOrderByPolicyVersionDesc(
            String operationType, String status);

    long countByStatus(String status);
}

