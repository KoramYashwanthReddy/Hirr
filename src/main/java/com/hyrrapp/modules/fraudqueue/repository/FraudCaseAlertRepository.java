package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudCaseAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudCaseAlertRepository extends JpaRepository<FraudCaseAlertEntity, Long> {

    Optional<FraudCaseAlertEntity> findByAlertReference(String alertReference);

    List<FraudCaseAlertEntity> findByInvestigationCaseId(Long caseId);

    long countByInvestigationCaseId(Long caseId);
}

