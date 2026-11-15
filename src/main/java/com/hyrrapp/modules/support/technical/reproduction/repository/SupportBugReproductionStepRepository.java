package com.hyrrapp.modules.support.technical.reproduction.repository;

import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionStepEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBugReproductionStepRepository extends JpaRepository<SupportBugReproductionStepEntity, Long> {

    Optional<SupportBugReproductionStepEntity> findByStepId(String stepId);

    List<SupportBugReproductionStepEntity> findByReportIdOrderByStepOrderAsc(String reportId);

    Optional<SupportBugReproductionStepEntity> findByReportIdAndStepOrder(String reportId, Integer stepOrder);

    long countByReportId(String reportId);

    void deleteByReportId(String reportId);
}

