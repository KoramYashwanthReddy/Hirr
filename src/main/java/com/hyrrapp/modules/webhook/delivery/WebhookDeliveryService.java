package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.data.domain.Page;

public interface WebhookDeliveryService {
    Page<WebhookDeliveryResponse> list(UserPrincipal principal, Long endpointId, int page, int size);
    WebhookDeliveryResponse get(UserPrincipal principal, Long endpointId, String deliveryId);
    void dispatchBatch();
}
