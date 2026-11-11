package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralRiskFindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralRiskFindingRepository extends JpaRepository<ReferralRiskFindingEntity, Long> {

    List<ReferralRiskFindingEntity> findByAssessmentId(Long assessmentId);

    List<ReferralRiskFindingEntity> findByAssessmentIdOrderByScoreContributionDesc(Long assessmentId);
}

