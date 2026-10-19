package com.hyrrapp.modules.billing.idempotency;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingIdempotencyRepository extends JpaRepository<BillingIdempotencyEntity, Long> {

    Optional<BillingIdempotencyEntity> findByScopeAndIdempotencyKey(String scope, String idempotencyKey);

    Optional<BillingIdempotencyEntity> findByResourceId(String resourceId);

    Optional<BillingIdempotencyEntity> findByProviderOperationRef(String providerOperationRef);

    Page<BillingIdempotencyEntity> findByStatus(IdempotencyRecordStatus status, Pageable pageable);

    Page<BillingIdempotencyEntity> findByOperationType(IdempotencyOperationType operationType, Pageable pageable);

    Page<BillingIdempotencyEntity> findByScope(String scope, Pageable pageable);

    Page<BillingIdempotencyEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    long countByStatus(IdempotencyRecordStatus status);

    @Query("SELECT COUNT(e) FROM BillingIdempotencyEntity e WHERE e.attemptCount > 1")
    long countDuplicatesPrevented();

    @Query("SELECT e FROM BillingIdempotencyEntity e WHERE e.status IN ('PENDING', 'RECEIVED', 'IN_PROGRESS', 'WAITING_FOR_EXTERNAL_RESULT') AND e.expiresAt < :cutoff")
    List<BillingIdempotencyEntity> findStaleProcessingLeases(@Param("cutoff") LocalDateTime cutoff);

    @Query("SELECT e FROM BillingIdempotencyEntity e WHERE e.status = 'SUCCEEDED' AND e.expiresAt < :cutoff")
    List<BillingIdempotencyEntity> findExpiredRecordsForCleanup(@Param("cutoff") LocalDateTime cutoff);

    @Modifying
    @Query("UPDATE BillingIdempotencyEntity e SET e.lastHeartbeatAt = :now, e.expiresAt = :newExpiresAt, e.updatedAt = :now " +
           "WHERE e.id = :id AND e.ownerWorkerId = :workerId AND e.fencingToken = :fencingToken AND e.status IN ('IN_PROGRESS', 'WAITING_FOR_EXTERNAL_RESULT')")
    int heartbeat(@Param("id") Long id,
                  @Param("workerId") String workerId,
                  @Param("fencingToken") Long fencingToken,
                  @Param("newExpiresAt") LocalDateTime newExpiresAt,
                  @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE BillingIdempotencyEntity e SET e.status = :status, e.responsePayload = :responsePayload, e.resourceId = :resourceId, " +
           "e.completedAt = :now, e.updatedAt = :now, e.expiresAt = :newExpiresAt " +
           "WHERE e.id = :id AND e.ownerWorkerId = :workerId AND e.fencingToken = :fencingToken")
    int completeWithFencing(@Param("id") Long id,
                            @Param("workerId") String workerId,
                            @Param("fencingToken") Long fencingToken,
                            @Param("status") IdempotencyRecordStatus status,
                            @Param("responsePayload") String responsePayload,
                            @Param("resourceId") String resourceId,
                            @Param("newExpiresAt") LocalDateTime newExpiresAt,
                            @Param("now") LocalDateTime now);
}
