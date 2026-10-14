package com.hyrrapp.modules.integration.docs.service;

import com.hyrrapp.modules.integration.docs.dto.WebhookDeveloperDocDto;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyRequest;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyResponse;

public interface WebhookDeveloperDocService {
    WebhookDeveloperDocDto getWebhookDocumentation();
    WebhookSignatureVerifyResponse verifySignature(WebhookSignatureVerifyRequest request);
}
