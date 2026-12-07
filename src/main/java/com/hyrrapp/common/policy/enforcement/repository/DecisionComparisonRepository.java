package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.DecisionComparisonEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DecisionComparisonRepository extends JpaRepository<DecisionComparisonEntity, String> {
    List<DecisionComparisonEntity> findTop100ByOrderByComparedAtDescIdDesc();
    List<DecisionComparisonEntity> findByDomainIdOrderByComparedAtDescIdDesc(String domainId);
    List<DecisionComparisonEntity> findTop100ByCompanyIdOrderByComparedAtDescIdDesc(Long companyId);
    List<DecisionComparisonEntity> findByCompanyIdOrderByComparedAtDescIdDesc(Long companyId);
    List<DecisionComparisonEntity> findByDomainIdAndCompanyIdOrderByComparedAtDescIdDesc(String domainId, Long companyId);
    List<DecisionComparisonEntity> findByAdapterIdOrderByComparedAtDescIdDesc(String adapterId);
    List<DecisionComparisonEntity> findByEnforcementPointIdOrderByComparedAtDescIdDesc(String enforcementPointId);
    long countByDomainIdAndClassification(String domainId, String classification);
}
