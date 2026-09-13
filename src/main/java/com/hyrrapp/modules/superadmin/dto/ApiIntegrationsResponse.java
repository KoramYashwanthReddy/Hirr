package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiIntegrationsResponse {
    private IntegrationCardDto googleOAuth;
    private IntegrationCardDto database;
    private IntegrationCardDto smtp;
    private IntegrationCardDto restApi;
    private List<IntegrationLogDto> recentLogs;
    private List<WebhookConfigDto> webhooks;
    private Boolean allSystemsOperational;
}
