package com.hyrrapp.modules.support.integration.repository;

import com.hyrrapp.modules.support.integration.entity.WebhookDeliveryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportWebhookDeliveryRepository")
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDeliveryEntity, String> {
    Page<WebhookDeliveryEntity> findByIntegrationIdOrderByCreatedAtDesc(String integrationId, Pageable pageable);
    Page<WebhookDeliveryEntity> findByEventTypeOrderByCreatedAtDesc(String eventType, Pageable pageable);
    Page<WebhookDeliveryEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    Page<WebhookDeliveryEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    long countByStatus(String status);
    List<WebhookDeliveryEntity> findTop100ByOrderByCreatedAtDesc();
}

