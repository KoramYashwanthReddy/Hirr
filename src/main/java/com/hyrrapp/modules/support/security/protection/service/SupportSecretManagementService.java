package com.hyrrapp.modules.support.security.protection.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.protection.dto.*;

import java.util.List;

public interface SupportSecretManagementService {

    SecretHealthStatusDto evaluateSecretHealth();

    SecurityProtectionCatalogDto getCatalog();

    KeyRotationStatusDto initiateKeyRotation(KeyRotationRequest request, UserPrincipal principal);

    KeyRotationStatusDto getRotationStatus(String rotationId);

    List<KeyRotationStatusDto> getRecentRotations();

    WebhookVerificationResultDto verifyWebhookSignature(WebhookVerificationRequest request);
}

