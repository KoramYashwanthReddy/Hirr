package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelWebhookEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OmnichannelWebhookEventRepository extends JpaRepository<OmnichannelWebhookEventEntity, Long> {
    Optional<OmnichannelWebhookEventEntity> findByProviderCodeAndWebhookEventId(String providerCode, String webhookEventId);
}

