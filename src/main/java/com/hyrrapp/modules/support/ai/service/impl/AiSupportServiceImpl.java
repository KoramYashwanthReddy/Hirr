package com.hyrrapp.modules.support.ai.service.impl;

import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.entity.AiAuditLogEntity;
import com.hyrrapp.modules.support.ai.entity.AiUsageRecordEntity;
import com.hyrrapp.modules.support.ai.privacy.AiPrivacyEnforcementService;
import com.hyrrapp.modules.support.ai.privacy.PrivacyEvaluationResult;
import com.hyrrapp.modules.support.ai.provider.AiModelProvider;
import com.hyrrapp.modules.support.ai.provider.AiProviderRegistry;
import com.hyrrapp.modules.support.ai.provider.AiRawRequest;
import com.hyrrapp.modules.support.ai.provider.AiRawResponse;
import com.hyrrapp.modules.support.ai.repository.AiAuditLogRepository;
import com.hyrrapp.modules.support.ai.repository.AiUsageRecordRepository;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiSupportServiceImpl implements AiSupportService {

    private final AiProviderRegistry providerRegistry;
    private final AiPrivacyEnforcementService privacyService;
    private final AiUsageRecordRepository usageRepository;
    private final AiAuditLogRepository auditRepository;

    @Override
    public ExecuteAiOperationResponse executeOperation(
            ExecuteAiOperationRequest request,
            String requesterUserId,
            String requesterRole
    ) {
        String requestId = "REQ-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        long startTime = System.currentTimeMillis();

        log.info("Executing AI Operation: {} (Req ID: {}) for actor: {} ({})",
                request.getOperationType(), requestId, requesterUserId, requesterRole);

        // 1. Resolve Provider
        AiModelProvider provider;
        try {
            provider = providerRegistry.resolveActiveProvider(request.getPreferredProviderId());
        } catch (Exception e) {
            log.error("Failed to resolve AI provider for request {}: {}", requestId, e.getMessage());
            return recordAndBuildFailure(requestId, request, requesterUserId, "SERVICE_DISABLED",
                    "No operational AI provider available.", startTime);
        }

        boolean isExternal = !provider.getProviderId().equalsIgnoreCase("MOCK_INTERNAL");

        // 2. Evaluate Privacy Policy (Fail-Closed)
        PrivacyEvaluationResult privacyResult = privacyService.evaluate(
                request.getOperationType(),
                request.getDataClassification(),
                isExternal
        );

        if (!privacyResult.isAllowed()) {
            log.warn("AI Operation {} REJECTED by Privacy Policy Guard: {}", requestId, privacyResult.getDenialReason());
            return recordAndBuildPrivacyRejection(requestId, request, requesterUserId, provider, privacyResult, startTime);
        }

        // 3. Apply Minimization & Redaction
        boolean wasRedacted = privacyResult.isRequiresRedaction();
        String sanitizedPrompt = privacyService.applyMinimization(request.getPrompt(), privacyResult);

        // 4. Construct Raw Provider Request
        AiRawRequest rawRequest = AiRawRequest.builder()
                .requestId(requestId)
                .operationType(request.getOperationType())
                .prompt(sanitizedPrompt)
                .systemInstruction(request.getSystemInstruction())
                .modelIdentifier(request.getModelIdentifier() != null ? request.getModelIdentifier() : provider.getDefaultModelIdentifier())
                .parameters(request.getParameters())
                .build();

        // 5. Provider Execution with Safe Fallback
        AiRawResponse rawResponse;
        boolean fallbackEngaged = false;
        try {
            rawResponse = provider.execute(rawRequest);
            if (!rawResponse.isSuccess() && isExternal) {
                // Controlled Fallback to Internal Provider if External Provider Fails
                log.warn("External provider {} failed for req {}. Engaged safe internal fallback.",
                        provider.getProviderId(), requestId);
                AiModelProvider internalFallback = providerRegistry.resolveActiveProvider("MOCK_INTERNAL");
                rawResponse = internalFallback.execute(rawRequest);
                fallbackEngaged = true;
            }
        } catch (Exception ex) {
            log.error("Unhandled exception during AI provider execution {}: {}", requestId, ex.getMessage());
            // Fallback to internal provider
            AiModelProvider internalFallback = providerRegistry.resolveActiveProvider("MOCK_INTERNAL");
            rawResponse = internalFallback.execute(rawRequest);
            fallbackEngaged = true;
        }

        long duration = System.currentTimeMillis() - startTime;
        String status = rawResponse.isSuccess() ? (fallbackEngaged ? "FALLBACK" : "SUCCESS") : "FAILED_ERROR";

        // 6. Record Operational Usage (Outside model execution lock)
        try {
            AiUsageRecordEntity usage = AiUsageRecordEntity.builder()
                    .requestId(requestId)
                    .operationType(request.getOperationType())
                    .providerId(rawResponse.getProviderId())
                    .modelIdentifier(rawResponse.getModelIdentifier())
                    .requesterUserId(requesterUserId)
                    .companyId(request.getCompanyId())
                    .dataClassification(request.getDataClassification())
                    .privacyPolicyApplied(privacyResult.getPolicyCode())
                    .redactionPerformed(wasRedacted)
                    .executionStatus(status)
                    .durationMs(duration)
                    .promptTokens(rawResponse.getPromptTokens())
                    .completionTokens(rawResponse.getCompletionTokens())
                    .totalTokens(rawResponse.getTotalTokens())
                    .estimatedCostUsd(rawResponse.getEstimatedCostUsd())
                    .errorCategory(rawResponse.getErrorCategory())
                    .errorMessage(rawResponse.getErrorMessage())
                    .build();
            usageRepository.save(usage);
        } catch (Exception ex) {
            log.error("Failed to save usage record for request {}: {}", requestId, ex.getMessage());
        }

        return ExecuteAiOperationResponse.builder()
                .requestId(requestId)
                .operationType(request.getOperationType())
                .providerId(rawResponse.getProviderId())
                .modelIdentifier(rawResponse.getModelIdentifier())
                .content(rawResponse.getContent())
                .executionStatus(status)
                .durationMs(duration)
                .redactionPerformed(wasRedacted)
                .privacyPolicyApplied(privacyResult.getPolicyCode())
                .promptTokens(rawResponse.getPromptTokens())
                .completionTokens(rawResponse.getCompletionTokens())
                .totalTokens(rawResponse.getTotalTokens())
                .estimatedCostUsd(rawResponse.getEstimatedCostUsd())
                .confidenceScore(rawResponse.getConfidenceScore())
                .fallbackUsed(fallbackEngaged)
                .warningMessage(fallbackEngaged ? "External model dispatch failed; operational result generated via internal deterministic fallback." : null)
                .metadata(rawResponse.getMetadata())
                .timestamp(LocalDateTime.now())
                .build();
    }

    private ExecuteAiOperationResponse recordAndBuildPrivacyRejection(
            String requestId,
            ExecuteAiOperationRequest request,
            String requesterUserId,
            AiModelProvider provider,
            PrivacyEvaluationResult privacyResult,
            long startTime
    ) {
        long duration = System.currentTimeMillis() - startTime;
        try {
            AiUsageRecordEntity usage = AiUsageRecordEntity.builder()
                    .requestId(requestId)
                    .operationType(request.getOperationType())
                    .providerId(provider.getProviderId())
                    .modelIdentifier(provider.getDefaultModelIdentifier())
                    .requesterUserId(requesterUserId)
                    .companyId(request.getCompanyId())
                    .dataClassification(request.getDataClassification())
                    .privacyPolicyApplied(privacyResult.getPolicyCode())
                    .redactionPerformed(false)
                    .executionStatus("REJECTED_PRIVACY")
                    .durationMs(duration)
                    .errorCategory("PRIVACY_POLICY_VIOLATION")
                    .errorMessage(privacyResult.getDenialReason())
                    .build();
            usageRepository.save(usage);
        } catch (Exception ex) {
            log.error("Failed to log privacy rejection for {}: {}", requestId, ex.getMessage());
        }

        return ExecuteAiOperationResponse.builder()
                .requestId(requestId)
                .operationType(request.getOperationType())
                .providerId(provider.getProviderId())
                .modelIdentifier(provider.getDefaultModelIdentifier())
                .executionStatus("REJECTED_PRIVACY")
                .durationMs(duration)
                .redactionPerformed(false)
                .privacyPolicyApplied(privacyResult.getPolicyCode())
                .warningMessage("Request blocked by HirrApp AI Privacy Policy: " + privacyResult.getDenialReason())
                .timestamp(LocalDateTime.now())
                .build();
    }

    private ExecuteAiOperationResponse recordAndBuildFailure(
            String requestId,
            ExecuteAiOperationRequest request,
            String requesterUserId,
            String errorCategory,
            String errorMessage,
            long startTime
    ) {
        long duration = System.currentTimeMillis() - startTime;
        try {
            AiUsageRecordEntity usage = AiUsageRecordEntity.builder()
                    .requestId(requestId)
                    .operationType(request.getOperationType())
                    .providerId("NONE")
                    .modelIdentifier("NONE")
                    .requesterUserId(requesterUserId)
                    .companyId(request.getCompanyId())
                    .dataClassification(request.getDataClassification())
                    .redactionPerformed(false)
                    .executionStatus("FAILED_ERROR")
                    .durationMs(duration)
                    .errorCategory(errorCategory)
                    .errorMessage(errorMessage)
                    .build();
            usageRepository.save(usage);
        } catch (Exception ex) {
            log.error("Failed to log error for {}: {}", requestId, ex.getMessage());
        }

        return ExecuteAiOperationResponse.builder()
                .requestId(requestId)
                .operationType(request.getOperationType())
                .providerId("NONE")
                .executionStatus("FAILED_ERROR")
                .durationMs(duration)
                .warningMessage("AI execution failed: " + errorMessage)
                .timestamp(LocalDateTime.now())
                .build();
    }
}

