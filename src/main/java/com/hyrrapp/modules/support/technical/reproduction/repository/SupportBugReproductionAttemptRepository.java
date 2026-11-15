package com.hyrrapp.modules.support.technical.reproduction.repository;

import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBugReproductionAttemptRepository extends JpaRepository<SupportBugReproductionAttemptEntity, Long> {

    Optional<SupportBugReproductionAttemptEntity> findByAttemptId(String attemptId);

    List<SupportBugReproductionAttemptEntity> findByReportIdOrderByAttemptedAtDesc(String reportId);

    long countByReportId(String reportId);
}

