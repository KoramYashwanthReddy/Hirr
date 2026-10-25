package com.hyrrapp.modules.integration.webhook.inbound.repository;

import com.hyrrapp.modules.integration.webhook.inbound.entity.InboundWebhookEvent;
import com.hyrrapp.modules.integration.webhook.inbound.model.InboundWebhookStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface InboundWebhookEventRepository extends JpaRepository<InboundWebhookEvent, Long> {

    Optional<InboundWebhookEvent> findByProviderAndEventId(String provider, String eventId);

    Page<InboundWebhookEvent> findByTenantIdOrderByReceivedAtDesc(String tenantId, Pageable pageable);

    Page<InboundWebhookEvent> findAllByOrderByReceivedAtDesc(Pageable pageable);

    Page<InboundWebhookEvent> findByProviderOrderByReceivedAtDesc(String provider, Pageable pageable);

    Page<InboundWebhookEvent> findByTenantIdAndProviderOrderByReceivedAtDesc(String tenantId, String provider, Pageable pageable);

    long countByProviderAndStatus(String provider, InboundWebhookStatus status);

    @Query("SELECT COUNT(e) FROM InboundWebhookEvent e WHERE e.receivedAt >= :since")
    long countSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(e) FROM InboundWebhookEvent e WHERE e.status = :status AND e.receivedAt >= :since")
    long countByStatusSince(@Param("status") InboundWebhookStatus status, @Param("since") LocalDateTime since);
}
