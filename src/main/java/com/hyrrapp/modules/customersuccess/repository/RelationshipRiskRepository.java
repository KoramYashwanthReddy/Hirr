package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.RelationshipRiskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RelationshipRiskRepository extends JpaRepository<RelationshipRiskEntity, Long> {

    Optional<RelationshipRiskEntity> findByRiskId(String riskId);

    List<RelationshipRiskEntity> findByRelationshipIdOrderByIdentifiedDateDesc(String relationshipId);

    List<RelationshipRiskEntity> findByCompanyIdOrderByIdentifiedDateDesc(Long companyId);

    long countByStatus(String status);

    long countBySeverityAndStatus(String severity, String status);
}

