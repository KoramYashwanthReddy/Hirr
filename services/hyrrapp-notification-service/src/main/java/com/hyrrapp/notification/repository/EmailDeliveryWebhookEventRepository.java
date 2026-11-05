package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.EmailDeliveryWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailDeliveryWebhookEventRepository extends JpaRepository<EmailDeliveryWebhookEvent, Long> {

    Optional<EmailDeliveryWebhookEvent> findByProviderIdAndProviderEventId(String providerId, String providerEventId);

    List<EmailDeliveryWebhookEvent> findByDeliveryRecordIdOrderByProcessedAtAsc(Long deliveryRecordId);
}

