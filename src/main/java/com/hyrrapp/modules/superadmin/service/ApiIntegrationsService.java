package com.hyrrapp.modules.superadmin.service;

import com.hyrrapp.modules.superadmin.dto.*;

import java.util.List;

public interface ApiIntegrationsService {

    ApiIntegrationsResponse getIntegrationsOverview();

    IntegrationCardDto updateGoogleOAuth(UpdateGoogleOauthRequest request, String adminUsername);

    IntegrationCardDto toggleGoogleOAuth(boolean disconnect, String adminUsername);

    IntegrationCardDto updateDatabaseConfig(UpdateDatabaseConfigRequest request, String adminUsername);

    IntegrationTestResultDto testDatabaseConnection(String adminUsername);

    IntegrationCardDto updateSmtpConfig(UpdateSmtpConfigRequest request, String adminUsername);

    IntegrationTestResultDto sendTestEmail(SendIntegrationTestEmailRequest request, String adminUsername);

    IntegrationCardDto updateRestApiConfig(UpdateRestApiConfigRequest request, String adminUsername);

    IntegrationCardDto regenerateApiKey(String adminUsername);

    List<IntegrationTestResultDto> testAllIntegrations(String adminUsername);

    List<IntegrationLogDto> getIntegrationLogs();

    List<WebhookConfigDto> getWebhooks();

    WebhookConfigDto createWebhook(CreateWebhookRequest request, String adminUsername);

    void deleteWebhook(Long id, String adminUsername);

    SystemHealthDto getSystemHealth();

    ApiDocumentationDto getApiDocumentation(String topicKey);
}
