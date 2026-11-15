package com.hyrrapp.modules.support.ai.service;

import com.hyrrapp.modules.support.ai.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface AiConfigurationAdminService {
    List<AiProviderConfigDto> listProviderConfigs();
    AiProviderConfigDto getProviderConfig(String providerId);
    AiProviderConfigDto updateProviderConfig(String providerId, UpdateAiProviderConfigRequest request, String actorUserId);
    AiDiagnosticResultDto triggerDiagnostic(String providerId, String actorUserId);

    List<AiPrivacyPolicyDto> listPrivacyPolicies();
    AiPrivacyPolicyDto getPrivacyPolicy(String policyCode);
    AiPrivacyPolicyDto updatePrivacyPolicy(String policyCode, UpdateAiPrivacyPolicyRequest request, String actorUserId);

    Page<AiUsageRecordDto> listUsageRecords(String status, String operationType, Pageable pageable);
    AiWorkspaceMetricsDto getWorkspaceMetrics();
}

