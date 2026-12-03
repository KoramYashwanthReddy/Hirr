package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.ShadowEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShadowEvaluationRepository extends JpaRepository<ShadowEvaluationEntity, String> {
    List<ShadowEvaluationEntity> findTop100ByOrderByEvaluatedAtDescIdDesc();
    List<ShadowEvaluationEntity> findByDomainIdOrderByEvaluatedAtDescIdDesc(String domainId);
    long countByDomainId(String domainId);
}
