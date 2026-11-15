package com.hyrrapp.modules.support.ai.service.impl;

import com.hyrrapp.modules.support.ai.dto.*;
import com.hyrrapp.modules.support.ai.entity.*;
import com.hyrrapp.modules.support.ai.provider.AiModelProvider;
import com.hyrrapp.modules.support.ai.provider.AiProviderRegistry;
import com.hyrrapp.modules.support.ai.provider.AiRawResponse;
import com.hyrrapp.modules.support.ai.repository.*;
import com.hyrrapp.modules.support.ai.service.AiConfigurationAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiConfigurationAdminServiceImpl implements AiConfigurationAdminService {

    private final AiProviderConfigRepository providerConfigRepository;
    private final AiPrivacyPolicyRepository privacyPolicyRepository;
    private final AiUsageRecordRepository usageRecordRepository;
    private final AiProviderHealthLogRepository healthLogRepository;
    private final AiAuditLogRepository auditLogRepository;
    private final AiProviderRegistry providerRegistry;

    @Override
    @Transactional(readOnly = true)
    public List<AiProviderConfigDto> listProviderConfigs() {
        return providerConfigRepository.findAll().stream()
                .map(this::mapToProviderDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AiProviderConfigDto getProviderConfig(String providerId) {
        return providerConfigRepository.findByProviderId(providerId)
                .map(this::mapToProviderDto)
                .orElseThrow(() -> new IllegalArgumentException("Provider config not found: " + providerId));
    }

    @Override
    @Transactional
    public AiProviderConfigDto updateProviderConfig(String providerId, UpdateAiProviderConfigRequest request, String actorUserId) {
        log.info("Updating AI provider config for {} by actor: {}", providerId, actorUserId);
        AiProviderConfigEntity entity = providerConfigRepository.findByProviderId(providerId)
                .orElseThrow(() -> new IllegalArgumentException("Provider not found: " + providerId));

        if (request.getModelIdentifier() != null) entity.setModelIdentifier(request.getModelIdentifier());
        if (request.getEndpointUrl() != null) entity.setEndpointUrl(request.getEndpointUrl());
        if (request.getIsEnabled() != null) entity.setIsEnabled(request.getIsEnabled());
        if (request.getTimeoutMs() != null) entity.setTimeoutMs(request.getTimeoutMs());
        if (request.getMaxInputTokens() != null) entity.setMaxInputTokens(request.getMaxInputTokens());
        if (request.getMaxOutputTokens() != null) entity.setMaxOutputTokens(request.getMaxOutputTokens());
        if (request.getTemperature() != null) entity.setTemperature(request.getTemperature());
        if (request.getMaxConcurrentRequests() != null) entity.setMaxConcurrentRequests(request.getMaxConcurrentRequests());

        if (Boolean.TRUE.equals(request.getIsPrimary())) {
            // Unset other primaries
            List<AiProviderConfigEntity> all = providerConfigRepository.findAll();
            for (AiProviderConfigEntity p : all) {
                if (!p.getProviderId().equalsIgnoreCase(providerId) && Boolean.TRUE.equals(p.getIsPrimary())) {
                    p.setIsPrimary(false);
                    providerConfigRepository.save(p);
                }
            }
            entity.setIsPrimary(true);
        } else if (Boolean.FALSE.equals(request.getIsPrimary())) {
            entity.setIsPrimary(false);
        }

        AiProviderConfigEntity saved = providerConfigRepository.save(entity);

        auditLogRepository.save(AiAuditLogEntity.builder()
                .actionType("CONFIG_UPDATED")
                .entityType("PROVIDER_CONFIG")
                .entityId(providerId)
                .actorUserId(actorUserId)
                .details("Updated provider configuration: " + providerId + ", enabled=" + entity.getIsEnabled())
                .build());

        return mapToProviderDto(saved);
    }

    @Override
    @Transactional
    public AiDiagnosticResultDto triggerDiagnostic(String providerId, String actorUserId) {
        log.info("Triggering AI diagnostic probe for provider {} by actor: {}", providerId, actorUserId);
        AiModelProvider provider = providerRegistry.getProvider(providerId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown provider: " + providerId));

        AiRawResponse probeResult = provider.probeConnectivity();

        AiProviderHealthLogEntity healthLog = AiProviderHealthLogEntity.builder()
                .providerId(providerId)
                .status(probeResult.isSuccess() ? "HEALTHY" : "UNAVAILABLE")
                .latencyMs(probeResult.getLatencyMs() != null ? probeResult.getLatencyMs() : 0L)
                .errorCategory(probeResult.getErrorCategory())
                .diagnosticDetails(probeResult.isSuccess() ? probeResult.getContent() : probeResult.getErrorMessage())
                .checkedByUserId(actorUserId)
                .build();
        healthLogRepository.save(healthLog);

        auditLogRepository.save(AiAuditLogEntity.builder()
                .actionType("DIAGNOSTIC_TRIGGERED")
                .entityType("PROVIDER_CONFIG")
                .entityId(providerId)
                .actorUserId(actorUserId)
                .details("Diagnostic result: " + healthLog.getStatus() + ", latency=" + healthLog.getLatencyMs() + "ms")
                .build());

        return AiDiagnosticResultDto.builder()
                .providerId(providerId)
                .isSuccess(probeResult.isSuccess())
                .status(healthLog.getStatus())
                .latencyMs(healthLog.getLatencyMs())
                .message(probeResult.isSuccess() ? probeResult.getContent() : probeResult.getErrorMessage())
                .errorCategory(probeResult.getErrorCategory())
                .checkedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiPrivacyPolicyDto> listPrivacyPolicies() {
        return privacyPolicyRepository.findAll().stream()
                .map(this::mapToPrivacyPolicyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AiPrivacyPolicyDto getPrivacyPolicy(String policyCode) {
        return privacyPolicyRepository.findByPolicyCode(policyCode)
                .map(this::mapToPrivacyPolicyDto)
                .orElseThrow(() -> new IllegalArgumentException("Privacy policy not found: " + policyCode));
    }

    @Override
    @Transactional
    public AiPrivacyPolicyDto updatePrivacyPolicy(String policyCode, UpdateAiPrivacyPolicyRequest request, String actorUserId) {
        log.info("Updating privacy policy {} by actor: {}", policyCode, actorUserId);
        AiPrivacyPolicyEntity policy = privacyPolicyRepository.findByPolicyCode(policyCode)
                .orElseThrow(() -> new IllegalArgumentException("Policy not found: " + policyCode));

        // Invariant guard: RESTRICTED data classification cannot allow external processing
        if ("RESTRICTED".equalsIgnoreCase(policy.getDataClassification()) && Boolean.TRUE.equals(request.getAllowExternalProcessing())) {
            throw new IllegalArgumentException("RESTRICTED data classification strictly forbids external processing.");
        }

        if (request.getAllowExternalProcessing() != null) policy.setAllowExternalProcessing(request.getAllowExternalProcessing());
        if (request.getRedactionRequired() != null) policy.setRedactionRequired(request.getRedactionRequired());
        if (request.getRedactEmails() != null) policy.setRedactEmails(request.getRedactEmails());
        if (request.getRedactPhones() != null) policy.setRedactPhones(request.getRedactPhones());
        if (request.getRedactIdentifiers() != null) policy.setRedactIdentifiers(request.getRedactIdentifiers());
        if (request.getIsActive() != null) policy.setIsActive(request.getIsActive());

        AiPrivacyPolicyEntity saved = privacyPolicyRepository.save(policy);

        auditLogRepository.save(AiAuditLogEntity.builder()
                .actionType("PRIVACY_POLICY_UPDATED")
                .entityType("PRIVACY_POLICY")
                .entityId(policyCode)
                .actorUserId(actorUserId)
                .details("Updated policy " + policyCode + ", allowExternal=" + policy.getAllowExternalProcessing())
                .build());

        return mapToPrivacyPolicyDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AiUsageRecordDto> listUsageRecords(String status, String operationType, Pageable pageable) {
        if (status != null && !status.trim().isEmpty()) {
            return usageRecordRepository.findByExecutionStatus(status.trim().toUpperCase(), pageable)
                    .map(this::mapToUsageDto);
        }
        if (operationType != null && !operationType.trim().isEmpty()) {
            return usageRecordRepository.findByOperationType(operationType.trim().toUpperCase(), pageable)
                    .map(this::mapToUsageDto);
        }
        return usageRecordRepository.findAll(pageable).map(this::mapToUsageDto);
    }

    @Override
    @Transactional(readOnly = true)
    public AiWorkspaceMetricsDto getWorkspaceMetrics() {
        long totalProviders = providerConfigRepository.count();
        long activeProviders = providerConfigRepository.countByIsEnabledTrue();

        Optional<AiProviderConfigEntity> primary = providerConfigRepository.findFirstByIsPrimaryTrueAndIsEnabledTrue();
        String primaryId = primary.map(AiProviderConfigEntity::getProviderId).orElse("NONE");
        String primaryModel = primary.map(AiProviderConfigEntity::getModelIdentifier).orElse("NONE");

        long totalReqs = usageRecordRepository.count();
        long successCount = usageRecordRepository.countByExecutionStatus("SUCCESS");
        long rejectedPrivacy = usageRecordRepository.countByExecutionStatus("REJECTED_PRIVACY");
        long fallbackCount = usageRecordRepository.countByExecutionStatus("FALLBACK");
        long failedCount = usageRecordRepository.countByExecutionStatus("FAILED_ERROR");

        Long totalTokens = usageRecordRepository.sumTotalTokens();
        Double avgLatency = usageRecordRepository.averageDurationMs();

        Map<String, Long> statusBreakdown = new HashMap<>();
        for (Object[] row : usageRecordRepository.countByStatusGrouped()) {
            statusBreakdown.put((String) row[0], ((Number) row[1]).longValue());
        }

        Map<String, Long> opBreakdown = new HashMap<>();
        for (Object[] row : usageRecordRepository.countByOperationTypeGrouped()) {
            opBreakdown.put((String) row[0], ((Number) row[1]).longValue());
        }

        Map<String, Long> provBreakdown = new HashMap<>();
        for (Object[] row : usageRecordRepository.countByProviderGrouped()) {
            provBreakdown.put((String) row[0], ((Number) row[1]).longValue());
        }

        return AiWorkspaceMetricsDto.builder()
                .isAiEnabledGlobally(activeProviders > 0)
                .primaryProviderId(primaryId)
                .primaryModelIdentifier(primaryModel)
                .totalProvidersConfigured(totalProviders)
                .activeProvidersCount(activeProviders)
                .totalRequestsExecuted(totalReqs)
                .successfulRequestsCount(successCount)
                .rejectedPrivacyCount(rejectedPrivacy)
                .fallbackRequestsCount(fallbackCount)
                .failedRequestsCount(failedCount)
                .totalTokensProcessed(totalTokens != null ? totalTokens : 0L)
                .averageLatencyMs(avgLatency != null ? Math.round(avgLatency * 100.0) / 100.0 : 0.0)
                .statusBreakdown(statusBreakdown)
                .operationBreakdown(opBreakdown)
                .providerBreakdown(provBreakdown)
                .build();
    }

    private AiProviderConfigDto mapToProviderDto(AiProviderConfigEntity entity) {
        return AiProviderConfigDto.builder()
                .id(entity.getId())
                .providerId(entity.getProviderId())
                .providerName(entity.getProviderName())
                .modelIdentifier(entity.getModelIdentifier())
                .endpointUrl(entity.getEndpointUrl())
                .isEnabled(entity.getIsEnabled())
                .isPrimary(entity.getIsPrimary())
                .timeoutMs(entity.getTimeoutMs())
                .maxInputTokens(entity.getMaxInputTokens())
                .maxOutputTokens(entity.getMaxOutputTokens())
                .temperature(entity.getTemperature())
                .maxConcurrentRequests(entity.getMaxConcurrentRequests())
                .supportsStreaming(entity.getSupportsStreaming())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private AiPrivacyPolicyDto mapToPrivacyPolicyDto(AiPrivacyPolicyEntity entity) {
        return AiPrivacyPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .operationType(entity.getOperationType())
                .dataClassification(entity.getDataClassification())
                .allowExternalProcessing(entity.getAllowExternalProcessing())
                .redactionRequired(entity.getRedactionRequired())
                .redactEmails(entity.getRedactEmails())
                .redactPhones(entity.getRedactPhones())
                .redactIdentifiers(entity.getRedactIdentifiers())
                .isActive(entity.getIsActive())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private AiUsageRecordDto mapToUsageDto(AiUsageRecordEntity entity) {
        return AiUsageRecordDto.builder()
                .requestId(entity.getRequestId())
                .operationType(entity.getOperationType())
                .providerId(entity.getProviderId())
                .modelIdentifier(entity.getModelIdentifier())
                .requesterUserId(entity.getRequesterUserId())
                .companyId(entity.getCompanyId())
                .dataClassification(entity.getDataClassification())
                .privacyPolicyApplied(entity.getPrivacyPolicyApplied())
                .redactionPerformed(entity.getRedactionPerformed())
                .executionStatus(entity.getExecutionStatus())
                .durationMs(entity.getDurationMs())
                .promptTokens(entity.getPromptTokens())
                .completionTokens(entity.getCompletionTokens())
                .totalTokens(entity.getTotalTokens())
                .estimatedCostUsd(entity.getEstimatedCostUsd())
                .errorCategory(entity.getErrorCategory())
                .errorMessage(entity.getErrorMessage())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

