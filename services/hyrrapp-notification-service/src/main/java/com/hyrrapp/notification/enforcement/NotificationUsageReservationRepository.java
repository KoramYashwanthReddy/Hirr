package com.hyrrapp.notification.enforcement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Module 28: Repository for Notification Usage Reservations.
 * Supports idempotency lookups and reservation state transitions.
 */
@Repository
public interface NotificationUsageReservationRepository extends JpaRepository<NotificationUsageReservation, Long> {

    Optional<NotificationUsageReservation> findByReservationId(String reservationId);

    Optional<NotificationUsageReservation> findByTenantIdAndFeatureKeyAndIdempotencyKey(
            Long tenantId, String featureKey, String idempotencyKey);
}

