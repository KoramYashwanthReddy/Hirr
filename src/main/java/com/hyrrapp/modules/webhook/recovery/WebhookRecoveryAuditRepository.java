package com.hyrrapp.modules.webhook.recovery;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebhookRecoveryAuditRepository extends JpaRepository<WebhookRecoveryAudit, Long> {
    Page<WebhookRecoveryAudit> findByOwnerUserIdAndEndpointIdOrderByCreatedAtDesc(Long ownerUserId, Long endpointId, Pageable pageable);
    java.util.List<WebhookRecoveryAudit> findByDeliveryIdAndOwnerUserIdOrderByCreatedAtDesc(String deliveryId, Long ownerUserId);
    java.util.List<WebhookRecoveryAudit> findByOwnerUserIdAndDeliveryIdIn(Long ownerUserId, java.util.Collection<String> deliveryIds);
}
