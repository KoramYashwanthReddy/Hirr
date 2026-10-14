package com.hyrrapp.modules.webhook.recovery;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface WebhookDeadLetterRepository extends JpaRepository<WebhookDeadLetter, Long> {
    Page<WebhookDeadLetter> findByOwnerUserIdAndEndpointIdOrderByDeadLetteredAtDesc(Long ownerUserId, Long endpointId, Pageable pageable);
    Optional<WebhookDeadLetter> findByDeliveryIdAndOwnerUserId(String deliveryId, Long ownerUserId);
    long countByOwnerUserId(Long ownerUserId);
    long countByOwnerUserIdAndEndpointId(Long ownerUserId, Long endpointId);
    java.util.List<WebhookDeadLetter> findByOwnerUserIdOrderByDeadLetteredAtDesc(Long ownerUserId);
    java.util.List<WebhookDeadLetter> findByOwnerUserIdAndDeadLetteredAtAfter(Long ownerUserId, java.time.LocalDateTime after);
    java.util.List<WebhookDeadLetter> findByOwnerUserIdAndDeadLetteredAtBetween(Long ownerUserId, java.time.LocalDateTime from, java.time.LocalDateTime to);
    java.util.List<WebhookDeadLetter> findByOwnerUserIdAndEndpointIdAndDeadLetteredAtBetween(Long ownerUserId, Long endpointId, java.time.LocalDateTime from, java.time.LocalDateTime to);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from WebhookDeadLetter d where d.deliveryId = :deliveryId")
    Optional<WebhookDeadLetter> lockByDeliveryId(@Param("deliveryId") String deliveryId);
}
