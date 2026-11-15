package com.hyrrapp.modules.support.integration.repository;

import com.hyrrapp.modules.support.integration.entity.WebhookSubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportWebhookSubscriptionRepository")
public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscriptionEntity, String> {
    List<WebhookSubscriptionEntity> findByIntegrationId(String integrationId);
    List<WebhookSubscriptionEntity> findByStatus(String status);
}

