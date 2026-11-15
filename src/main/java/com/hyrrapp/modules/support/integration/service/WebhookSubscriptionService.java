package com.hyrrapp.modules.support.integration.service;

import com.hyrrapp.modules.support.integration.dto.CreateSubscriptionRequest;
import com.hyrrapp.modules.support.integration.dto.UpdateSubscriptionRequest;
import com.hyrrapp.modules.support.integration.dto.WebhookSubscriptionDto;

import java.util.List;
import java.util.Optional;

public interface WebhookSubscriptionService {
    WebhookSubscriptionDto createSubscription(String integrationId, CreateSubscriptionRequest request, String performedBy);
    WebhookSubscriptionDto updateSubscription(String subscriptionId, UpdateSubscriptionRequest request, String performedBy);
    Optional<WebhookSubscriptionDto> getSubscriptionById(String subscriptionId);
    List<WebhookSubscriptionDto> getSubscriptionsByIntegrationId(String integrationId);
    WebhookSubscriptionDto pauseSubscription(String subscriptionId, String reason, String performedBy);
    WebhookSubscriptionDto resumeSubscription(String subscriptionId, String performedBy);
    void deleteSubscription(String subscriptionId, String performedBy);
}

