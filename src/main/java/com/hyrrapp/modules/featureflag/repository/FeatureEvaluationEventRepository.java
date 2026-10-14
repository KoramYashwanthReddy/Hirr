package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationEvent;
import org.springframework.data.domain.Page;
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
public interface FeatureEvaluationEventRepository extends JpaRepository<FeatureEvaluationEvent, Long>, JpaSpecificationExecutor<FeatureEvaluationEvent> {

    List<FeatureEvaluationEvent> findByEvaluatedAtBetween(Instant start, Instant end);

    @Query("SELECT e FROM FeatureEvaluationEvent e WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND (:featureKey IS NULL OR e.featureKey = :featureKey) " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR e.companyId = :companyId) " +
            "ORDER BY e.evaluatedAt DESC")
    List<FeatureEvaluationEvent> findEventsFiltered(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("featureKey") String featureKey,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId,
            Pageable pageable
    );

    @Query("SELECT COUNT(e) FROM FeatureEvaluationEvent e WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR e.companyId = :companyId)")
    long countEvaluations(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId
    );

    @Query("SELECT COUNT(e) FROM FeatureEvaluationEvent e WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND e.outcome = :outcome " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR e.companyId = :companyId)")
    long countByOutcome(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("outcome") EvaluationOutcome outcome,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId
    );

    @Query("SELECT AVG(e.latencyMs) FROM FeatureEvaluationEvent e WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR e.companyId = :companyId)")
    Double getAverageLatency(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId
    );

    @Query("SELECT e.featureKey, COUNT(e) as evalCount, " +
            "SUM(CASE WHEN e.outcome = 'ENABLED' THEN 1 ELSE 0 END) as enabledCount, " +
            "SUM(CASE WHEN e.outcome = 'DISABLED' THEN 1 ELSE 0 END) as disabledCount, " +
            "AVG(e.latencyMs) as avgLat " +
            "FROM FeatureEvaluationEvent e " +
            "WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "AND (:companyId IS NULL OR e.companyId = :companyId) " +
            "GROUP BY e.featureKey ORDER BY evalCount DESC")
    List<Object[]> findTopFeatures(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("environmentKey") String environmentKey,
            @Param("companyId") Long companyId,
            Pageable pageable
    );

    @Query("SELECT e.reasonCode, COUNT(e) FROM FeatureEvaluationEvent e " +
            "WHERE e.evaluatedAt >= :start AND e.evaluatedAt <= :end " +
            "AND (:featureKey IS NULL OR e.featureKey = :featureKey) " +
            "AND (:environmentKey IS NULL OR e.environmentKey = :environmentKey) " +
            "GROUP BY e.reasonCode ORDER BY COUNT(e) DESC")
    List<Object[]> countByReasonCode(
            @Param("start") Instant start,
            @Param("end") Instant end,
            @Param("featureKey") String featureKey,
            @Param("environmentKey") String environmentKey
    );

    @Query("SELECT e FROM FeatureEvaluationEvent e WHERE e.rolloutId = :rolloutId " +
            "AND e.evaluatedAt >= :start AND e.evaluatedAt <= :end ORDER BY e.evaluatedAt DESC")
    List<FeatureEvaluationEvent> findByRolloutId(
            @Param("rolloutId") Long rolloutId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Modifying
    @Query("DELETE FROM FeatureEvaluationEvent e WHERE e.evaluatedAt < :cutoff")
    int deleteEventsOlderThan(@Param("cutoff") Instant cutoff);
}
