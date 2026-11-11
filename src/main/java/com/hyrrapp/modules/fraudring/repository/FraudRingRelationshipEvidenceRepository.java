package com.hyrrapp.modules.fraudring.repository;

import com.hyrrapp.modules.fraudring.entity.FraudRingRelationshipEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudRingRelationshipEvidenceRepository extends JpaRepository<FraudRingRelationshipEvidenceEntity, Long> {

    List<FraudRingRelationshipEvidenceEntity> findByClusterId(Long clusterId);

    List<FraudRingRelationshipEvidenceEntity> findByCompanyId(Long companyId);
}

