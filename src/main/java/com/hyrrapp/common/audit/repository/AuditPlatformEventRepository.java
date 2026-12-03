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
}

