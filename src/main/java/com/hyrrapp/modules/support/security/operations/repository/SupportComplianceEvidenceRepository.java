package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportComplianceEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportComplianceEvidenceRepository extends JpaRepository<SupportComplianceEvidenceEntity, Long>,
        JpaSpecificationExecutor<SupportComplianceEvidenceEntity> {

    Optional<SupportComplianceEvidenceEntity> findByEvidenceId(String evidenceId);

    List<SupportComplianceEvidenceEntity> findByControlId(String controlId);

    List<SupportComplianceEvidenceEntity> findByCategory(String category);

    List<SupportComplianceEvidenceEntity> findByVerificationStatus(String verificationStatus);

    List<SupportComplianceEvidenceEntity> findByCompanyId(Long companyId);

    List<SupportComplianceEvidenceEntity> findTop50ByOrderByCollectedAtDesc();
}

