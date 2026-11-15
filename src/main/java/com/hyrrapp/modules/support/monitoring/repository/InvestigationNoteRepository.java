package com.hyrrapp.modules.support.monitoring.repository;

import com.hyrrapp.modules.support.monitoring.entity.InvestigationNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportInvestigationNoteRepository")
public interface InvestigationNoteRepository extends JpaRepository<InvestigationNoteEntity, String> {
    List<InvestigationNoteEntity> findByInvestigationInvestigationIdOrderByCreatedAtAsc(String investigationId);
}

