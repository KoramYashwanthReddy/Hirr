package com.hyrrapp.modules.support.technical.troubleshooting.repository;

import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportTroubleshootingAttemptEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingAttemptRepository extends JpaRepository<SupportTroubleshootingAttemptEntity, Long> {

    Optional<SupportTroubleshootingAttemptEntity> findByAttemptId(String attemptId);

    List<SupportTroubleshootingAttemptEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    Page<SupportTroubleshootingAttemptEntity> findByStatus(String status, Pageable pageable);

    boolean existsByCaseIdAndPlaybookIdAndStatus(String caseId, String playbookId, String status);

    long countByStatus(String status);

    long countByFinalOutcome(String finalOutcome);
}

