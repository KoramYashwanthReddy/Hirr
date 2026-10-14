package com.hyrrapp.modules.webhook.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.webhook.dto.*;
import org.springframework.data.domain.Page;

public interface WebhookEndpointService {
    WebhookEventCatalogResponse catalog();
    WebhookEndpointResponse create(UserPrincipal principal, CreateWebhookEndpointRequest request);
    Page<WebhookEndpointResponse> list(UserPrincipal principal, int page, int size);
    WebhookEndpointResponse get(UserPrincipal principal, Long id);
    WebhookEndpointResponse update(UserPrincipal principal, Long id, UpdateWebhookEndpointRequest request);
    WebhookEndpointResponse activate(UserPrincipal principal, Long id);
    WebhookEndpointResponse disable(UserPrincipal principal, Long id);
    WebhookEndpointResponse rotateSecret(UserPrincipal principal, Long id);
    void archive(UserPrincipal principal, Long id);
}
