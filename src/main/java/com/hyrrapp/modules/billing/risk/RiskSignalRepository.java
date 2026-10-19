package com.hyrrapp.modules.billing.risk;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RiskSignalRepository extends JpaRepository<RiskSignalEntity, Long> {

    List<RiskSignalEntity> findByAssessmentIdOrderByScoreContributionDesc(String assessmentId);

    void deleteByAssessmentId(String assessmentId);
}
