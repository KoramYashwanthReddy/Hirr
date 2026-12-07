package com.hyrrapp.modules.billing.lifecycle;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionCancellationRepository extends JpaRepository<SubscriptionCancellationEntity, Long> {

    Optional<SubscriptionCancellationEntity> findByCancellationRef(String cancellationRef);

    Optional<SubscriptionCancellationEntity> findBySubscriptionIdAndIdempotencyKey(Long subscriptionId, String idempotencyKey);

    List<SubscriptionCancellationEntity> findBySubscriptionId(Long subscriptionId);

    Optional<SubscriptionCancellationEntity> findFirstBySubscriptionIdAndStatusOrderByCreatedAtDesc(Long subscriptionId, CancellationStatus status);

    List<SubscriptionCancellationEntity> findByStatusAndScheduledEffectiveDateBefore(CancellationStatus status, LocalDateTime cutoff);

    long countByStatus(CancellationStatus status);

    @Query("SELECT COUNT(c) FROM SubscriptionCancellationEntity c WHERE c.status = 'COMPLETED' AND c.executedAt BETWEEN :startDate AND :endDate")
    long countCompletedBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);

    @Query("SELECT COUNT(c) FROM SubscriptionCancellationEntity c WHERE c.status = 'REVOKED' AND c.revokedAt BETWEEN :startDate AND :endDate")
    long countRevokedBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
}
