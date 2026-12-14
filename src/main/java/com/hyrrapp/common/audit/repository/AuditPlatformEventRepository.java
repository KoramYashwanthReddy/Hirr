package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditPlatformEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface AuditPlatformEventRepository extends JpaRepository<AuditPlatformEventEntity, Long> {

    @Query("SELECT e FROM AuditPlatformEventEntity e WHERE e.eventCategory = :category AND e.targetResourceType = :targetType AND (:targetId IS NULL OR e.targetResourceId = :targetId) AND (:companyId IS NULL OR e.companyId = :companyId) ORDER BY e.recordedAt DESC, e.id DESC")
    Page<AuditPlatformEventEntity> resourceEvents(@Param("category") String category, @Param("targetType") String targetType, @Param("targetId") String targetId, @Param("companyId") Long companyId, Pageable pageable);

    Optional<AuditPlatformEventEntity> findByEventId(String eventId);

    List<AuditPlatformEventEntity> findByChainPartitionKeyOrderByChainSequenceAsc(String chainPartitionKey);

    List<AuditPlatformEventEntity> findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(
            String chainPartitionKey, Long startSeq, Long endSeq);

    Optional<AuditPlatformEventEntity> findTopByChainPartitionKeyOrderByChainSequenceDesc(String chainPartitionKey);

    @Query("SELECT e FROM AuditPlatformEventEntity e WHERE " +
            "(:category IS NULL OR e.eventCategory = :category) AND " +
            "(:actorEmailPattern IS NULL OR LOWER(e.actorEmail) LIKE :actorEmailPattern) AND " +
            "(:companyScope IS NULL OR e.companyScope = :companyScope) AND " +
            "(:outcome IS NULL OR e.outcome = :outcome) AND " +
            "(:startTime IS NULL OR e.recordedAt >= :startTime) AND " +
            "(:endTime IS NULL OR e.recordedAt <= :endTime) " +
            "ORDER BY e.recordedAt DESC")
    Page<AuditPlatformEventEntity> searchEvents(
            @Param("category") String category,
            @Param("actorEmailPattern") String actorEmailPattern,
            @Param("companyScope") String companyScope,
            @Param("outcome") String outcome,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime,
            Pageable pageable);

    @Query("SELECT COUNT(e) FROM AuditPlatformEventEntity e WHERE e.eventCategory = :category")
    long countByCategory(@Param("category") String category);

    @Query("SELECT COUNT(e) FROM AuditPlatformEventEntity e WHERE e.recordedAt >= :since")
    long countEventsSince(@Param("since") Instant since);

    @Query(value = """
            SELECT upper(outcome), count(*)
            FROM app_audit_platform_events
            WHERE event_category = 'AUTHORIZATION'
              AND recorded_at >= :fromTime AND recorded_at < :toTime
              AND (:companyId IS NULL OR company_id = :companyId)
            GROUP BY upper(outcome)
            """, nativeQuery = true)
    List<Object[]> authorizationOutcomeCounts(@Param("companyId") Long companyId,
                                                @Param("fromTime") Instant fromTime,
                                                @Param("toTime") Instant toTime);

    @Query(value = """
            SELECT CAST(recorded_at AT TIME ZONE 'UTC' AS date), upper(outcome), count(*)
            FROM app_audit_platform_events
            WHERE event_category = 'AUTHORIZATION'
              AND recorded_at >= :fromTime AND recorded_at < :toTime
              AND (:companyId IS NULL OR company_id = :companyId)
            GROUP BY CAST(recorded_at AT TIME ZONE 'UTC' AS date), upper(outcome)
            ORDER BY CAST(recorded_at AT TIME ZONE 'UTC' AS date)
            """, nativeQuery = true)
    List<Object[]> authorizationDailyCounts(@Param("companyId") Long companyId,
                                             @Param("fromTime") Instant fromTime,
                                             @Param("toTime") Instant toTime);

    @Query(value = """
            SELECT source_component, count(*)
            FROM app_audit_platform_events
            WHERE event_category = 'AUTHORIZATION'
              AND recorded_at >= :fromTime AND recorded_at < :toTime
              AND (:companyId IS NULL OR company_id = :companyId)
            GROUP BY source_component
            ORDER BY count(*) DESC, source_component
            LIMIT 20
            """, nativeQuery = true)
    List<Object[]> authorizationSourceCounts(@Param("companyId") Long companyId,
                                              @Param("fromTime") Instant fromTime,
                                              @Param("toTime") Instant toTime);

    @Query(value = """
            SELECT max(recorded_at)
            FROM app_audit_platform_events
            WHERE event_category = 'AUTHORIZATION'
              AND recorded_at >= :fromTime AND recorded_at < :toTime
              AND (:companyId IS NULL OR company_id = :companyId)
            """, nativeQuery = true)
    Instant latestAuthorizationEvent(@Param("companyId") Long companyId,
                                      @Param("fromTime") Instant fromTime,
                                      @Param("toTime") Instant toTime);
}

