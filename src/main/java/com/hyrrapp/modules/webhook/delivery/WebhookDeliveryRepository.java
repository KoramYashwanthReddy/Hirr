package com.hyrrapp.modules.webhook.delivery;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {
    Optional<WebhookDelivery> findByDeliveryId(String deliveryId);
    boolean existsByEventIdAndEndpointId(String eventId, Long endpointId);
    Page<WebhookDelivery> findByEndpointIdOrderByCreatedAtDesc(Long endpointId, Pageable pageable);
    Page<WebhookDelivery> findByEndpointIdAndStatusInOrderByCompletedAtDesc(Long endpointId, java.util.Collection<WebhookDeliveryStatus> statuses, Pageable pageable);
    java.util.List<WebhookDelivery> findByEndpointIdInAndCreatedAtAfter(java.util.Collection<Long> endpointIds, LocalDateTime after);
    java.util.List<WebhookDelivery> findByEndpointIdAndCreatedAtAfter(Long endpointId, LocalDateTime after);
    java.util.List<WebhookDelivery> findByEndpointIdInAndCreatedAtBetween(java.util.Collection<Long> endpointIds, LocalDateTime from, LocalDateTime to);
    java.util.List<WebhookDelivery> findByEndpointIdAndCreatedAtBetween(Long endpointId, LocalDateTime from, LocalDateTime to);
    java.util.List<WebhookDelivery> findByEventIdAndEndpointIdIn(String eventId, java.util.Collection<Long> endpointIds);
    Optional<WebhookDelivery> findByDeliveryIdAndEndpointIdIn(String deliveryId, java.util.Collection<Long> endpointIds);
    Optional<WebhookDelivery> findFirstByEndpointIdAndStatusInOrderByCreatedAtAsc(Long endpointId, java.util.Collection<WebhookDeliveryStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from WebhookDelivery d where d.deliveryId = :deliveryId")
    Optional<WebhookDelivery> lockByDeliveryId(@Param("deliveryId") String deliveryId);
    @Query(value = "select * from webhook_deliveries where ((status in ('PENDING','RETRY_SCHEDULED') and next_attempt_at <= :now) or (status = 'DELIVERING' and claim_until < :now)) order by next_attempt_at asc, id asc limit 1 for update skip locked", nativeQuery = true)
    Optional<WebhookDelivery> lockNextEligible(@Param("now") LocalDateTime now);
}
