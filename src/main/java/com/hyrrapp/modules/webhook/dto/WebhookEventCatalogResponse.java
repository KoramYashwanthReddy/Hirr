package com.hyrrapp.modules.webhook.dto;

import java.util.List;

public record WebhookEventCatalogResponse(List<WebhookEventResponse> events) {}
