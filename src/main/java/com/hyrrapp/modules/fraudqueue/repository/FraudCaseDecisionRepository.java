package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudCaseDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudCaseDecisionRepository extends JpaRepository<FraudCaseDecisionEntity, Long> {

    Optional<FraudCaseDecisionEntity> findByDecisionReference(String decisionReference);

    List<FraudCaseDecisionEntity> findByInvestigationCaseId(Long caseId);

    Optional<FraudCaseDecisionEntity> findTopByInvestigationCaseIdOrderByDecidedAtDesc(Long caseId);
}

