package com.hyrrapp.common.performance.repository;

import com.hyrrapp.common.performance.entity.SupportConcurrencyLockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportConcurrencyLockRepository extends JpaRepository<SupportConcurrencyLockEntity, Long> {
    Optional<SupportConcurrencyLockEntity> findByResourceId(String resourceId);
    List<SupportConcurrencyLockEntity> findTop20ByOrderByUpdatedAtDesc();

    @Modifying
    @Query("UPDATE SupportConcurrencyLockEntity c SET c.availableQuota = c.availableQuota - :amount, " +
           "c.consumedQuota = c.consumedQuota + :amount, c.lastIdempotencyKey = :idempotencyKey, " +
    "c.lastLockedBy = :lockedBy, c.updatedAt = :updatedAt " +
           "WHERE c.resourceId = :resourceId AND c.availableQuota >= :amount")
    int deductQuotaAtomically(@Param("resourceId") String resourceId,
                              @Param("amount") int amount,
                              @Param("idempotencyKey") String idempotencyKey,
                       @Param("lockedBy") String lockedBy,
                       @Param("updatedAt") OffsetDateTime updatedAt);
}

