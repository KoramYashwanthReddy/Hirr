package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseRelationshipEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticCaseRelationshipRepository extends JpaRepository<SupportDiagnosticCaseRelationshipEntity, Long> {

    Optional<SupportDiagnosticCaseRelationshipEntity> findByRelationshipId(String relationshipId);

    List<SupportDiagnosticCaseRelationshipEntity> findBySourceCaseId(String sourceCaseId);

    List<SupportDiagnosticCaseRelationshipEntity> findByTargetCaseId(String targetCaseId);

    List<SupportDiagnosticCaseRelationshipEntity> findBySourceCaseIdOrTargetCaseId(String sourceCaseId, String targetCaseId);

    boolean existsBySourceCaseIdAndTargetCaseIdAndRelationshipType(String sourceCaseId, String targetCaseId, String relationshipType);

    void deleteByRelationshipId(String relationshipId);
}

