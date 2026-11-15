package com.hyrrapp.modules.support.technical.reproduction.repository;

import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBugReproductionReportRepository extends JpaRepository<SupportBugReproductionReportEntity, Long> {

    Optional<SupportBugReproductionReportEntity> findByReportId(String reportId);

    List<SupportBugReproductionReportEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    List<SupportBugReproductionReportEntity> findByStatusOrderByCreatedAtDesc(String status);

    List<SupportBugReproductionReportEntity> findByReproductionOutcomeOrderByCreatedAtDesc(String outcome);

    long countByCaseId(String caseId);
}

