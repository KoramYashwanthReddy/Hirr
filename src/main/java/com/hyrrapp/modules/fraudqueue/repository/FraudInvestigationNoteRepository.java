package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudInvestigationNoteRepository extends JpaRepository<FraudInvestigationNoteEntity, Long> {

    List<FraudInvestigationNoteEntity> findByInvestigationCaseIdOrderByCreatedAtAsc(Long caseId);

    long countByInvestigationCaseId(Long caseId);
}

