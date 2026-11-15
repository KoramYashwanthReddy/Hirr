package com.hyrrapp.modules.support.ai.provider.impl;

import com.hyrrapp.modules.support.ai.provider.AiModelProvider;
import com.hyrrapp.modules.support.ai.provider.AiRawRequest;
import com.hyrrapp.modules.support.ai.provider.AiRawResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component("mockInternalAiProvider")
public class MockInternalAiProvider implements AiModelProvider {

    public static final String PROVIDER_ID = "MOCK_INTERNAL";
    public static final String DEFAULT_MODEL = "hirr-mock-v1";

    @Override
    public String getProviderId() {
        return PROVIDER_ID;
    }

    @Override
    public String getDefaultModelIdentifier() {
        return DEFAULT_MODEL;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public AiRawResponse execute(AiRawRequest request) {
        long start = System.currentTimeMillis();
        log.info("Executing mock AI operation: {} for req: {}", request.getOperationType(), request.getRequestId());

        String opType = request.getOperationType() != null ? request.getOperationType() : "GENERIC";
        String prompt = request.getPrompt() != null ? request.getPrompt() : "";

        // Deterministic mock generation based on operation type
        String resultText;
        double confidence = 0.92;
        Map<String, Object> meta = new HashMap<>();
        meta.put("mockEngine", "HirrApp Deterministic Fallback");
        meta.put("evaluatedPromptLength", prompt.length());

        switch (opType) {
            case "TICKET_CLASSIFICATION":
                resultText = "{\"predictedCategory\":\"TECHNICAL_SUPPORT\",\"suggestedPriority\":\"P2\",\"urgency\":\"MEDIUM\"}";
                break;
            case "DUPLICATE_DETECTION":
                resultText = "{\"duplicateFound\":false,\"similarityScore\":0.12,\"matchingReferences\":[]}";
                break;
            case "KNOWLEDGE_SEARCH":
                resultText = "{\"topArticles\":[{\"id\":101,\"title\":\"Troubleshooting 504 Gateway Timeout\"}],\"relevanceScore\":0.88}";
                break;
            case "AGENT_REPLY_ASSIST":
                resultText = "Thank you for reaching out to HirrApp Support. We have received your query and are investigating the connection issue. Please allow 15 minutes for telemetry sync.";
                break;
            case "CONVERSATION_SUMMARIZATION":
                resultText = "User reported unexpected session disconnection during checkout. Diagnostic showed TLS handshake timeout. System recovered after retry.";
                break;
            case "TROUBLESHOOTING_RECOMMENDATION":
                resultText = "Recommendation: Check upstream database connection pool saturation and examine Redis cache eviction rate.";
                break;
            default:
                resultText = "Analysis complete: Prompt processed successfully by HirrApp internal provider.";
                break;
        }

        long latency = System.currentTimeMillis() - start;
        int promptTokens = Math.max(1, prompt.length() / 4);
        int completionTokens = Math.max(1, resultText.length() / 4);

        return AiRawResponse.builder()
                .requestId(request.getRequestId())
                .providerId(PROVIDER_ID)
                .modelIdentifier(request.getModelIdentifier() != null ? request.getModelIdentifier() : DEFAULT_MODEL)
                .content(resultText)
                .isSuccess(true)
                .latencyMs(latency)
                .promptTokens(promptTokens)
                .completionTokens(completionTokens)
                .totalTokens(promptTokens + completionTokens)
                .estimatedCostUsd(new BigDecimal("0.000000"))
                .confidenceScore(confidence)
                .metadata(meta)
                .build();
    }

    @Override
    public AiRawResponse probeConnectivity() {
        long start = System.currentTimeMillis();
        return AiRawResponse.builder()
                .requestId("probe-" + System.currentTimeMillis())
                .providerId(PROVIDER_ID)
                .modelIdentifier(DEFAULT_MODEL)
                .content("PONG: Internal mock provider is fully operational.")
                .isSuccess(true)
                .latencyMs(System.currentTimeMillis() - start)
                .promptTokens(2)
                .completionTokens(8)
                .totalTokens(10)
                .estimatedCostUsd(BigDecimal.ZERO)
                .confidenceScore(1.0)
                .build();
    }
}

