package com.hyrrapp.modules.billing.webhook;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Persists a webhook in an isolated transaction so a uniqueness race cannot poison ingress. */
@Service
@RequiredArgsConstructor
public class WebhookEventPersistenceService {

    private final BillingWebhookEventRepository webhookEventRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public BillingWebhookEventEntity insert(BillingWebhookEventEntity event) {
        return webhookEventRepository.saveAndFlush(event);
    }
}
