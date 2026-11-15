package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.FollowUpAssessmentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FollowUpAssessmentRepository extends JpaRepository<FollowUpAssessmentEntity, Long> {

    Optional<FollowUpAssessmentEntity> findByAssessmentId(String assessmentId);

    List<FollowUpAssessmentEntity> findByPlan_PlanIdOrderByAssessedAtDesc(String planId);

    @Query("SELECT a FROM FollowUpAssessmentEntity a WHERE " +
           "(:planId IS NULL OR a.plan.planId = :planId) AND " +
           "(:verificationStatus IS NULL OR a.verificationStatus = :verificationStatus) " +
           "ORDER BY a.assessedAt DESC")
    Page<FollowUpAssessmentEntity> searchAssessments(
            @Param("planId") String planId,
            @Param("verificationStatus") String verificationStatus,
            Pageable pageable);

    @Query("SELECT COUNT(a) FROM FollowUpAssessmentEntity a WHERE a.overallOutcome = 'ACHIEVED' AND a.verificationStatus = 'VERIFIED'")
    long countVerifiedAchieved();

    @Query("SELECT COUNT(a) FROM FollowUpAssessmentEntity a WHERE a.verificationStatus = 'UNVERIFIED'")
    long countUnverifiedAssessments();
}

