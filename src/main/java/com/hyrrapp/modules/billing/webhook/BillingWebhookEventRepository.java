package com.hyrrapp.modules.billing.webhook;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingWebhookEventRepository extends JpaRepository<BillingWebhookEventEntity, Long> {

    Optional<BillingWebhookEventEntity> findByEventId(String eventId);

    Optional<BillingWebhookEventEntity> findByProviderAndProviderEventId(PaymentProviderType provider, String providerEventId);

    List<BillingWebhookEventEntity> findByStatusAndNextRetryAtLessThanEqual(WebhookProcessingStatus status, LocalDateTime now, Pageable pageable);

    List<BillingWebhookEventEntity> findTop50ByOrderByCreatedAtDesc();

    Page<BillingWebhookEventEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<BillingWebhookEventEntity> findByStatusOrderByCreatedAtDesc(WebhookProcessingStatus status, Pageable pageable);

    Page<BillingWebhookEventEntity> findByProviderOrderByCreatedAtDesc(PaymentProviderType provider, Pageable pageable);

    long countByStatus(WebhookProcessingStatus status);

    long countBySignatureValidFalse();

    @Query("SELECT e FROM BillingWebhookEventEntity e WHERE e.status = :status AND (e.lastAttemptAt IS NULL OR e.lastAttemptAt < :staleThreshold)")
    List<BillingWebhookEventEntity> findStaleProcessingEvents(@Param("status") WebhookProcessingStatus status, @Param("staleThreshold") LocalDateTime staleThreshold, Pageable pageable);

    @Query("SELECT e FROM BillingWebhookEventEntity e WHERE e.status = :status AND e.createdAt < :cutoff AND e.payloadPurgedAt IS NULL")
    List<BillingWebhookEventEntity> findEligibleForPayloadPurge(@Param("status") WebhookProcessingStatus status, @Param("cutoff") LocalDateTime cutoff, Pageable pageable);
}
