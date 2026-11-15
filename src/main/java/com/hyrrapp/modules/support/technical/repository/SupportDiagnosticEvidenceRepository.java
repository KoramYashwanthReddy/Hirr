package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticEvidenceRepository extends JpaRepository<SupportDiagnosticEvidenceEntity, Long> {

    Optional<SupportDiagnosticEvidenceEntity> findByEvidenceId(String evidenceId);

    List<SupportDiagnosticEvidenceEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    List<SupportDiagnosticEvidenceEntity> findByCaseIdAndVisibilityOrderByCreatedAtDesc(String caseId, String visibility);

    List<SupportDiagnosticEvidenceEntity> findByReportIdOrderByCreatedAtDesc(String reportId);

    List<SupportDiagnosticEvidenceEntity> findByCaseIdAndLifecycleStatusOrderByCreatedAtDesc(String caseId, String lifecycleStatus);

    long countByCaseId(String caseId);

    long countByReportId(String reportId);
}

