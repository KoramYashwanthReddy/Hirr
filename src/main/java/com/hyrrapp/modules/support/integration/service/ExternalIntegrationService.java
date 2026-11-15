package com.hyrrapp.modules.support.integration.service;

import com.hyrrapp.modules.support.integration.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface ExternalIntegrationService {
    ExternalIntegrationDto createIntegration(CreateIntegrationRequest request, String performedBy);
    ExternalIntegrationDto updateIntegration(String integrationId, UpdateIntegrationRequest request, String performedBy);
    RotateSecretResponse rotateSecret(String integrationId, String performedBy);
    ExternalIntegrationDto revokeIntegration(String integrationId, String reason, String performedBy);
    Optional<ExternalIntegrationDto> getIntegrationById(String integrationId);
    Page<ExternalIntegrationDto> getIntegrations(Long tenantId, String status, Pageable pageable);
}

