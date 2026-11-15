package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticCaseActivityRepository extends JpaRepository<SupportDiagnosticCaseActivityEntity, Long> {

    Optional<SupportDiagnosticCaseActivityEntity> findByActivityId(String activityId);

    List<SupportDiagnosticCaseActivityEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);
}

