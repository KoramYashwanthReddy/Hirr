package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationCaseSlaTracker;
import com.hyrrapp.modules.company.entity.VerificationSlaStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationCaseSlaTrackerRepository extends JpaRepository<VerificationCaseSlaTracker, Long> {

    Optional<VerificationCaseSlaTracker> findByVerificationCaseId(Long caseId);

    List<VerificationCaseSlaTracker> findByStatus(VerificationSlaStatus status);

    @Query("SELECT t FROM VerificationCaseSlaTracker t " +
           "JOIN FETCH t.verificationCase c " +
           "LEFT JOIN FETCH t.policy p " +
           "WHERE t.status IN :statuses AND t.paused = false")
    List<VerificationCaseSlaTracker> findActiveTrackersForEvaluation(@Param("statuses") List<VerificationSlaStatus> statuses);

    @Query("SELECT t FROM VerificationCaseSlaTracker t " +
           "JOIN FETCH t.verificationCase c " +
           "LEFT JOIN FETCH t.policy p " +
           "WHERE t.status = 'ON_TRACK' AND t.reminderSent = false AND t.slaDeadline <= :approachingCutoff")
    List<VerificationCaseSlaTracker> findApproachingDeadlineTrackers(@Param("approachingCutoff") LocalDateTime approachingCutoff);

    @Query("SELECT t FROM VerificationCaseSlaTracker t " +
           "JOIN FETCH t.verificationCase c " +
           "LEFT JOIN FETCH t.policy p " +
           "WHERE t.status IN ('ON_TRACK', 'APPROACHING_DEADLINE') AND t.slaDeadline <= :now")
    List<VerificationCaseSlaTracker> findBreachedTrackers(@Param("now") LocalDateTime now);

    long countByStatus(VerificationSlaStatus status);

    long countByEscalatedTrue();
}
