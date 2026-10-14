package com.hyrrapp.modules.webhook.recovery;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.data.domain.Page;

public interface WebhookRecoveryService {
    Page<WebhookRecoveryResponse> failed(UserPrincipal principal, Long endpointId, int page, int size);
    Page<WebhookRecoveryResponse> deadLetters(UserPrincipal principal, Long endpointId, int page, int size);
    WebhookRecoveryResponse details(UserPrincipal principal, Long endpointId, String deliveryId);
    WebhookRecoveryResponse replay(UserPrincipal principal, Long endpointId, String deliveryId);
    Page<WebhookRecoveryAuditResponse> history(UserPrincipal principal, Long endpointId, int page, int size);
}
