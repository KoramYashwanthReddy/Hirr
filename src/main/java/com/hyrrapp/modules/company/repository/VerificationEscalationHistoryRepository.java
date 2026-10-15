package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationEscalationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationEscalationHistoryRepository extends JpaRepository<VerificationEscalationHistory, Long> {

    List<VerificationEscalationHistory> findByVerificationCaseIdOrderByCreatedAtDesc(Long caseId);

    List<VerificationEscalationHistory> findTop50ByOrderByCreatedAtDesc();
}
