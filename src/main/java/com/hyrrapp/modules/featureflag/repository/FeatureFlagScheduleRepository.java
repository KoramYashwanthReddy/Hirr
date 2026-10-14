package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagSchedule;
import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface FeatureFlagScheduleRepository extends JpaRepository<FeatureFlagSchedule, Long>, JpaSpecificationExecutor<FeatureFlagSchedule> {

    @Query("SELECT s FROM FeatureFlagSchedule s WHERE " +
           "(s.status = 'SCHEDULED' AND s.scheduledTime <= :now) OR " +
           "(s.status = 'FAILED' AND s.attemptCount < s.maxRetries AND s.nextRetryAt IS NOT NULL AND s.nextRetryAt <= :now) " +
           "ORDER BY s.scheduledTime ASC")
    List<FeatureFlagSchedule> findDueSchedules(@Param("now") Instant now, Pageable pageable);

    @Modifying
    @Query("UPDATE FeatureFlagSchedule s SET s.status = :executingStatus, s.attemptCount = s.attemptCount + 1, " +
           "s.lastAttemptAt = :now, s.updatedAt = :now " +
           "WHERE s.id = :id AND (s.status = 'SCHEDULED' OR (s.status = 'FAILED' AND s.attemptCount < s.maxRetries))")
    int claimScheduleForExecution(
            @Param("id") Long id,
            @Param("executingStatus") ScheduleStatus executingStatus,
            @Param("now") Instant now
    );

    @Query("SELECT s FROM FeatureFlagSchedule s WHERE s.status = 'EXECUTING' AND s.lastAttemptAt <= :staleThreshold")
    List<FeatureFlagSchedule> findStaleExecutingSchedules(@Param("staleThreshold") Instant staleThreshold);

    long countByStatus(ScheduleStatus status);

    @Query("SELECT COUNT(s) FROM FeatureFlagSchedule s WHERE s.status = 'SCHEDULED' AND s.scheduledTime > :now")
    long countUpcomingSchedules(@Param("now") Instant now);

    List<FeatureFlagSchedule> findByFeatureFlagId(Long featureFlagId);

    List<FeatureFlagSchedule> findByEnvironmentId(Long environmentId);

    List<FeatureFlagSchedule> findByRolloutId(Long rolloutId);
}
