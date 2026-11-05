package com.hyrrapp.notification.enforcement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Module 28: Concurrency-Safe Repository for Notification Usage Records.
 * Executes atomic reservation, commit, and release operations directly in PostgreSQL.
 */
@Repository
public interface NotificationUsageRecordRepository extends JpaRepository<NotificationUsageRecord, Long> {

    Optional<NotificationUsageRecord> findByTenantIdAndFeatureKeyAndPeriodKey(
            Long tenantId, String featureKey, String periodKey);

    @Modifying
    @Query("UPDATE NotificationUsageRecord r SET r.reservedCount = r.reservedCount + :units, r.updatedAt = :now " +
            "WHERE r.tenantId = :tenantId AND r.featureKey = :featureKey AND r.periodKey = :periodKey " +
            "AND (r.consumedCount + r.reservedCount + :units) <= r.quotaLimit")
    int atomicReserveQuota(
            @Param("tenantId") Long tenantId,
            @Param("featureKey") String featureKey,
            @Param("periodKey") String periodKey,
            @Param("units") int units,
            @Param("now") LocalDateTime now
    );

    @Modifying
    @Query("UPDATE NotificationUsageRecord r SET r.reservedCount = r.reservedCount - :units, " +
            "r.consumedCount = r.consumedCount + :units, r.updatedAt = :now " +
            "WHERE r.tenantId = :tenantId AND r.featureKey = :featureKey AND r.periodKey = :periodKey " +
            "AND r.reservedCount >= :units")
    int atomicCommitQuota(
            @Param("tenantId") Long tenantId,
            @Param("featureKey") String featureKey,
            @Param("periodKey") String periodKey,
            @Param("units") int units,
            @Param("now") LocalDateTime now
    );

    @Modifying
    @Query("UPDATE NotificationUsageRecord r SET r.reservedCount = r.reservedCount - :units, r.updatedAt = :now " +
            "WHERE r.tenantId = :tenantId AND r.featureKey = :featureKey AND r.periodKey = :periodKey " +
            "AND r.reservedCount >= :units")
    int atomicReleaseQuota(
            @Param("tenantId") Long tenantId,
            @Param("featureKey") String featureKey,
            @Param("periodKey") String periodKey,
            @Param("units") int units,
            @Param("now") LocalDateTime now
    );
}

