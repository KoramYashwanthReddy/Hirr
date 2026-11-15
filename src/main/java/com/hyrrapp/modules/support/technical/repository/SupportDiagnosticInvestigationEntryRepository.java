package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticInvestigationEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticInvestigationEntryRepository extends JpaRepository<SupportDiagnosticInvestigationEntryEntity, Long> {

    Optional<SupportDiagnosticInvestigationEntryEntity> findByEntryId(String entryId);

    List<SupportDiagnosticInvestigationEntryEntity> findByCaseIdOrderByCreatedAtAsc(String caseId);

    List<SupportDiagnosticInvestigationEntryEntity> findByCaseIdAndVisibilityOrderByCreatedAtAsc(String caseId, String visibility);

    long countByCaseId(String caseId);
}

